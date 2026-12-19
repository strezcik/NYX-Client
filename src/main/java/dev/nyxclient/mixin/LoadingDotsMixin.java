package dev.nyxclient.mixin;

import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.LoadingDotsWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LoadingDotsWidget.class)
abstract class LoadingDotsMixin {
	@Shadow
	@Final
	private Font font;

	/** "Connecting..." keeps its words; the ASCII dots under it become animated ones. */
	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
	private void nyx$dots(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (!VanillaStyle.active) return;
		AbstractWidget self = (AbstractWidget) (Object) this;
		int cx = self.getX() + self.getWidth() / 2;
		Component message = self.getMessage();
		g.text(font, message, cx - font.width(message) / 2, self.getY() + 2, -1);
		VanillaStyle.dots(g, cx, self.getBottom() - 8, 3, 1f);
		ci.cancel();
	}
}
