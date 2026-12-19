package dev.nyxclient.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Window.class)
abstract class WindowMixin {
	@Shadow
	private boolean exclusiveFullscreen;

	@Shadow
	protected abstract boolean applyBorderlessFullscreenWindow();

	/**
	 * Some monitors and drivers refuse exclusive fullscreen (DISP_CHANGE_FAILED), and vanilla then
	 * just stays windowed, so F11 seems dead. Fall back to borderless fullscreen for this session.
	 */
	@Inject(method = "applyFullscreen", at = @At("RETURN"), cancellable = true)
	private void nyx$fallback(CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() || !exclusiveFullscreen) return;
		exclusiveFullscreen = false;
		cir.setReturnValue(applyBorderlessFullscreenWindow());
	}
}
