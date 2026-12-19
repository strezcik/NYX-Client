package dev.nyxclient.plus.mixin;

import dev.nyxclient.plus.Plus;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
abstract class HitMixin {
	@Inject(method = "attack", at = @At("HEAD"))
	private void nyx$before(Player player, Entity entity, CallbackInfo ci) {
		Plus.beforeHit(entity);
	}

	@Inject(method = "attack", at = @At("RETURN"))
	private void nyx$after(Player player, Entity entity, CallbackInfo ci) {
		Plus.afterHit();
	}
}
