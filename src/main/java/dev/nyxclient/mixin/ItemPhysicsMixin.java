package dev.nyxclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.nyxclient.module.Modules;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dropped items lie on the ground and tumble while falling. */
@Mixin(ItemEntityRenderer.class)
abstract class ItemPhysicsMixin {
	@Unique
	private static final RenderStateDataKey<Boolean> nyx$GROUND = RenderStateDataKey.create(() -> "nyx ground");

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V", at = @At("RETURN"))
	private void nyx$ground(ItemEntity entity, ItemEntityRenderState state, float partialTicks, CallbackInfo ci) {
		state.setData(nyx$GROUND, entity.onGround());
	}

	@Redirect(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
	private void nyx$height(PoseStack pose, float x, float y, float z, ItemEntityRenderState state, PoseStack p, SubmitNodeCollector nodes, CameraRenderState camera) {
		if (!Modules.ITEM_PHYSICS.enabled()) {
			pose.translate(x, y, z);
			return;
		}
		var box = state.item.getModelBoundingBox();
		pose.translate(0f, box.getZsize() > 0.0625 ? (float) -box.minY : 0.03f, 0f);
	}

	@Redirect(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotate(Lcom/mojang/math/Axis;F)V"))
	private void nyx$lie(PoseStack pose, Axis axis, float spin, ItemEntityRenderState state, PoseStack p, SubmitNodeCollector nodes, CameraRenderState camera) {
		if (!Modules.ITEM_PHYSICS.enabled()) {
			pose.rotate(axis, spin);
			return;
		}
		boolean ground = state.getDataOrDefault(nyx$GROUND, false), flat = state.item.getModelBoundingBox().getZsize() <= 0.0625;
		pose.rotate(Axis.YP, state.bobOffset);
		if (!ground) pose.rotate(Axis.XP, state.ageInTicks * 0.35f);
		else if (flat) pose.rotateDegrees(Axis.XP, 90f);
	}
}
