package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.nyxclient.ui.StreamGuard;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stream Guard's second picture. */
@Mixin(Minecraft.class)
abstract class FrameMixin {
	@Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getMainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;", ordinal = 0))
	private void nyx$viewers(boolean advance, CallbackInfo ci) {
		StreamGuard.before((Minecraft) (Object) this, advance);
	}

	@WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen()V"))
	private void nyx$you(RenderTarget main, Operation<Void> original) {
		if (!StreamGuard.present((Minecraft) (Object) this, main.getColorTextureView())) original.call(main);
	}
}
