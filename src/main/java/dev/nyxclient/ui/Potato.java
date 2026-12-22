package dev.nyxclient.ui;

import dev.nyxclient.mixin.SpriteContentsAccess;
import dev.nyxclient.module.Modules;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.server.packs.resources.Resource;

/** Potato Mode: block textures shrink before they reach the graphics card. */
public final class Potato {
	/** Pixels across a block texture the loaded ones were made with; 0 is untouched. */
	private static int loaded;

	private Potato() {
	}

	private static int pixels() {
		if (!Modules.POTATO.enabled()) return 0;
		return switch (Modules.POTATO_BLOCKS.get()) {
			case "8 pixels" -> 8;
			case "4 pixels" -> 4;
			case "2 pixels" -> 2;
			case "One color" -> 1;
			default -> 0;
		};
	}

	/** Loads the textures again once you are done choosing. */
	public static void tick(Minecraft mc) {
		if (pixels() == loaded || mc.gui.screen() != null || mc.gui.overlay() != null) return;
		loaded = pixels();
		mc.reloadResourcePacks();
	}

	public static SpriteResourceLoader wrap(SpriteResourceLoader loader) {
		int chosen = loaded = pixels();
		if (chosen == 0) return loader;
		return (id, resource) -> {
			// Coarser flames lose their gaps and become a solid block in the way.
			int size = id.getPath().matches("block/(soul_)?fire_[01]") ? Math.max(4, chosen) : chosen;
			SpriteContents c = loader.loadSprite(id, resource);
			return c != null && id.getPath().startsWith("block/") && c.width() > size && c.width() % size == 0 && c.height() % (c.width() / size) == 0 ? shrink(c, resource, c.width() / size) : c;
		};
	}

	private static SpriteContents shrink(SpriteContents c, Resource resource, int by) {
		NativeImage from = ((SpriteContentsAccess) c).nyx$image();
		if (from.getHeight() % by != 0 || from.getWidth() % by != 0) return c;
		Optional<AnimationMetadataSection> animation;
		Optional<TextureMetadataSection> texture;
		try {
			animation = resource.metadata().getSection(AnimationMetadataSection.TYPE);
			texture = resource.metadata().getSection(TextureMetadataSection.TYPE);
		} catch (IOException e) {
			return c;
		}
		NativeImage to = new NativeImage(from.getWidth() / by, from.getHeight() / by, false);
		for (int y = 0; y < to.getHeight(); y++) {
			for (int x = 0; x < to.getWidth(); x++) to.setPixel(x, y, average(from, x * by, y * by, by));
		}
		SpriteContents out = new SpriteContents(c.name(), new FrameSize(c.width() / by, c.height() / by), to, animation, List.of(), texture);
		c.close();
		return out;
	}

	/** See-through pixels don't darken the rest; holes stay holes unless a third of the square is filled. */
	private static int average(NativeImage image, int x0, int y0, int n) {
		int a = 0, r = 0, g = 0, b = 0, filled = 0;
		boolean glass = false;
		for (int y = y0; y < y0 + n; y++) {
			for (int x = x0; x < x0 + n; x++) {
				int p = image.getPixel(x, y), pa = p >>> 24;
				if (pa == 0) continue;
				if (pa < 250) glass = true;
				filled++;
				a += pa;
				r += (p >> 16 & 255) * pa;
				g += (p >> 8 & 255) * pa;
				b += (p & 255) * pa;
			}
		}
		if (a == 0 || !glass && filled * 3 < n * n) return 0;
		return (glass ? a / (n * n) : 255) << 24 | r / a << 16 | g / a << 8 | b / a;
	}
}
