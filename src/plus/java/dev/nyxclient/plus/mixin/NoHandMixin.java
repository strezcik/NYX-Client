package dev.nyxclient.plus.mixin;

import dev.nyxclient.plus.See;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class NoHandMixin {
	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void nyx$freecam(CallbackInfo ci) {
		if (See.FREECAM.enabled()) ci.cancel();
	}
}
