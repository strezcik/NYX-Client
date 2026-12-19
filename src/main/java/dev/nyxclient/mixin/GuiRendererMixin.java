package dev.nyxclient.mixin;

import dev.nyxclient.ui.Backdrop;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiRenderer.class)
abstract class GuiRendererMixin {
	/** Keeps a sharp copy of the frame just before vanilla blurs it behind a menu. */
	@Inject(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;processBlurEffect()V"))
	private void nyx$captureBackdrop(CallbackInfo ci) {
		Backdrop.capture();
	}
}
