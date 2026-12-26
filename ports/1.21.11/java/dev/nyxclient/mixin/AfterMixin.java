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

/** Hands and pictures of players: last of all. The world waits for its water and glass, see AfterWaterMixin. */
@Mixin(FeatureRenderDispatcher.class)
abstract class AfterMixin {
	@Shadow
	@Final
	private MultiBufferSource.BufferSource bufferSource;

	@Inject(method = "renderAllFeatures", at = @At("RETURN"))
	private void nyx$after(CallbackInfo ci) {
		if (!After.wait) After.draw(bufferSource);
	}
}
