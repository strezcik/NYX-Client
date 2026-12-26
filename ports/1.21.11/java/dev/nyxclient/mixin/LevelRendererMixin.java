package dev.nyxclient.mixin;

import dev.nyxclient.ui.WorldFx;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.state.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@Inject(method = "submitBlockEntities", at = @At("RETURN"))
	private void nyx$effects(com.mojang.blaze3d.vertex.PoseStack pose, LevelRenderState state, SubmitNodeStorage nodes, CallbackInfo ci) {
		WorldFx.submit(nodes, state.cameraRenderState.pos);
	}

	@Inject(method = "submitEntities", at = @At("HEAD"))
	private void nyx$waitForWater(CallbackInfo ci) {
		dev.nyxclient.compat.After.wait = true;
	}
}
