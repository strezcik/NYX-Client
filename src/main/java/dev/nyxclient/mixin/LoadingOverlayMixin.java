package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.VanillaStyle;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The resource loading screen: Nyx black with the wordmark and a slim bar, instead of the red Mojang one. */
@Mixin(LoadingOverlay.class)
abstract class LoadingOverlayMixin {
	/** Nyx's shaders load with the first resource reload, so that one still uses plain shapes. */
	@Unique
	private static boolean nyx$shadersReady;

	@Shadow
	private float currentProgress;
	@Shadow
	private long fadeOutStart;

	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"))
	private int nyx$background(IntSupplier brand) {
		return VanillaStyle.menu(Modules.MENU_LOADING) ? 0xFF070709 : brand.getAsInt();
	}

	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V"))
	private void nyx$logo(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier id, int x, int y, float u, float v, int w, int h, int srcW, int srcH, int texW, int texH, int color) {
		if (!VanillaStyle.menu(Modules.MENU_LOADING)) {
			g.blit(pipeline, id, x, y, u, v, w, h, srcW, srcH, texW, texH, color);
			return;
		}
		// Vanilla draws the logo in two halves; the wordmark goes in place of the first.
		if (u >= 0 || !nyx$shadersReady) return;
		float alpha = (color >>> 24) / 255f;
		float size = h * 0.55f, tracking = 0.12f;
		float cx = g.guiWidth() / 2f, cy = y + h / 2f;
		float tw = Text.width(Face.DISPLAY_BOLD, size, "NYX", tracking);
		Text.draw(g, Face.DISPLAY_BOLD, size, "NYX", cx - tw / 2f, cy - size * 0.62f, Anim.white(alpha), tracking);
	}

	@Inject(method = "extractProgressBar", at = @At("HEAD"), cancellable = true)
	private void nyx$bar(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float fade, CallbackInfo ci) {
		if (!VanillaStyle.menu(Modules.MENU_LOADING) || !nyx$shadersReady) return;
		float w = Math.min(160, x1 - x0);
		VanillaStyle.bar(g, g.guiWidth() / 2f - w / 2f, (y0 + y1) / 2f - 1, w, 2, currentProgress, fade);
		ci.cancel();
	}

	/** Vanilla takes two seconds to fade to the menu after everything is loaded. */
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "CONSTANT", args = "floatValue=1000.0"))
	private float nyx$quick(float millis) {
		return Modules.QUICK.enabled() && Modules.QUICK_START.get() ? 160 : millis;
	}

	@Inject(method = "tick", at = @At("RETURN"))
	private void nyx$ready(CallbackInfo ci) {
		if (fadeOutStart != -1L) nyx$shadersReady = true;
	}
}
