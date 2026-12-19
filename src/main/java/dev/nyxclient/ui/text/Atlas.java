package dev.nyxclient.ui.text;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import java.nio.ByteBuffer;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.nyxclient.Nyx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;
import org.jspecify.annotations.Nullable;

/** One single-channel texture holding every baked glyph, filled shelf by shelf. */
final class Atlas {
	static final int SIZE = 4096;
	/** Empty texels between cells so linear filtering never bleeds a neighbour in. */
	private static final int GAP = 2;

	static final Identifier ID = Identifier.fromNamespaceAndPath(Nyx.ID, "letters");

	private static @Nullable GpuTexture texture;
	private static @Nullable GpuTextureView view;
	private static @Nullable TextureSetup setup;
	private static int shelfX = GAP, shelfY = GAP, shelfH;

	private Atlas() {
	}

	private static GpuTexture texture() {
		if (texture == null) {
			var device = RenderSystem.getDevice();
			texture = device.createTexture("Nyx text", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.R8_UNORM, SIZE, SIZE, 1, 1);
			// New textures hold garbage; clear it in strips so the gaps really are empty.
			ByteBuffer zeros = MemoryUtil.memCalloc(SIZE * 256);
			try {
				for (int y = 0; y < SIZE; y += 256) {
					device.createCommandEncoder().writeToTexture(texture, zeros, 0, 0, 0, y, SIZE, 256);
				}
			} finally {
				MemoryUtil.memFree(zeros);
			}
			view = device.createTextureView(texture);
			setup = TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			// Under a name too: that is how render types in the world find their texture.
			Minecraft.getInstance().getTextureManager().register(ID, new AbstractTexture() {
				{
					texture = Atlas.texture;
					textureView = view;
					sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
				}
			});
		}
		return texture;
	}

	static GpuTextureView view() {
		texture();
		return view;
	}

	static TextureSetup setup() {
		texture();
		return setup;
	}

	/** Copies a w×h distance field into a free cell; returns its top-left texel or null when full. */
	static int @Nullable [] place(ByteBuffer pixels, int w, int h) {
		if (shelfX + w + GAP > SIZE) {
			shelfX = GAP;
			shelfY += shelfH + GAP;
			shelfH = 0;
		}
		if (shelfY + h + GAP > SIZE) return null;
		int x = shelfX, y = shelfY;
		shelfX += w + GAP;
		shelfH = Math.max(shelfH, h);
		RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture(), pixels, 0, 0, x, y, w, h);
		return new int[]{x, y};
	}
}
