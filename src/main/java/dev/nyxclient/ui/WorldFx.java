package dev.nyxclient.ui;

import net.minecraft.util.Mth;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.nyxclient.Nyx;
import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.text.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/** Soft light and water drawn into the world with a shader of their own: puddles, jump circles, floating particles. */
public final class WorldFx {
	private static final DepthStencilState FLAT = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false, 1f, 10f), FREE = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
	public static final RenderType PUDDLE = type("puddle", "PUDDLE", FLAT), RING = type("ring", "RING", FLAT), WALL = type("wall", "WALL", FREE), MOTE = type("mote", "MOTE", FREE), TRAIL = type("trail", "TRAIL", FREE), TRAIL_THROUGH = type("trail_through", "TRAIL", new DepthStencilState(CompareOp.ALWAYS_PASS, false));
	/** A square with round corners; the second one also behind walls. */
	static final RenderType PLATE = type("plate", "PLATE", FLAT), PLATE_THROUGH = type("plate_through", "PLATE", new DepthStencilState(CompareOp.ALWAYS_PASS, false));
	/** Plain color. */
	static final RenderType PLAIN = type("plain", "PLAIN", FLAT);
	/** Sides of blocks with a thin outline that stays equally thin at any distance; the second one also behind walls. */
	public static final RenderType BLOCKS = type("blocks", "BLOCKS", FLAT), BLOCKS_THROUGH = type("blocks_through", "BLOCKS", new DepthStencilState(CompareOp.ALWAYS_PASS, false));

	/** Words on the sky, out of reach of the fog, and the light around them. */
	static final RenderType HAZE = type("haze", "HAZE", FREE), HAZE_THROUGH = type("haze_through", "HAZE", new DepthStencilState(CompareOp.ALWAYS_PASS, false));
	static final RenderType LETTERS = letters("letters", FREE), LETTERS_THROUGH = letters("letters_through", new DepthStencilState(CompareOp.ALWAYS_PASS, false));

	private static final int PUDDLES = 24;
	/** Four fixed random numbers for each floating particle. */
	private static final float[] SEEDS = new float[(int) Modules.MOTE_COUNT.max * 4];

	static {
		for (int i = 0; i < SEEDS.length; i++) SEEDS[i] = hash(i / 4, i % 4 + 1);
	}

	private record Jump(Vec3 at, long start, int rgb, float size) {
	}

	private static final List<Jump> JUMPS = new ArrayList<>();
	private static final Map<Player, Boolean> GROUND = new WeakHashMap<>();
	/** x, y, z of every block that can be wet. */
	private static int[] wet = new int[0];
	private static int wetCount, age;
	private static BlockPos wetAt = BlockPos.ZERO;

	private WorldFx() {
	}

	public static void init() {
	}

	private static RenderType type(String name, String define, DepthStencilState depth) {
		RenderPipeline pipeline = RenderPipelines.register(base(name, define, depth).build());
		return RenderType.create("nyx_fx_" + name, RenderSetup.builder(pipeline).createRenderSetup());
	}

	private static RenderType letters(String name, DepthStencilState depth) {
		RenderPipeline pipeline = RenderPipelines.register(base(name, "LETTER", depth).withShaderDefine("SPREAD", Text.SPREAD).withShaderDefine("ATLAS", Text.ATLAS).withBindGroupLayout(BindGroupLayouts.SAMPLER0).build());
		return RenderType.create("nyx_fx_" + name, RenderSetup.builder(pipeline).withTexture("Sampler0", Text.LETTERS).createRenderSetup());
	}

	private static RenderPipeline.Builder base(String name, String define, DepthStencilState depth) {
		Identifier shader = Identifier.fromNamespaceAndPath(Nyx.ID, "core/world_fx");
		return RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
			.withLocation(Identifier.fromNamespaceAndPath(Nyx.ID, "pipeline/fx_" + name)).withVertexShader(shader).withFragmentShader(shader).withShaderDefine(define)
			.withVertexBinding(0, Glass.FORMAT).withPrimitiveTopology(PrimitiveTopology.QUADS).withCull(false)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT)).withDepthStencilState(depth);
	}

	// ---- each tick ----

	public static void tick(Minecraft mc) {
		boolean world = mc.level != null && mc.player != null;
		LightLevels.tick(mc);
		Trails.tick(mc);
		BlockFx.tick(mc);
		if (!world) KillFx.clear();
		if (world && Modules.JUMPS.enabled()) jumps(mc);
		else {
			GROUND.clear();
			if (!world) JUMPS.clear();
		}
		if (!world || !Modules.PUDDLES.enabled() || mc.level.getRainLevel(1) <= 0.01f) wetCount = 0;
		else if (++age % 20 == 0 || !mc.player.blockPosition().equals(wetAt)) puddles(mc);
	}

	private static void jumps(Minecraft mc) {
		String on = Modules.JUMP_ON.get();
		for (Player p : mc.level.players()) {
			if (p != mc.player && (!Modules.JUMP_OTHERS.get() || p.isInvisible())) continue;
			boolean now = p.onGround();
			Boolean before = GROUND.put(p, now);
			if (before == null || before == now || p.isSpectator() || p.isPassenger()) continue;
			boolean jump = !now && p.getY() > p.yo + 0.05, land = now && p.yo - p.getY() > 0.05;
			// What was jumped from is where the player stood a tick ago.
			if (jump && !on.equals("Landing")) ring(new Vec3(p.getX(), p.yo + 0.02, p.getZ()), Modules.JUMP_COLOR, Modules.JUMP_SIZE.get());
			if (land && !on.equals("Jumping")) ring(p.position().add(0, 0.02, 0), Modules.JUMP_COLOR, Modules.JUMP_SIZE.get());
		}
	}

	private static void ring(Vec3 at, Setting.Choice color, float size) {
		JUMPS.add(new Jump(at, System.nanoTime(), Palette.argb(color, 1) & 0xFFFFFF, size));
	}

	/** Someone used a totem. */
	public static void pop(Entity e) {
		ring(e.position().add(0, 0.02, 0), Modules.POP_COLOR, 2.2f);
	}

	private static void puddles(Minecraft mc) {
		var level = mc.level;
		wetAt = mc.player.blockPosition();
		int side = PUDDLES * 2 + 1, n = 0;
		if (wet.length == 0) wet = new int[side * side * 3];
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -PUDDLES; dx <= PUDDLES; dx++) {
			for (int dz = -PUDDLES; dz <= PUDDLES; dz++) {
				if (dx * dx + dz * dz > PUDDLES * PUDDLES) continue;
				int x = wetAt.getX() + dx, z = wetAt.getZ() + dz, top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
				if (Math.abs(top - wetAt.getY()) > 24) continue;
				BlockState s = level.getBlockState(pos.set(x, top - 1, z));
				if (!s.getFluidState().isEmpty() || s.is(BlockTags.LEAVES) || !s.isFaceSturdy(level, pos, Direction.UP) || level.precipitationAt(pos.set(x, top, z)) != Biome.Precipitation.RAIN) continue;
				wet[n++] = x;
				wet[n++] = top;
				wet[n++] = z;
			}
		}
		wetCount = n;
	}

	// ---- each frame ----

	public static void submit(SubmitNodeStorage nodes, Vec3 camera) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		Lyrics.submit(mc, nodes);
		if (wetCount > 0) add(nodes, PUDDLE, v -> puddles(mc, v, camera));
		if (!JUMPS.isEmpty()) jumps(nodes, camera);
		LightLevels.submit(mc, nodes, camera);
		Trails.submit(mc, nodes, camera);
		KillFx.submit(mc, nodes, camera);
		BlockFx.submit(mc, nodes, camera);
		ChunkMarks.submit(nodes, camera);
		if (Modules.MOTES.enabled()) add(nodes, MOTE, v -> motes(mc, v, camera));
	}

	/** After the water, without leaving a trace in the depth. Minecraft's improved transparency has no such place, so there it goes before. */
	public static void add(SubmitNodeStorage nodes, RenderType type, Consumer<VertexConsumer> what) {
		var order = nodes.order(0);
		var submit = new CustomFeatureRenderer.Submit(new PoseStack().last(), type, (pose, v) -> what.accept(v));
		(Minecraft.getInstance().gameRenderer.useImprovedTransparency() ? order.solid : order.afterTerrain).submit(submit);
	}

	private static void puddles(Minecraft mc, VertexConsumer v, Vec3 camera) {
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true), rain = mc.level.getRainLevel(partial);
		float time = (mc.level.getGameTime() % 72000 + partial) / 20f, cover = Modules.PUDDLE_AMOUNT.get() / 100 * 0.75f * rain, ripples = Modules.PUDDLE_RIPPLES.get() / 100 * rain;
		Vector3fc sky = mc.gameRenderer.gameRenderState().levelRenderState.skyRenderState.skyColor;
		float day = Math.max(0.12f, (sky.x() + sky.y() + sky.z()) / 3);
		// Clouds in the rain: greyer than the sky itself.
		float r = Math.min(1, sky.x() * 0.5f + day * 0.75f), g = Math.min(1, sky.y() * 0.5f + day * 0.75f), b = Math.min(1, sky.z() * 0.5f + day * 0.75f);
		float shine = Modules.PUDDLE_SHINE.get() / 100;
		for (int i = 0; i < wetCount; i += 3) {
			int x = wet[i], z = wet[i + 2];
			float px = (float) (x - camera.x), py = (float) (wet[i + 1] - camera.y + 0.003), pz = (float) (z - camera.z);
			float edge = Anim.clamp01((PUDDLES - (float) Math.sqrt(px * px + pz * pz)) / 6);
			if (py > 0 || edge <= 0) continue;
			int color = ARGB.colorFromFloat(edge * shine, r, g, b);
			// Small numbers keep the pattern exact far from the middle of the world.
			float u = Math.floorMod(x + 2048, 4096), w = Math.floorMod(z + 2048, 4096);
			for (int c = 0; c < 4; c++) {
				int cx = c >> 1, cz = c == 1 || c == 2 ? 1 : 0;
				v.addVertex(px + cx, py, pz + cz).setColor(color).setUv(u + cx, w + cz).setUv3(time, cover).setLineWidth(ripples);
			}
		}
	}

	private static void jumps(SubmitNodeStorage nodes, Vec3 camera) {
		long now = System.nanoTime();
		float last = Modules.JUMP_TIME.get(), strength = Modules.JUMP_ALPHA.get() / 100;
		JUMPS.removeIf(j -> (now - j.start) / 1e9f > last);
		if (JUMPS.isEmpty()) return;
		String style = Modules.JUMP_STYLE.get();
		boolean aura = style.equals("Aura");
		float kind = style.equals("Two rings") ? 1 : style.equals("Ripple") ? 2 : 0;
		add(nodes, RING, v -> {
			for (Jump j : JUMPS) {
				float size = j.size, t = Anim.clamp01((now - j.start) / 1e9f / last), out = 1 - (float) Math.pow(1 - t, 3), radius = size * (aura ? 0.75f + 0.25f * out : 0.15f + 0.85f * out), thick = 0.11f * size * (1 - t * 0.5f);
				int color = Anim.alpha(strength * (1 - t) * (1 - t * t)) << 24 | j.rgb;
				float x = (float) (j.at.x - camera.x), y = (float) (j.at.y - camera.y), z = (float) (j.at.z - camera.z), half = radius + thick * 2.6f;
				for (int c = 0; c < 4; c++) {
					float cx = c > 1 ? half : -half, cz = c == 1 || c == 2 ? half : -half;
					v.addVertex(x + cx, y, z + cz).setColor(color).setUv(cx, cz).setUv3(radius, thick).setLineWidth(kind);
				}
			}
		});
		if (aura) add(nodes, WALL, v -> {
			for (Jump j : JUMPS) {
				float size = j.size, t = Anim.clamp01((now - j.start) / 1e9f / last), out = 1 - (float) Math.pow(1 - t, 3), radius = size * (0.75f + 0.25f * out), high = size * (0.5f + 1.3f * out);
				int color = Anim.alpha(strength * (1 - t) * (1 - t * 0.4f)) << 24 | j.rgb;
				float x = (float) (j.at.x - camera.x), y = (float) (j.at.y - camera.y), z = (float) (j.at.z - camera.z);
				for (int i = 0; i < 40; i++) {
					for (int c = 0; c < 4; c++) {
						int side = i + (c >> 1), up = c == 1 || c == 2 ? 1 : 0;
						double a = side * Math.PI / 20;
						v.addVertex(x + (float) Math.cos(a) * radius, y + up * high, z + (float) Math.sin(a) * radius).setColor(color).setUv(side / 40f, up).setUv3(t * last, 24).setLineWidth(0);
					}
				}
			}
		});
	}

	/** Worked out fresh from the time every frame: a particle that leaves the box on one side is back on the other. */
	private static void motes(Minecraft mc, VertexConsumer v, Vec3 camera) {
		String kind = Modules.MOTE_KIND.get();
		boolean fly = kind.equals("Fireflies"), snow = kind.equals("Snow"), ember = kind.equals("Embers");
		int rgb = Palette.argb(Modules.MOTE_COLOR, 1) & 0xFFFFFF, count = Math.round(Modules.MOTE_COUNT.get());
		float size = Modules.MOTE_SIZE.get() * (fly ? 0.14f : snow ? 0.11f : 0.095f), alpha = Modules.MOTE_ALPHA.get() / 100;
		double time = Sky.seconds() * Modules.MOTE_SPEED.get(), wide = 26, high = 14;
		var cam = mc.gameRenderer.mainCamera();
		Vector3fc left = cam.leftVector(), up = cam.upVector(), ahead = cam.forwardVector();
		for (int i = 0; i < count; i++) {
			float a = SEEDS[i * 4], b = SEEDS[i * 4 + 1], c = SEEDS[i * 4 + 2], d = SEEDS[i * 4 + 3];
			double sway = 0.6 + a;
			double x = a * wide + Mth.sin(time * 0.31 * sway + b * 40) * (fly ? 1.4 : 0.7) + time * (b - 0.5) * 0.3;
			double y = b * high + Mth.sin(time * 0.43 * sway + c * 40) * (fly ? 0.9 : 0.25) + time * (snow ? -0.55 - 0.4 * c : ember ? 0.45 + 0.5 * c : (c - 0.5) * 0.12);
			double z = c * wide + Mth.cos(time * 0.27 * sway + a * 40) * (fly ? 1.4 : 0.7) + time * (a - 0.5) * 0.3;
			float px = (float) (wrap(x - camera.x, wide) - wide / 2), py = (float) (wrap(y - camera.y, high) - high / 2), pz = (float) (wrap(z - camera.z, wide) - wide / 2);
			float far = Math.max(Math.max(Math.abs(px), Math.abs(pz)) / (float) (wide / 2), Math.abs(py) / (float) (high / 2)), close = (float) Math.sqrt(px * px + py * py + pz * pz);
			// Nothing of it would show at the edge of the box or right in the eye; behind you neither.
			if (far >= 1 || close <= 0.6f || px * ahead.x() + py * ahead.y() + pz * ahead.z() < -1.5f) continue;
			float beat = fly ? (float) Math.pow(0.5 + 0.5 * Mth.sin(time * (1.1 + d) + d * 40), 3) : ember ? 0.6f + 0.4f * Mth.sin(time * 5 * sway + d * 40) : 0.65f + 0.35f * Mth.sin(time * 0.9 * sway + d * 40);
			float show = alpha * beat * Anim.clamp01((1 - far) * 4) * Anim.clamp01((close - 0.6f) * 1.5f);
			if (show < 0.015f) continue;
			float s = size * (0.6f + 0.8f * d) * 2;
			int color = Anim.alpha(show) << 24 | rgb;
			for (int k = 0; k < 4; k++) {
				float l = k > 1 ? 1 : -1, u = k == 1 || k == 2 ? 1 : -1;
				v.addVertex(px + (left.x() * l + up.x() * u) * s, py + (left.y() * l + up.y() * u) * s, pz + (left.z() * l + up.z() * u) * s)
					.setColor(color).setUv(l, u).setUv3(0, 0).setLineWidth(fly ? 1.8f : ember ? 1.1f : 0.7f);
			}
		}
	}

	private static double wrap(double v, double size) {
		return v - Math.floor(v / size) * size;
	}

	static float hash(int i, int salt) {
		int h = i * 0x9E3779B1 + salt * 0x85EBCA6B;
		h = (h ^ h >>> 15) * 0xC2B2AE35;
		return ((h ^ h >>> 13) & 0xFFFFFF) / (float) 0x1000000;
	}
}
