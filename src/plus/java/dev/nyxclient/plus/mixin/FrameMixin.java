package dev.nyxclient.plus.mixin;

import dev.nyxclient.plus.Plus;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class FrameMixin {
	@Inject(method = "handleAccumulatedMovement", at = @At("HEAD"))
	private void nyx$frame(CallbackInfo ci) {
		Plus.frame();
	}
}
