package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ToastManager.class)
abstract class ToastManagerMixin {
	@Unique
	private boolean nyx$was;

	/** Toasts (tutorials, advancements, system messages) get the Nyx look too. */
	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void nyx$begin(GuiGraphicsExtractor g, CallbackInfo ci) {
		dev.nyxclient.ui.Notices.draw(g);
		nyx$was = VanillaStyle.active;
		VanillaStyle.active = VanillaStyle.menu(Modules.MENU_TOASTS);
		float s = VanillaStyle.active ? Modules.INTERFACE.toasts.get() / 100f : 1f;
		g.pose().pushMatrix();
		g.pose().translate(g.guiWidth() - 3 * s, 3 * s).scale(s, s).translate(-g.guiWidth(), 0);
	}

	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void nyx$end(GuiGraphicsExtractor g, CallbackInfo ci) {
		VanillaStyle.active = nyx$was;
		g.pose().popMatrix();
	}
}
