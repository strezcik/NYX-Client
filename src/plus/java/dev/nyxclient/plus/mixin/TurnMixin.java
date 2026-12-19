package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.plus.Move;
import dev.nyxclient.plus.See;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class TurnMixin {
	@Inject(method = "turn", at = @At("HEAD"), cancellable = true)
	private void nyx$freecam(double x, double y, CallbackInfo ci) {
		if (!See.FREECAM.enabled() || !((Object) this instanceof LocalPlayer)) return;
		See.FREECAM.turn(x, y);
		ci.cancel();
	}

	@Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
	private void nyx$webs(BlockState state, Vec3 speed, CallbackInfo ci) {
		if (Move.NO_SLOW.enabled() && Move.NO_SLOW_WEBS.get() && (Object) this instanceof LocalPlayer) ci.cancel();
	}

	@ModifyReturnValue(method = "getTeamColor", at = @At("RETURN"))
	private int nyx$glow(int color) {
		return ((Entity) (Object) this).level().isClientSide() && See.glows((Entity) (Object) this) ? See.glowColor() : color;
	}
}
