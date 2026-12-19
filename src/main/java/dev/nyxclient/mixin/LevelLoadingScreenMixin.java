package dev.nyxclient.mixin;

import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLoadingScreen.class)
abstract class LevelLoadingScreenMixin {
	/** The pixel chunk map is dropped; the bar and dots below carry the progress. */
	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/LevelLoadingScreen;extractChunksForRendering(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIILnet/minecraft/server/level/progress/ChunkLoadStatusView;)V"))
	private void nyx$chunks(GuiGraphicsExtractor g, int x, int y, int size, int spacing, net.minecraft.server.level.progress.ChunkLoadStatusView view) {
		// Under Nyx the dots go with the progress bar instead (see below).
		if (!VanillaStyle.active) {
			LevelLoadingScreen.extractChunksForRendering(g, x, y, size, spacing, view);
		}
	}

	@Inject(method = "drawProgressBar", at = @At("HEAD"), cancellable = true)
	private void nyx$bar(GuiGraphicsExtractor g, int left, int top, int width, int height, float progress, CallbackInfo ci) {
		if (!VanillaStyle.active) return;
		VanillaStyle.bar(g, left, top + 2, width, 2, progress, 1f);
		VanillaStyle.dots(g, left + width / 2f, top + 22, 3, 1f);
		ci.cancel();
	}
}
