package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.nyxclient.plus.See;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.fabric.render.FluidRendererImpl", remap = false)
abstract class SodiumFluidMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
	private void nyx$xray(CallbackInfo ci, @Local(argsOnly = true) FluidState fluid) {
		if (See.xrayHides(fluid.createLegacyBlock())) ci.cancel();
	}
}
