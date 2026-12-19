package dev.nyxclient.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
abstract class GuiGraphicsMixin {
	/** Widget sprites (buttons, fields, sliders, checkboxes, tabs, scrollbars, tooltips). */
	@Inject(method = "blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
	private void nyx$sprite(RenderPipeline pipeline, Identifier id, int x, int y, int w, int h, int color, CallbackInfo ci) {
		if (VanillaStyle.sprite((GuiGraphicsExtractor) (Object) this, id, x, y, w, h, color)) ci.cancel();
	}

	/** Partly drawn sprites: progress arrows, flames, gauges, xp bars. */
	@Inject(method = "blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIIIIII)V", at = @At("HEAD"), cancellable = true)
	private void nyx$partial(RenderPipeline pipeline, Identifier id, int sw, int sh, int u, int v, int x, int y, int w, int h, int color, CallbackInfo ci) {
		if (VanillaStyle.partial((GuiGraphicsExtractor) (Object) this, id, sw, sh, u, v, x, y, w, h)) ci.cancel();
	}

	/** Selected text in fields: a soft white wash instead of vanilla's blue inversion. */
	@Inject(method = "textHighlight", at = @At("HEAD"), cancellable = true)
	private void nyx$highlight(int x0, int y0, int x1, int y1, boolean invert, CallbackInfo ci) {
		if (!VanillaStyle.active) return;
		float l = Math.min(x0, x1), r = Math.max(x0, x1);
		dev.nyxclient.ui.Glass.fill((GuiGraphicsExtractor) (Object) this, l, y0 + 1, r - l, y1 - y0 - 2, 2, dev.nyxclient.ui.Anim.white(0.24f));
		ci.cancel();
	}

	/** Menu backgrounds, list panels and header/footer separators. */
	@Inject(method = "blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V", at = @At("HEAD"), cancellable = true)
	private void nyx$texture(RenderPipeline pipeline, Identifier id, int x, int y, float u, float v, int w, int h, int srcW, int srcH, int texW, int texH, int color, CallbackInfo ci) {
		if (VanillaStyle.texture((GuiGraphicsExtractor) (Object) this, id, x, y, w, h)) ci.cancel();
	}
}
