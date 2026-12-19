package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.plus.Move;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
abstract class WalkMixin {
	@ModifyReturnValue(method = "itemUseSpeedMultiplier", at = @At("RETURN"))
	private float nyx$noSlow(float speed) {
		return Move.NO_SLOW.enabled() ? 1 : speed;
	}

	@ModifyReturnValue(method = "isSlowDueToUsingItem", at = @At("RETURN"))
	private boolean nyx$sprintOn(boolean slow) {
		return slow && !Move.NO_SLOW.enabled();
	}

	@ModifyReturnValue(method = "shouldStopRunSprinting", at = @At("RETURN"))
	private boolean nyx$anyWay(boolean stop) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		return stop && !(Move.OMNI_SPRINT.enabled() && self.input.getMoveVector().lengthSquared() > 0.01 && !self.horizontalCollision && self.getFoodData().getFoodLevel() > 6);
	}

	@ModifyExpressionValue(method = "sendPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;onGround()Z"))
	private boolean nyx$noFall(boolean ground) {
		return ground || Move.landed((LocalPlayer) (Object) this);
	}
}
