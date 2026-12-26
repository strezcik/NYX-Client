package dev.nyxclient.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.nyxclient.ui.WorldSky;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
abstract class SkyMixin {
	/** The disc is always drawn first, so Nyx's sky takes its place and the rest is left out. */
	@Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
	private void nyx$sky(int color, CallbackInfo ci) {
		nyx$draw(ci);
	}

	@Inject(method = "renderEndSky", at = @At("HEAD"), cancellable = true)
	private void nyx$end(CallbackInfo ci) {
		nyx$draw(ci);
	}

	@Unique
	private void nyx$draw(CallbackInfo ci) {
		if (!WorldSky.active()) return;
		ci.cancel();
		RenderTarget renderTarget = Minecraft.getInstance().getMainRenderTarget();
		WorldSky.draw(() -> RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Nyx sky",
			renderTarget.getColorTextureView(), OptionalInt.empty(), renderTarget.getDepthTextureView(), OptionalDouble.empty()));
	}

	@Inject(method = {"renderSunriseAndSunset", "renderSunMoonAndStars", "renderDarkDisc", "renderEndFlash"}, at = @At("HEAD"), cancellable = true)
	private void nyx$rest(CallbackInfo ci) {
		if (WorldSky.active()) ci.cancel();
	}
}
