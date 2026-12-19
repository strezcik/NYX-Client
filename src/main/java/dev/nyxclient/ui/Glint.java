package dev.nyxclient.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.nyxclient.module.Modules;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Custom Glint: another picture in place of the one Minecraft lets run over enchanted things. */
public final class Glint {
	private static final int SIZE = 128;
	private static String setup = "";

	private Glint() {
	}

	public static void tick(Minecraft mc) {
		String now = Modules.GLINT.enabled() ? Modules.GLINT_STYLE.get() + Modules.GLINT_COLOR.get() : "";
		if (now.equals(setup)) return;
		setup = now;
		for (Identifier id : List.of(ItemFeatureRenderer.ENCHANTED_GLINT_ITEM, ItemFeatureRenderer.ENCHANTED_GLINT_ARMOR)) {
			// Without one of ours, the game loads its own again.
			mc.getTextureManager().release(id);
			if (now.isEmpty()) continue;
			try {
				NativeImage image = paint(mc, id);
				mc.getTextureManager().register(id, new DynamicTexture(() -> "Nyx glint", image) {
					{
						sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
					}
				});
			} catch (Exception e) {
				LogUtils.getLogger().warn("Can't paint the glint: {}", e.toString());
			}
		}
	}

	private static NativeImage paint(Minecraft mc, Identifier id) throws Exception {
		int rgb = Palette.argb(Modules.GLINT_COLOR, 1);
		String style = Modules.GLINT_STYLE.get();
		if (style.equals("Classic")) {
			try (var in = mc.getResourceManager().open(id); NativeImage from = NativeImage.read(in)) {
				NativeImage out = new NativeImage(from.getWidth(), from.getHeight(), false);
				for (int y = 0; y < out.getHeight(); y++) {
					for (int x = 0; x < out.getWidth(); x++) {
						int c = from.getPixel(x, y);
						out.setPixel(x, y, tint(rgb, Math.max(c >> 16 & 255, Math.max(c >> 8 & 255, c & 255)) / 255f));
					}
				}
				return out;
			}
		}
		NativeImage out = new NativeImage(SIZE, SIZE, false);
		for (int y = 0; y < SIZE; y++) {
			for (int x = 0; x < SIZE; x++) out.setPixel(x, y, tint(rgb, light(style, x / (float) SIZE, y / (float) SIZE)));
		}
		return out;
	}

	private static int tint(int rgb, float v) {
		v = Mth.clamp(v, 0, 1);
		return 0xFF000000 | (int) ((rgb >> 16 & 255) * v) << 16 | (int) ((rgb >> 8 & 255) * v) << 8 | (int) ((rgb & 255) * v);
	}

	/** Every picture goes on where it ends, in both directions. */
	private static float light(String style, float u, float v) {
		float turn = (float) (Math.PI * 2);
		return switch (style) {
			case "Silk" -> {
				float bend = Mth.sin(turn * (u + v)) * 0.12f + Mth.sin(turn * (2 * v - u)) * 0.07f;
				float w = 0.5f + 0.5f * Mth.sin(turn * (2 * u + v + bend * 2)), w2 = 0.5f + 0.5f * Mth.sin(turn * (u - 3 * v + bend * 3));
				yield 0.08f + 0.75f * w * w * w + 0.25f * w2 * w2 * w2 * w2;
			}
			case "Lines" -> {
				float at = Mth.frac(u * 3 + v * 3), line = Math.abs(at - 0.5f) * 2, thin = Math.abs(Mth.frac(at + 0.22f) - 0.5f) * 2;
				yield Math.max((float) Math.exp(-line * line * 60), 0.5f * (float) Math.exp(-thin * thin * 400));
			}
			case "Stars" -> {
				float best = 0;
				int cells = 7, cx = (int) (u * cells), cy = (int) (v * cells);
				for (int i = -1; i <= 1; i++) {
					for (int j = -1; j <= 1; j++) {
						int gx = Math.floorMod(cx + i, cells), gy = Math.floorMod(cy + j, cells);
						float size = hash(gx, gy, 3), dx = Math.abs(u * cells - cx - i - 0.2f - 0.6f * hash(gx, gy, 1)), dy = Math.abs(v * cells - cy - j - 0.2f - 0.6f * hash(gx, gy, 2));
						if (size < 0.35f) continue;
						// Four thin rays and a core.
						float rays = (float) (Math.exp(-dx * 9 - dy * 60) + Math.exp(-dy * 9 - dx * 60));
						best = Math.max(best, size * (rays + (float) Math.exp(-(dx * dx + dy * dy) * 220)));
					}
				}
				yield best;
			}
			default -> {
				// Smoke
				float n = noise(u, v, 4) * 0.5f + noise(u, v, 8) * 0.3f + noise(u, v, 16) * 0.2f;
				yield Mth.clamp((n - 0.36f) * 2.6f, 0, 1);
			}
		};
	}

	private static float noise(float u, float v, int cells) {
		float x = u * cells, y = v * cells;
		int ix = (int) x, iy = (int) y;
		float fx = x - ix, fy = y - iy;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		int nx = (ix + 1) % cells, ny = (iy + 1) % cells;
		return Mth.lerp(fy, Mth.lerp(fx, hash(ix, iy, cells), hash(nx, iy, cells)), Mth.lerp(fx, hash(ix, ny, cells), hash(nx, ny, cells)));
	}

	private static float hash(int x, int y, int salt) {
		int h = x * 0x9E3779B1 + y * 0x85EBCA6B + salt * 0x27D4EB2F;
		h = (h ^ h >>> 15) * 0xC2B2AE35;
		return ((h ^ h >>> 13) & 0xFFFFFF) / (float) 0x1000000;
	}
}
