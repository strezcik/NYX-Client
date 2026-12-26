package dev.nyxclient.mixin;

import dev.nyxclient.compat.After;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The particles are the first thing after water and glass, in the world and in pictures of players alike. */
@Mixin(FeatureRenderDispatcher.class)
abstract class AfterMixin {
	@Shadow
	@Final
	private MultiBufferSource.BufferSource bufferSource;

	@Inject(method = "renderTranslucentParticles", at = @At("HEAD"))
	private void nyx$after(CallbackInfo ci) {
		After.draw(bufferSource);
	}
}
