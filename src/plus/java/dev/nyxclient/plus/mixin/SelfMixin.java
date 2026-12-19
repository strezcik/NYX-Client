package dev.nyxclient.plus.mixin;

import dev.nyxclient.plus.Aim;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class SelfMixin {
	@Inject(method = "sendPosition", at = @At("HEAD"))
	private void nyx$look(CallbackInfo ci) {
		Aim.begin((LocalPlayer) (Object) this);
	}

	@Inject(method = "sendPosition", at = @At("RETURN"))
	private void nyx$lookBack(CallbackInfo ci) {
		Aim.end((LocalPlayer) (Object) this);
	}
}
