package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Palette;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.TotemParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TotemParticle.class)
abstract class TotemParticleMixin {
	@Inject(method = "<init>", at = @At("RETURN"))
	private void nyx$look(CallbackInfo ci) {
		if (!Modules.TOTEM_POP.enabled()) return;
		SingleQuadParticle self = (SingleQuadParticle) (Object) this;
		self.scale(Modules.POP_PARTICLE_SIZE.get());
		if (Modules.POP_COLOR.index() == 0) return;
		int c = Palette.argb(Modules.POP_COLOR, 1);
		float shade = 0.7f + 0.3f * (float) Math.random();
		self.setColor((c >> 16 & 255) / 255f * shade, (c >> 8 & 255) / 255f * shade, (c & 255) / 255f * shade);
	}
}
