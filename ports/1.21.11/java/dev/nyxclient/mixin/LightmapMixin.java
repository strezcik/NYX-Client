package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.StreamGuard;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightTexture.class)
abstract class LightmapMixin {
	@Unique
	private final Anim nyx$bright = new Anim(5f, 0f);
	@Shadow
	private boolean updateLightTexture;

	/** The light map is normally rebuilt once a tick; keep it going while Fullbright fades. */
	@Inject(method = "updateLightTexture", at = @At("HEAD"))
	private void nyx$keep(CallbackInfo ci) {
		if (Math.abs(nyx$bright.get() - nyx$bright.target()) > 0.01f || StreamGuard.on()) updateLightTexture = true;
	}

	/** The fourth number is how strong night vision is. */
	@ModifyArg(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 3))
	private float nyx$fullbright(float night) {
		if (StreamGuard.clean()) return night;
		return Math.max(night, nyx$bright.to(Modules.FULLBRIGHT.enabled() ? Modules.FULLBRIGHT_LEVEL.get() / 100f : 0f).get());
	}
}
