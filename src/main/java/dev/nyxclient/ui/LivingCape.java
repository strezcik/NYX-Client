package dev.nyxclient.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.nyxclient.Nyx;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** Capes that move: painted anew off the game thread, and only while your cape is on screen. */
final class LivingCape {
	static final List<String> NAMES = List.of("Smoke", "Black sun", "Black hole", "Starfall", "Storm", "Liquid", "Contours");
	/** Pixels per skin pixel; the outside of a cape is 10 by 16 of those. */
	private static final int S = 8, W = 10 * S, H = 16 * S;
	private static final Identifier ID = Identifier.fromNamespaceAndPath(Nyx.ID, "cape/living");
	private static @Nullable DynamicTexture texture;
	private static @Nullable CompletableFuture<int[]> painting;
	private static long last;

	private LivingCape() {
	}

	static Identifier texture(String name) {
		if (texture == null) {
			texture = new DynamicTexture(() -> "Nyx cape", new NativeImage(64 * S, 32 * S, false)) {
				{
					sampler = RenderSystem.getSamplerCache().getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
				}
			};
			texture.getPixels().fillRect(0, 0, 64 * S, 32 * S, 0xFF0B0B0E);
			Minecraft.getInstance().getTextureManager().register(ID, texture);
		}
		if (painting != null && painting.isDone()) {
			if (!painting.isCompletedExceptionally()) {
				int[] px = painting.join();
				for (int y = 0; y < H; y++) {
					for (int x = 0; x < W; x++) texture.getPixels().setPixel(S + x, S + y, px[y * W + x]);
				}
				texture.upload();
			}
			painting = null;
		}
		long now = Util.getMillis();
		if (painting == null && now - last >= 40) {
			last = now;
			float time = Sky.seconds();
			painting = CompletableFuture.supplyAsync(() -> paint(name, time), Util.backgroundExecutor());
		}
		return ID;
	}

	private static int[] paint(String name, float t) {
		int[] out = new int[W * H];
		for (int y = 0; y < H; y++) {
			for (int x = 0; x < W; x++) {
				// In skin pixels, from the top left.
				float u = (x + 0.5f) / S, v = (y + 0.5f) / S;
				float edge = Math.min(Math.min(u, 10 - u), Math.min(v, 16 - v));
				float c = 0.045f + 0.93f * Math.clamp(tone(name, u, v, t), 0, 1) + (edge < 0.25f ? 0.16f : 0);
				int g = Math.clamp(Math.round(c * 255), 0, 255);
				out[y * W + x] = 0xFF000000 | g << 16 | g << 8 | Math.min(255, g + 2);
			}
		}
		return out;
	}

	private static float tone(String name, float u, float v, float t) {
		float x = u - 5, y = v - 6.2f;
		return switch (name) {
			case "Smoke" -> {
				float w = WorldSky.fbm(u * 0.28f, v * 0.24f + t * 0.16f, t * 0.07f, 4);
				float n = WorldSky.fbm(u * 0.26f + w * 2.2f, v * 0.2f + t * 0.22f, 7 + t * 0.05f + w, 5);
				yield (float) Math.pow(WorldSky.cloud(n, 0.36f, 0.74f), 1.5) * (0.25f + 0.75f * v / 16);
			}
			case "Black sun" -> {
				float r = (float) Math.sqrt(x * x + y * y), ax = x / r, ay = y / r;
				if (r < 2.55f) yield 0;
				float rays = WorldSky.fbm(ax * 2.6f + 9, ay * 2.6f, r * 0.35f - t * 0.35f, 4);
				float fine = WorldSky.noise(ax * 9, ay * 9, r * 0.5f - t * 0.8f);
				yield (float) Math.exp(-(r - 2.55f) * 7) + (float) Math.exp(-(r - 2.55f) * 0.62f) * WorldSky.cloud(rays * 0.8f + fine * 0.2f, 0.3f, 0.72f) * (0.85f + 0.15f * (float) Math.sin(t * 1.3));
			}
			case "Black hole" -> {
				float a = -0.38f, qx = x * (float) Math.cos(a) - y * (float) Math.sin(a), qy = x * (float) Math.sin(a) + y * (float) Math.cos(a);
				float r = (float) Math.sqrt(x * x + y * y), dy = qy / 0.26f, d = (float) Math.sqrt(qx * qx + dy * dy);
				double turn = Math.atan2(dy, qx) + t * 2.4 / Math.sqrt(Math.max(1, d));
				float swirl = WorldSky.fbm((float) Math.cos(turn) * 1.6f, (float) Math.sin(turn) * 1.6f, d * 1.1f, 4);
				float disk = WorldSky.cloud(d, 2.2f, 2.9f) * (1 - WorldSky.cloud(d, 3.4f, 5.6f)) * (0.25f + 1.2f * swirl) * (0.75f - 0.35f * qx / 5);
				float arc = (float) Math.exp(-Math.pow((r - 2.12f) / 0.3f, 2)) * (0.45f + 0.75f * swirl), ring = (float) Math.exp(-Math.pow((r - 1.72f) / 0.09f, 2));
				float behind = r < 1.65f ? 0 : Math.max(arc, ring);
				yield (qy > 0 || r > 1.75f ? Math.max(disk, behind) : behind) + stars(u, v, t) * WorldSky.cloud(r, 3, 5);
			}
			case "Starfall" -> {
				float c = stars(u, v, t) * 0.6f;
				for (int k = 0; k < 9; k++) {
					float speed = 0.16f + 0.2f * WorldSky.hash(k, 3, 1), run = t * speed + WorldSky.hash(k, 7, 2), round = (float) Math.floor(run), f = run - round;
					float hy = f * 24 - 3, hx = WorldSky.hash(k, (int) round, 5) * 13 - (hy - 8) * 0.28f - 0.5f;
					float along = (hy - v) * 0.963f + (u - hx) * 0.27f, across = (u - hx) * 0.963f - (hy - v) * 0.27f;
					if (along > -0.4f) c += (float) (Math.exp(-along * 0.45f) * Math.exp(-across * across * 60) * 0.8 + 1.1 * Math.exp(-(along * along + across * across) * 14));
				}
				yield c;
			}
			case "Storm" -> {
				float w = WorldSky.fbm(u * 0.25f + t * 0.05f, v * 0.3f, t * 0.06f, 4), n = WorldSky.fbm(u * 0.3f + w * 1.6f - t * 0.1f, v * 0.34f, 3 + t * 0.05f, 5);
				float c = 0.34f * WorldSky.cloud(n, 0.38f, 0.8f) * (1.1f - v / 18);
				for (int k = 0; k < 2; k++) {
					float run = t * 0.42f + k * 0.5f, f = run - (float) Math.floor(run);
					int seed = (int) Math.floor(run) * 2 + k;
					float power = (float) Math.exp(-f * 9) * (0.7f + 0.3f * (float) Math.sin(f * 90));
					if (power < 0.01f) continue;
					float at = 2.5f + 5 * WorldSky.hash(seed, 1, 1) + 4.2f * (WorldSky.fbm(seed * 3.7f, v * 0.45f, 1, 5) - 0.5f);
					float side = at + (v > 6 ? (v - 6) * (WorldSky.hash(seed, 4, 1) > 0.5f ? 0.5f : -0.5f) + 2 * (WorldSky.fbm(seed * 5.1f, v * 0.7f, 2, 4) - 0.5f) : 0);
					float d = Math.abs(u - at), d2 = v > 6 && v < 12.5f ? Math.abs(u - side) * 1.6f : 9;
					c += power * (float) (Math.exp(-d * 9) + 0.6 * Math.exp(-d2 * 9) + 0.35 * Math.exp(-d * 0.9) + 0.3 * n);
				}
				yield c;
			}
			case "Liquid" -> {
				float w = WorldSky.fbm(u * 0.16f, v * 0.13f + t * 0.03f, t * 0.06f, 3), n = WorldSky.fbm(u * 0.14f + w * 2.6f, v * 0.11f - w * 1.4f, 5 + t * 0.05f, 3);
				float s = (float) Math.sin(n * 26 + t * 0.35f) * 0.5f + 0.5f;
				yield (float) Math.pow(s, 5) + 0.16f * s + 0.25f * (float) Math.pow(1 - s, 14);
			}
			default -> {
				float h = height(u, v, t), dx = height(u + 0.1f, v, t) - h, dy = height(u, v + 0.1f, t) - h;
				float f = h - (float) Math.floor(h), d = Math.min(f, 1 - f) / Math.max(0.004f, (float) Math.sqrt(dx * dx + dy * dy) * 10);
				yield (1 - WorldSky.cloud(d, 0.06f, 0.2f)) * (Math.floorMod((int) Math.floor(h + 0.5f), 4) == 0 ? 1 : 0.42f) + 0.05f * (h % 4) / 4;
			}
		};
	}

	private static float height(float u, float v, float t) {
		return WorldSky.fbm(u * 0.17f + t * 0.012f, v * 0.17f, t * 0.05f, 3) * 17;
	}

	private static float stars(float u, float v, float t) {
		int ix = (int) Math.floor(u * 1.4f), iy = (int) Math.floor(v * 1.4f);
		float h = WorldSky.hash(ix, iy, 9);
		if (h > 0.4f) return 0;
		float dx = u * 1.4f - ix - 0.25f - 0.5f * WorldSky.hash(ix, iy, 4), dy = v * 1.4f - iy - 0.25f - 0.5f * WorldSky.hash(ix, iy, 6);
		return (float) Math.exp(-(dx * dx + dy * dy) * 90) * (0.55f + 0.45f * (float) Math.sin(t * (1 + 4 * h) + h * 99));
	}
}
