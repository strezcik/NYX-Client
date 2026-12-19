package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ParticleMixin {
	@Inject(method = "doAddParticle", at = @At("HEAD"), cancellable = true)
	private void nyx$amount(ParticleOptions particle, boolean override, boolean always, double x, double y, double z, double dx, double dy, double dz, CallbackInfo ci) {
		if (!Modules.PARTICLES.enabled()) return;
		float left = Modules.PARTICLE_AMOUNT.get() - (float) Math.random();
		if (left <= 0) {
			ci.cancel();
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (left > 1 && mc.gameRenderer.mainCamera().position().distanceToSqr(x, y, z) > 1024) return;
		// Vanilla adds one; the rest spread out a little so they don't cover each other.
		for (left -= 1; left > 0; left -= 1) {
			mc.particleEngine.createParticle(particle, x, y, z, dx + (Math.random() - 0.5) * 0.15, dy + (Math.random() - 0.5) * 0.15, dz + (Math.random() - 0.5) * 0.15);
		}
	}
}
