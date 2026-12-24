package dev.nyxclient.mixin;

import dev.nyxclient.ui.Shots;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screenshot.class)
abstract class ScreenshotMixin {
	@Inject(method = "grab(Lnet/minecraft/client/Minecraft;Z)V", at = @At("HEAD"), cancellable = true)
	private static void nyx$take(Minecraft mc, boolean panorama, CallbackInfo ci) {
		if (!panorama && Shots.take(mc)) ci.cancel();
	}
}
