package dev.nyxclient.mixin;

import org.spongepowered.asm.mixin.injection.ModifyArg;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.nyxclient.Nyx;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Bloom;
import dev.nyxclient.ui.CameraGlide;
import dev.nyxclient.ui.HandAura;
import dev.nyxclient.ui.StreamGuard;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Shadow
	@Final
	private CrossFrameResourcePool resourcePool;

	@ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlobalSettingsUniform;update(IIDJLnet/minecraft/client/DeltaTracker;ILnet/minecraft/client/Camera;Z)V"), index = 2)
	private double nyx$glint(double strength) {
		return Modules.GLINT.enabled() ? Modules.GLINT_STRENGTH.get() / 100 : strength;
	}

	/** The world only; the hand keeps its size. */
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void nyx$zoom(Camera camera, float partialTicks, boolean world, CallbackInfoReturnable<Float> cir) {
		float f = Modules.ZOOM.factor();
		if (world && Math.abs(f - 1f) > 0.001f) cir.setReturnValue(cir.getReturnValueF() / f);
	}

	/** One slot for an effect is all this version has, and that is the creeper's. */
	@Inject(method = "renderLevel", at = @At("RETURN"), order = 1500)
	private void nyx$effects(CallbackInfo ci) {
		int color = Math.round(Modules.SATURATION_AMOUNT.get());
		if (Modules.SATURATION.enabled() && color != 100) nyx$effect(Identifier.fromNamespaceAndPath(Nyx.ID, "saturation_" + color));
		if (Modules.MOTION_BLUR.enabled()) nyx$effect(Modules.MOTION_BLUR.effect());
	}

	@Unique
	private void nyx$effect(Identifier id) {
		var chain = Minecraft.getInstance().getShaderManager().getPostChain(id, LevelTargetBundle.MAIN_TARGETS);
		if (chain != null) chain.process(Minecraft.getInstance().getMainRenderTarget(), resourcePool);
	}

	/** Weaker fog lets the sky through at the horizon too, where only this color is. */
	@ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"), index = 8)
	private Vector4f nyx$horizon(Vector4f fog) {
		Minecraft mc = Minecraft.getInstance();
		if (!Modules.FOG.enabled() || fog.w >= 1 || mc.level.dimensionType().skybox() != net.minecraft.world.level.dimension.DimensionType.Skybox.OVERWORLD) return fog;
		int sky = mc.gameRenderer.getMainCamera().attributeProbe().getValue(net.minecraft.world.attribute.EnvironmentAttributes.SKY_COLOR, 1);
		return new Vector4f(dev.nyxclient.compat.Old.color(sky), 1).lerp(new Vector4f(fog.x, fog.y, fog.z, 1), fog.w);
	}

	@Inject(method = "renderLevel", at = @At("RETURN"))
	private void nyx$bloom(CallbackInfo ci) {
		if (Modules.BLOOM.enabled()) Bloom.draw();
	}

	/** No hand floating around while the camera is still on its way back to your eyes. */
	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
	private void nyx$gliding(CallbackInfo ci) {
		if (CameraGlide.moving() && ((GameRenderer) (Object) this).getMainCamera().isDetached()) ci.cancel();
	}

	/** Hand Aura: the hand goes into a picture of its own. This version draws it inside this one call. */
	@WrapOperation(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/player/LocalPlayer;I)V"))
	private void nyx$aura(ItemInHandRenderer hands, float partialTicks, PoseStack pose, SubmitNodeCollector nodes, LocalPlayer player, int light, Operation<Void> original) {
		if (!HandAura.shows()) {
			original.call(hands, partialTicks, pose, nodes, player, light);
			return;
		}
		RenderSystem.outputColorTextureOverride = HandAura.target();
		HandAura.clear();
		try {
			original.call(hands, partialTicks, pose, nodes, player, light);
		} finally {
			RenderSystem.outputColorTextureOverride = null;
		}
		var main = Minecraft.getInstance().getMainRenderTarget();
		HandAura.finish(main.getColorTextureView(), main.getDepthTextureView());
	}

	/** Viewers of a stream see no Nyx screens. */
	@ModifyExpressionValue(method = "render", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;screen:Lnet/minecraft/client/gui/screens/Screen;"))
	private Screen nyx$forViewers(Screen screen) {
		return StreamGuard.screen(screen);
	}

	/** No Hurt Cam: skip the damage shake, but keep the tilt when dying. */
	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void nyx$noHurtCam(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
		if (Modules.NO_HURT_CAM.enabled() && !(Minecraft.getInstance().getCameraEntity() instanceof LivingEntity e && e.isDeadOrDying())) ci.cancel();
	}
}
