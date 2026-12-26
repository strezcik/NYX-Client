package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import com.llamalad7.mixinextras.sugar.Local;
import dev.nyxclient.ui.WorldSky;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
abstract class FogMixin {
	@Inject(method = "setupFog", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;mapBuffer(Lcom/mojang/blaze3d/buffers/GpuBuffer;ZZ)Lcom/mojang/blaze3d/buffers/GpuBuffer$MappedView;"))
	private void nyx$horizon(Camera camera, int chunks, DeltaTracker delta, float darken, ClientLevel level, CallbackInfoReturnable<Vector4f> cir, @Local FogData fog, @Local Vector4f color) {
		boolean blind = camera.entity() instanceof LivingEntity e && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS));
		if (Modules.FOG.enabled() && !blind) dev.nyxclient.ui.Fog.change(fog, color, camera.getFluidInCamera(), level, chunks * 16);
		if (camera.getFluidInCamera() == FogType.NONE && !blind && WorldSky.active()) WorldSky.fog(color);
	}
}
