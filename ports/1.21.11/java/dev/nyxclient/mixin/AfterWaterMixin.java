package dev.nyxclient.mixin;

import dev.nyxclient.compat.After;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.ParticlesRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The particles are the first thing after water and glass in the world. */
@Mixin(ParticlesRenderState.class)
abstract class AfterWaterMixin {
	@Inject(method = "submit", at = @At("HEAD"))
	private void nyx$after(CallbackInfo ci) {
		After.wait = false;
		After.draw(Minecraft.getInstance().renderBuffers().bufferSource());
	}
}
