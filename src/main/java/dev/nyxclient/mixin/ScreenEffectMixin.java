package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.nyxclient.module.Modules;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
abstract class ScreenEffectMixin {
	@Inject(method = "submitFire", at = @At("HEAD"))
	private static void nyx$lower(PoseStack pose, SubmitNodeCollector nodes, TextureAtlasSprite sprite, CallbackInfo ci) {
		pose.pushPose();
		if (Modules.LOW_FIRE.enabled()) pose.translate(0f, -0.4f * Modules.FIRE_LOWER.get() / 100f, 0f);
	}

	@Inject(method = "submitFire", at = @At("RETURN"))
	private static void nyx$done(PoseStack pose, SubmitNodeCollector nodes, TextureAtlasSprite sprite, CallbackInfo ci) {
		pose.popPose();
	}

	@ModifyConstant(method = "buildFireQuad", constant = @Constant(intValue = -436207617))
	private static int nyx$fireStrength(int color) {
		return Modules.LOW_FIRE.enabled() ? Math.round((color >>> 24) * Modules.FIRE_ALPHA.get() / 100) << 24 | 0xFFFFFF : color;
	}

	/** Low Totem Pop. */
	@Inject(method = "renderItemActivationAnimation", at = @At("HEAD"), cancellable = true)
	private void nyx$noTotem(CallbackInfo ci) {
		if (Modules.LOW_POP.enabled() && Modules.POP_SIZE.get() <= 0) ci.cancel();
	}

	/** Lower by the same part of the screen however far away it still is. */
	@WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
	private void nyx$lowPop(PoseStack pose, float x, float y, float z, Operation<Void> original) {
		original.call(pose, x, Modules.LOW_POP.enabled() ? y + 0.7f * z * Modules.POP_LOWER.get() / 100 : y, z);
	}

	@WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
	private void nyx$totemSize(PoseStack pose, float x, float y, float z, Operation<Void> original) {
		float f = Modules.LOW_POP.enabled() ? Modules.POP_SIZE.get() / 100 : 1;
		original.call(pose, x * f, y * f, z * f);
	}
}
