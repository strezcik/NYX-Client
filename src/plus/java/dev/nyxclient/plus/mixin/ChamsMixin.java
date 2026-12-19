package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.nyxclient.plus.Chams;
import dev.nyxclient.plus.See;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class ChamsMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("RETURN"))
	private void nyx$color(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo ci) {
		state.setData(Chams.COLOR, See.chams(entity));
	}

	/** The flat one first, over everything; the real one covers it wherever it can be seen. */
	@WrapOperation(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V"))
	private void nyx$flat(SubmitNodeCollector out, Model<?> model, Object state, PoseStack pose, RenderType type, int light, int overlay, int tint, @Nullable UvMapping sprite, int outline, Operation<Void> original) {
		Integer color = ((LivingEntityRenderState) state).getData(Chams.COLOR);
		if (color != null && color != 0) Chams.submit(out, model, state, pose, ((LivingEntityRenderer<?, LivingEntityRenderState, ?>) (Object) this).getTextureLocation((LivingEntityRenderState) state), light, overlay, color);
		original.call(out, model, state, pose, type, light, overlay, tint, sprite, outline);
	}
}
