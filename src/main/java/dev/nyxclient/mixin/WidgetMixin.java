package dev.nyxclient.mixin;

import dev.nyxclient.ui.SmoothScroll;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractWidget.class)
abstract class WidgetMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void nyx$glide(GuiGraphicsExtractor g, int mx, int my, float a, CallbackInfo ci) {
		if (this instanceof SmoothScroll s) s.nyx$step();
	}
}
