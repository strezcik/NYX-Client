package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.plus.Plus;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class ReachMixin {
	@ModifyReturnValue(method = "entityInteractionRange", at = @At("RETURN"))
	private double nyx$hit(double range) {
		return (Object) this instanceof LocalPlayer && Plus.REACH.enabled() ? Math.max(range, Plus.REACH_HIT.get()) : range;
	}

	@ModifyReturnValue(method = "getAttackStrengthScale", at = @At("RETURN"))
	private float nyx$ready(float strength) {
		return (Object) this instanceof LocalPlayer && Plus.ready() ? 1 : strength;
	}

	@ModifyReturnValue(method = "blockInteractionRange", at = @At("RETURN"))
	private double nyx$build(double range) {
		return (Object) this instanceof LocalPlayer && Plus.REACH.enabled() ? Math.max(range, Plus.REACH_BUILD.get()) : range;
	}
}
