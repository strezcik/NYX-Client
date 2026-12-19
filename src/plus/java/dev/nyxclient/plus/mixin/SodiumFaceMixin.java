package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.plus.See;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Sodium decides on its own which sides of a block are covered. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.model.AbstractBlockRenderContext", remap = false)
abstract class SodiumFaceMixin {
	@ModifyReturnValue(method = "shouldDrawSide", at = @At("RETURN"), require = 0)
	private boolean nyx$xray(boolean draws) {
		return draws || See.xrayOn();
	}
}
