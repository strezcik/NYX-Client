package dev.nyxclient.mixin;

import dev.nyxclient.ui.WorldFx;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@Inject(method = "submitFeatures", at = @At("RETURN"))
	private void nyx$effects(LevelRenderState state, SubmitNodeCollector nodes, boolean outline, CallbackInfo ci) {
		if (nodes instanceof SubmitNodeStorage storage) WorldFx.submit(storage, state.cameraRenderState.pos);
	}
}
