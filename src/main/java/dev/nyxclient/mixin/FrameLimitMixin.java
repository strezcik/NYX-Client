package dev.nyxclient.mixin;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import dev.nyxclient.module.Modules;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FramerateLimitTracker.class)
abstract class FrameLimitMixin {
	/** The game rests while you are in another window. */
	@Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
	private void nyx$rest(CallbackInfoReturnable<Integer> cir) {
		if (Modules.PERFORMANCE.enabled() && !Minecraft.getInstance().getWindow().isFocused()) {
			cir.setReturnValue(Math.min(cir.getReturnValueI(), Math.round(Modules.BACKGROUND_FPS.get())));
		}
	}
}
