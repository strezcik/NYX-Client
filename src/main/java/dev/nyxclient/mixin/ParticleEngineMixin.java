package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Particles that are switched off one by one. */
@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {
	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
	private void nyx$off(ParticleOptions options, double x, double y, double z, double dx, double dy, double dz, CallbackInfoReturnable<Particle> cir) {
		if (Modules.PARTICLES.enabled() && Modules.PARTICLES_OFF.has(options.getType())) cir.setReturnValue(null);
	}

	/** Breaking a block adds its crumbs straight away, without asking for a type. */
	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void nyx$crumbs(Particle particle, CallbackInfo ci) {
		if (particle instanceof TerrainParticle && Modules.PARTICLES.enabled() && Modules.PARTICLES_OFF.has(ParticleTypes.BLOCK)) ci.cancel();
	}
}
