package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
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
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FogRenderer.class)
abstract class FogMixin {
	@ModifyReturnValue(method = "setupFog", at = @At("RETURN"))
	private FogData nyx$horizon(FogData fog, Camera camera, int chunks, DeltaTracker delta, float darken, ClientLevel level) {
		boolean blind = camera.entity() instanceof LivingEntity e && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS));
		if (Modules.FOG.enabled() && !blind) dev.nyxclient.ui.Fog.change(fog, camera.getFluidInCamera(), level, chunks * 16);
		if (camera.getFluidInCamera() == FogType.NONE && !blind && WorldSky.active()) WorldSky.fog(fog.color);
		return fog;
	}
}
