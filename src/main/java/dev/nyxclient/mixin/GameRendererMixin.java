package dev.nyxclient.mixin;

import org.spongepowered.asm.mixin.injection.ModifyArg;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.nyxclient.Nyx;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Bloom;
import dev.nyxclient.ui.CameraGlide;
import dev.nyxclient.ui.HandAura;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Shadow
	@Final
	private GameRenderState gameRenderState;

	@Inject(method = "extract", at = @At("RETURN"))
	private void nyx$effects(DeltaTracker delta, boolean advance, CallbackInfo ci) {
		int color = Math.round(Modules.SATURATION_AMOUNT.get());
		if (Modules.SATURATION.enabled() && color != 100 && gameRenderState.shouldRenderLevel) {
			gameRenderState.requestedPostEffects.add(Identifier.fromNamespaceAndPath(Nyx.ID, "saturation_" + color));
		}
		if (Modules.GLINT.enabled()) {
			gameRenderState.optionsRenderState.glintSpeed = 0.5 * Modules.GLINT_SPEED.get();
			gameRenderState.optionsRenderState.glintStrength = Modules.GLINT_STRENGTH.get() / 100;
		}
		if (Modules.MOTION_BLUR.enabled() && gameRenderState.shouldRenderLevel) gameRenderState.requestedPostEffects.add(Modules.MOTION_BLUR.effect());
	}

	/** Weaker fog lets the sky through at the horizon too, where only this color is. */
	@ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lorg/joml/Vector4f;ZZ)V"), index = 4)
	private Vector4f nyx$horizon(Vector4f fog) {
		var sky = gameRenderState.levelRenderState.skyRenderState;
		if (!Modules.FOG.enabled() || fog.w >= 1 || sky.skybox != net.minecraft.world.level.dimension.DimensionType.Skybox.OVERWORLD || sky.skyColor == null) return fog;
		return new Vector4f(sky.skyColor, 1).lerp(new Vector4f(fog.x, fog.y, fog.z, 1), fog.w);
	}

	@Inject(method = "renderLevel", at = @At("RETURN"))
	private void nyx$bloom(CallbackInfo ci) {
		if (Modules.BLOOM.enabled()) Bloom.draw();
	}

	/** No hand floating around while the camera is still on its way back to your eyes. */
	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void nyx$gliding(CallbackInfo ci) {
		if (CameraGlide.moving() && ((GameRenderer) (Object) this).mainCamera().isDetached()) ci.cancel();
	}

	/** Hand Aura: the hand goes into a picture of its own first. */
	@WrapOperation(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"))
	private RenderPass nyx$aura(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clear, GpuTextureView depth, OptionalDouble clearDepth, Operation<RenderPass> original,
			@Share("frame") LocalRef<GpuTextureView> frame) {
		if (!HandAura.shows()) return original.call(encoder, label, color, clear, depth, clearDepth);
		frame.set(color);
		return original.call(encoder, label, HandAura.target(), Optional.of(new Vector4f(0)), depth, clearDepth);
	}

	@Inject(method = "renderItemInHand", at = @At("RETURN"))
	private void nyx$auraDone(CameraRenderState camera, PlayerRenderState player, GpuTextureView depth, CallbackInfo ci, @Share("frame") LocalRef<GpuTextureView> frame) {
		if (frame.get() != null) HandAura.finish(frame.get(), depth);
	}

	/** No Hurt Cam: skip the damage shake, but keep the tilt when dying. */
	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void nyx$noHurtCam(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
		if (Modules.NO_HURT_CAM.enabled() && !cameraState.entityRenderState.isDeadOrDying) ci.cancel();
	}
}
