package dev.nyxclient.mixin;

import dev.nyxclient.ui.Sky;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class ScreenMixin {
	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"))
	private void nyx$begin(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		VanillaStyle.begin((Screen) (Object) this);
		VanillaStyle.settle(g, (Screen) (Object) this);
	}

	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("RETURN"))
	private void nyx$end(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		VanillaStyle.settled(g);
		VanillaStyle.end();
	}

	/** The block panorama behind out-of-game menus becomes Nyx's night sky. */
	@Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
	private void nyx$sky(GuiGraphicsExtractor g, float a, CallbackInfo ci) {
		if (!VanillaStyle.active) return;
		// The background stays still while the screen over it settles.
		g.pose().pushMatrix();
		g.pose().identity();
		Sky.background(g);
		g.pose().popMatrix();
		ci.cancel();
	}
}
