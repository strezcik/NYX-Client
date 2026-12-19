package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.StreamGuard;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapMixin {
	@Unique
	private final Anim nyx$bright = new Anim(5f, 0f);
	@Shadow
	private boolean needsUpdate;

	/** The light map is normally rebuilt once a tick; keep it going while Fullbright fades. */
	@Inject(method = "extract", at = @At("HEAD"))
	private void nyx$keep(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
		if (Math.abs(nyx$bright.get() - nyx$bright.target()) > 0.01f || StreamGuard.on()) needsUpdate = true;
	}

	@Inject(method = "extract", at = @At("RETURN"))
	private void nyx$fullbright(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
		if (StreamGuard.clean()) return;
		float f = nyx$bright.to(Modules.FULLBRIGHT.enabled() ? Modules.FULLBRIGHT_LEVEL.get() / 100f : 0f).get();
		if (f > 0.001f) state.nightVisionEffectIntensity = Math.max(state.nightVisionEffectIntensity, f);
	}
}
