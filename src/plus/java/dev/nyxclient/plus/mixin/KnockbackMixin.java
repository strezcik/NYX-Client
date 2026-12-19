package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nyxclient.plus.Plus;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
abstract class KnockbackMixin {
	@WrapOperation(method = "handleSetEntityMotion", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;lerpMotion(Lnet/minecraft/world/phys/Vec3;)V"))
	private void nyx$knockback(Entity entity, Vec3 push, Operation<Void> original) {
		if (entity instanceof LocalPlayer && Plus.VELOCITY.enabled()) {
			Vec3 now = entity.getDeltaMovement();
			double side = Plus.VELOCITY_SIDE.get() / 100, up = Plus.VELOCITY_UP.get() / 100;
			push = new Vec3(now.x + (push.x - now.x) * side, now.y + (push.y - now.y) * up, now.z + (push.z - now.z) * side);
		}
		original.call(entity, push);
	}

	@ModifyExpressionValue(method = "handleExplosion", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundExplodePacket;playerKnockback()Ljava/util/Optional;"))
	private java.util.Optional<Vec3> nyx$blast(java.util.Optional<Vec3> push) {
		if (!Plus.VELOCITY.enabled() || !Plus.VELOCITY_BLASTS.get()) return push;
		double side = Plus.VELOCITY_SIDE.get() / 100, up = Plus.VELOCITY_UP.get() / 100;
		return push.map(p -> p.multiply(side, up, side));
	}
}
