package dev.nyxclient.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.logging.LogUtils;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.nyxclient.Nyx;
import dev.nyxclient.module.Modules;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Whole skies in place of vanilla's. The soft part (clouds, nebulas, gradients) is painted once into a
 * picture around the player, off the game thread; stars, moon and aurora stay sharp and alive in the shader.
 */
public final class WorldSky {
	private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
		.withBindGroupLayout(BindGroupLayouts.PROJECTION).withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS).withBindGroupLayout(BindGroupLayouts.SAMPLER0)
		.withLocation(Identifier.fromNamespaceAndPath(Nyx.ID, "pipeline/world_sky"))
		.withVertexShader(Identifier.fromNamespaceAndPath(Nyx.ID, "core/world_sky"))
		.withFragmentShader(Identifier.fromNamespaceAndPath(Nyx.ID, "core/world_sky"))
		.withVertexBinding(0, DefaultVertexFormat.POSITION)
		.withColorTargetState(ColorTargetState.DEFAULT)
		.withPrimitiveTopology(PrimitiveTopology.QUADS)
		.build());
	private static final int W = 2048, H = 1024;
	/** Skies with something moving in them; the shader knows them by their number. */
	private static final List<String> LIVE = List.of("Silver aurora", "Eclipse", "Black hole", "Ringed world", "Liquid", "Contours");
	private static @Nullable GpuBuffer cube;
	private static @Nullable DynamicTexture texture;
	private static @Nullable CompletableFuture<@Nullable NativeImage> painting;
	/** The sky the texture shows, and the one being painted. */
	private static String shown = "", wanted = "";
	private static int horizon;
	private static float angle, last;

	private WorldSky() {
	}

	public static void init() {
	}

	/** True when this dimension's sky is Nyx's: no vanilla sky, sun or clouds then. */
	public static boolean active() {
		var level = Minecraft.getInstance().level;
		if (!Modules.SKY.enabled() || level == null) return false;
		var box = level.dimensionType().skybox();
		return (box == DimensionType.Skybox.OVERWORLD || box == DimensionType.Skybox.END && Modules.SKY_END.get()) && ready();
	}

	/** Fog takes the sky's color at the horizon, so far terrain melts into it. */
	public static void fog(Vector4f color) {
		float b = brightness() / 255f;
		color.set((horizon >> 16 & 255) * b, (horizon >> 8 & 255) * b, (horizon & 255) * b, color.w);
	}

	private static float brightness() {
		return Modules.SKY_BRIGHTNESS.get() / 100f;
	}

	/** Starts painting when another sky is picked; the old one stays until the new one is done. */
	private static boolean ready() {
		String pick = Modules.SKY_STYLE.get();
		if (!pick.equals(wanted)) {
			wanted = pick;
			painting = CompletableFuture.supplyAsync(() -> pick.equals("Own image") ? own() : paint(pick), Util.backgroundExecutor());
		}
		if (painting != null && painting.isDone()) {
			NativeImage image = painting.isCompletedExceptionally() ? null : painting.join();
			painting = null;
			if (image != null) {
				if (texture != null) texture.close();
				horizon = horizon(image);
				texture = new Painted(image);
				shown = wanted;
			}
		}
		return texture != null;
	}

	public static boolean settled() {
		return shown.equals(wanted) || painting == null;
	}

	public static void draw(RenderPass pass) {
		if (cube == null) cube = cube();
		float now = Sky.seconds();
		angle = (angle + (now - last) * Modules.SKY_SPEED.get() * 0.0004f) % (float) (Math.PI * 2);
		last = now;
		var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		var params = new Vector4f(brightness(), Modules.SKY_STARS.get() / 100f, Modules.SKY_MOON.get() ? 1 : 0, LIVE.indexOf(shown) + 1);
		var transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), params, new Vector3f(now % 3600f, angle, 0), new Matrix4f().m00(Modules.SKY_METEORS.get() ? 1 : 0));
		pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
		RenderSystem.bindDefaultUniforms(pass);
		pass.setUniform("DynamicTransforms", transforms);
		pass.setUniform("Sampler0", texture.getTextureView(), texture.getSampler());
		pass.setVertexBuffer(0, cube.slice());
		pass.setIndexBuffer(indices.getBuffer(36), indices.type());
		pass.drawIndexed(36, 1, 0, 0, 0);
	}

	private static GpuBuffer cube() {
		try (var bytes = ByteBufferBuilder.exactlySized(24 * DefaultVertexFormat.POSITION.getVertexSize())) {
			var out = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION);
			float q = (float) (Math.PI / 2);
			for (Matrix4f m : new Matrix4f[] {new Matrix4f(), new Matrix4f().rotationX(q), new Matrix4f().rotationX(-q), new Matrix4f().rotationX(2 * q), new Matrix4f().rotationZ(q), new Matrix4f().rotationZ(-q)}) {
				out.addVertex(m, -100, -100, -100);
				out.addVertex(m, -100, -100, 100);
				out.addVertex(m, 100, -100, 100);
				out.addVertex(m, 100, -100, -100);
			}
			try (MeshData mesh = out.buildOrThrow()) {
				return RenderSystem.getDevice().createBuffer(() -> "Nyx sky", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
			}
		}
	}

	private static final class Painted extends DynamicTexture {
		Painted(NativeImage image) {
			super(() -> "Nyx sky", image);
			sampler = RenderSystem.getSamplerCache().getSampler(AddressMode.REPEAT, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
		}
	}

	/** config/nyxclient/sky.png, a picture twice as wide as high that wraps all the way around. */
	private static @Nullable NativeImage own() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve(Nyx.ID).resolve("sky.png");
		if (!Files.isRegularFile(file)) return paint("Star river");
		try (var in = Files.newInputStream(file)) {
			return NativeImage.read(in);
		} catch (IOException e) {
			LogUtils.getLogger().warn("Can't read {}: {}", file, e.toString());
			return paint("Star river");
		}
	}

	private static int horizon(NativeImage image) {
		long r = 0, g = 0, b = 0;
		int y = image.getHeight() / 2 - 1, w = image.getWidth();
		for (int x = 0; x < w; x++) {
			int c = image.getPixel(x, y);
			r += c >> 16 & 255;
			g += c >> 8 & 255;
			b += c & 255;
		}
		return (int) (r / w) << 16 | (int) (g / w) << 8 | (int) (b / w);
	}

	// ---- painting ----

	private static NativeImage paint(String sky) {
		NativeImage image = new NativeImage(W, H, false);
		java.util.stream.IntStream.range(0, H).parallel().forEach(y -> {
			float up = (float) Math.PI * (0.5f - (y + 0.5f) / H), e = (float) Math.sin(up), flat = (float) Math.cos(up);
			float[] c = new float[3];
			for (int x = 0; x < W; x++) {
				double a = Math.PI * 2 * x / W;
				color(sky, c, (float) Math.cos(a) * flat, Math.max(e, 0), (float) Math.sin(a) * flat);
				// Below the horizon there is only haze, getting a little darker.
				float k = e < 0 ? 1 - 0.35f * Math.min(1, -e * 2) : 1;
				image.setPixel(x, y, 0xFF000000 | b(c[0] * k) << 16 | b(c[1] * k) << 8 | b(c[2] * k));
			}
		});
		return image;
	}

	private static int b(float v) {
		return Math.clamp(Math.round(v * 255), 0, 255);
	}

	private static void color(String sky, float[] c, float x, float y, float z) {
		switch (sky) {
			case "Moonlit clouds" -> {
				ramp(c, y, 0, 0x17171B, 0.3f, 0x0B0B0E, 1, 0x050507);
				float moon = moon(x, y, z);
				glow(c, 0xFFFFFF, 0.3f * (float) Math.pow(moon, 14));
				clouds(c, x, y, z, 0.48f, moon, 0);
				clouds(c, x, y, z, 0.56f, moon, 40);
			}
			case "Smoke" -> {
				ramp(c, y, 0, 0x0E0E11, 1, 0x030304);
				// Bent twice, so it curls in on itself like ink in water.
				float a = fbm(x * 1.3f + 2, y * 1.3f, z * 1.3f, 4), b = fbm(x * 1.3f, y * 1.3f + 8, z * 1.3f + 3, 4);
				float n = fbm(x * 1.4f + a * 2.8f, y * 1.4f + b * 2.8f, z * 1.4f - a * 1.6f, 6), thread = 1 - Math.abs(fbm(x * 2.2f + b * 3.4f, y * 2.2f + a * 3.4f, z * 2.2f, 5) * 2 - 1);
				glow(c, 0xF2F2F5, 0.42f * (float) Math.pow(cloud(n, 0.4f, 0.78f), 1.6) + 0.4f * (float) Math.pow(thread, 9) * cloud(n, 0.36f, 0.62f));
			}
			case "Liquid", "Contours" -> ramp(c, y, 0, 0x151518, 1, 0x08080A);
			case "Void" -> ramp(c, y, 0, 0x101013, 0.12f, 0x070709, 1, 0x010102);
			case "Silver aurora" -> ramp(c, y, 0, 0x1A1A1E, 0.25f, 0x0D0D10, 1, 0x040405);
			case "Eclipse" -> {
				ramp(c, y, 0, 0x1C1C20, 0.35f, 0x0D0D10, 1, 0x060607);
				glow(c, 0xFFFFFF, 0.12f * (float) Math.pow(moon(x, y, z), 5));
				float n = fbm(x * 2.4f, y * 5 + 3, z * 2.4f, 5);
				dim(c, 1 - 0.5f * cloud(n, 0.45f, 0.75f));
			}
			case "Black hole", "Ringed world" -> {
				ramp(c, y, 0, 0x121215, 0.4f, 0x070709, 1, 0x030304);
				float n = fbm(x * 1.6f + 11, y * 1.6f, z * 1.6f, 6);
				glow(c, 0xE8E8EE, 0.14f * cloud(n, 0.46f, 0.85f));
			}
			default -> {
				// A river of stars overhead: bright dust, torn dark lanes through the middle, finer grain than one can count.
				ramp(c, y, 0, 0x131316, 0.4f, 0x09090B, 1, 0x050506);
				float bend = fbm(x * 1.2f + 5, y * 1.2f, z * 1.2f, 3) - 0.5f, off = z * 0.83f - x * 0.36f + y * 0.42f + bend * 0.5f;
				float wide = (float) Math.exp(-off * off / 0.09), slim = (float) Math.exp(-off * off / 0.018);
				float dust = fbm(x * 3.1f + bend * 2, y * 3.1f, z * 3.1f + 2, 7), knots = fbm(x * 7 + 3, y * 7, z * 7, 5);
				glow(c, 0xF4F4F7, 0.26f * wide * dust + 0.62f * slim * cloud(dust, 0.36f, 0.72f) + 0.3f * wide * cloud(knots, 0.6f, 0.8f));
				float torn = Math.abs(off + (fbm(x * 4.2f, y * 4.2f + 4, z * 4.2f, 5) - 0.5f) * 0.4f);
				dim(c, 1 - 0.82f * (1 - cloud(torn, 0.015f, 0.085f)) * cloud(fbm(x * 2.6f + 9, y * 2.6f, z * 2.6f, 3), 0.4f, 0.55f));
				glow(c, 0xFFFFFF, wide * 0.3f * cloud(noise(x * 300, y * 300, z * 300), 0.74f, 1));
			}
		}
	}

	/** How close a direction is to the moon; the shader puts it at the same place. */
	private static float moon(float x, float y, float z) {
		return Math.max(0, (x * -0.45f + y * 0.55f + z * 0.7f) / 0.998f);
	}

	/** A high layer of dark clouds whose edges catch the moonlight, the more the nearer they are to it. */
	private static void clouds(float[] c, float x, float y, float z, float cover, float moon, float seed) {
		if (y < 0.02f) return;
		float u = x / (y + 0.2f) + seed, v = z / (y + 0.2f), w = fbm(u * 0.45f, 3, v * 0.45f, 3) * 1.6f;
		float d = fbm(u * 0.8f + w, 11 + seed, v * 0.8f, 7), thick = cloud(d, cover, cover + 0.2f), rim = thick * (1 - cloud(d, cover + 0.05f, cover + 0.2f)) * 2.6f;
		float light = 0.05f + 0.1f * moon + rim * (0.1f + 0.85f * (float) Math.pow(moon, 5)) + 0.16f * (float) Math.pow(moon, 10);
		float a = thick * cloud(y, 0.02f, 0.16f) * 0.9f;
		for (int i = 0; i < 3; i++) c[i] += (Math.min(light, 0.9f) - c[i]) * a;
	}

	static float cloud(float v, float from, float to) {
		float t = Math.clamp((v - from) / (to - from), 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** Stops of height, color, height, color... */
	private static void ramp(float[] c, float t, float... stops) {
		int i = 0;
		while (i + 4 < stops.length && t > stops[i + 2]) i += 2;
		float k = cloud(t, stops[i], stops[i + 2]);
		int from = (int) stops[i + 1], to = (int) stops[i + 3];
		for (int n = 0, s = 16; n < 3; n++, s -= 8) c[n] = ((from >> s & 255) * (1 - k) + (to >> s & 255) * k) / 255f;
	}

	private static void glow(float[] c, int rgb, float a) {
		for (int i = 0, s = 16; i < 3; i++, s -= 8) c[i] = 1 - (1 - c[i]) * (1 - (rgb >> s & 255) / 255f * Math.min(a, 1));
	}

	private static void dim(float[] c, float k) {
		for (int i = 0; i < 3; i++) c[i] *= k;
	}

	static float fbm(float x, float y, float z, int octaves) {
		float v = 0, a = 0.5f, sum = 0;
		for (int i = 0; i < octaves; i++) {
			v += a * noise(x, y, z);
			sum += a;
			a *= 0.5f;
			float t = x * 1.6f + z * 1.2f + 17.3f;
			z = z * 1.6f - x * 1.2f + 5.1f;
			x = t;
			y = y * 2.03f + 9.7f;
		}
		return v / sum;
	}

	static float noise(float x, float y, float z) {
		int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
		float fx = x - ix, fy = y - iy, fz = z - iz;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		fz = fz * fz * (3 - 2 * fz);
		float a = mix(mix(hash(ix, iy, iz), hash(ix + 1, iy, iz), fx), mix(hash(ix, iy + 1, iz), hash(ix + 1, iy + 1, iz), fx), fy);
		float b = mix(mix(hash(ix, iy, iz + 1), hash(ix + 1, iy, iz + 1), fx), mix(hash(ix, iy + 1, iz + 1), hash(ix + 1, iy + 1, iz + 1), fx), fy);
		return mix(a, b, fz);
	}

	private static float mix(float a, float b, float t) {
		return a + (b - a) * t;
	}

	static float hash(int x, int y, int z) {
		int h = x * 374761393 + y * 668265263 + z * 1440662683;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFFFF) / (float) 0xFFFFFF;
	}
}
