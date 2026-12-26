package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientClockManager.class)
abstract class ClockMixin {
	@Inject(method = "getTotalTicks", at = @At("RETURN"), cancellable = true)
	private void nyx$time(CallbackInfoReturnable<Long> cir) {
		if (Modules.TIME.active()) cir.setReturnValue(Modules.TIME.apply(cir.getReturnValueJ()));
	}
}
