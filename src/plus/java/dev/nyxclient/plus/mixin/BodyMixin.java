package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.plus.Move;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class BodyMixin {
	@ModifyReturnValue(method = "maxUpStep", at = @At("RETURN"))
	private float nyx$step(float height) {
		// The same number says how deep a drop the edge guard lets you walk down.
		return Move.STEP.enabled() && (Object) this instanceof LocalPlayer p && !p.isShiftKeyDown() && !Move.staysOnEdge(p) ? Math.max(height, Move.STEP_HEIGHT.get()) : height;
	}

	@ModifyReturnValue(method = "canStandOnFluid", at = @At("RETURN"))
	private boolean nyx$jesus(boolean stands) {
		return stands || nyx$walksOnWater();
	}

	@ModifyReturnValue(method = "getLiquidCollisionShape", at = @At("RETURN"))
	private VoxelShape nyx$surface(VoxelShape shape) {
		return nyx$walksOnWater() ? Shapes.box(0, 0, 0, 1, 0.875, 1) : shape;
	}

	@Unique
	private boolean nyx$walksOnWater() {
		return Move.JESUS.enabled() && (Object) this instanceof LocalPlayer p && !p.isShiftKeyDown() && p.fallDistance < 3;
	}

	@ModifyReturnValue(method = "getJumpPower(F)F", at = @At("RETURN"))
	private float nyx$higher(float power) {
		return Move.HIGH_JUMP.enabled() && (Object) this instanceof LocalPlayer ? power * Move.HIGH_JUMP_POWER.get() : power;
	}

	@Inject(method = "jumpFromGround", at = @At("RETURN"))
	private void nyx$further(CallbackInfo ci) {
		if ((Object) this instanceof LocalPlayer p) Move.jumped(p);
	}
}
