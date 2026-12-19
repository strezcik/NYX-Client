package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.nyxclient.plus.Move;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.DeltaTracker$Timer")
abstract class TimerMixin {
	@ModifyExpressionValue(method = "advanceGameTime", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/floats/FloatUnaryOperator;apply(F)F"))
	private float nyx$speed(float perTick) {
		return Move.TIMER.enabled() ? perTick / Move.TIMER_SPEED.get() : perTick;
	}
}
