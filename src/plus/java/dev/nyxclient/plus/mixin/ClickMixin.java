package dev.nyxclient.plus.mixin;

import dev.nyxclient.plus.Plus;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class ClickMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void nyx$wait(CallbackInfoReturnable<Boolean> cir) {
		if (Plus.holdClick()) cir.setReturnValue(false);
	}
}
