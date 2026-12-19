package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class SwingMixin {
	/** Swing Speed: only how your own arm moves on your screen. */
	@Inject(method = "getModifiedSwingDuration", at = @At("RETURN"), cancellable = true)
	private void nyx$swing(SwingAnimation animation, CallbackInfoReturnable<Integer> cir) {
		if (Modules.SWING.enabled() && (Object) this instanceof LocalPlayer) cir.setReturnValue(Math.max(1, Math.round(cir.getReturnValueI() / Modules.SWING_SPEED.get())));
	}
}
