package dev.nyxclient.ui;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import org.jspecify.annotations.Nullable;

/**
 * A sharp copy of the frame, taken just before vanilla blurs the screen behind a menu.
 * Glass paints it back everywhere except inside a panel, so only the panel looks blurred.
 */
public final class Backdrop {
	private static @Nullable TextureTarget copy;
	private static boolean wanted;

	private Backdrop() {
	}

	/** Called while a screen builds its frame; the copy is filled later in the same frame. */
	public static TextureSetup request() {
		RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		if (copy == null) {
			copy = new TextureTarget("Nyx backdrop", main.width, main.height, GpuFormat.RGBA8_UNORM, null);
		} else if (copy.width != main.width || copy.height != main.height) {
			copy.resize(main.width, main.height);
		}
		wanted = true;
		return TextureSetup.singleTexture(copy.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
	}

	/** Called by GuiRendererMixin right before vanilla's blur runs. */
	public static void capture() {
		if (!wanted || copy == null || StreamGuard.clean()) return;
		wanted = false;
		RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		// The window can change size mid-frame (leaving exclusive fullscreen): skip that one frame.
		if (copy.width != main.width || copy.height != main.height) return;
		copy.copyColorFrom(main);
	}
}
