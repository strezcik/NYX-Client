package dev.nyxclient.mixin;

import dev.nyxclient.ui.WorldSky;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Options.class)
abstract class CloudsMixin {
	/** Only the renderer asks here, so the player's own cloud setting is untouched. */
	@Inject(method = "getCloudStatus", at = @At("HEAD"), cancellable = true)
	private void nyx$noClouds(CallbackInfoReturnable<CloudStatus> cir) {
		if (WorldSky.active()) cir.setReturnValue(CloudStatus.OFF);
	}
}
