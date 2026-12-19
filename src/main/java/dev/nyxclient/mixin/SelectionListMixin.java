package dev.nyxclient.mixin;

import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.layouts.LayoutElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSelectionList.class)
abstract class SelectionListMixin {
	/** The selected row: a soft glass highlight instead of a hard outlined box. */
	@Inject(method = "extractSelection", at = @At("HEAD"), cancellable = true)
	private void nyx$selection(GuiGraphicsExtractor g, @Coerce LayoutElement entry, int outlineColor, CallbackInfo ci) {
		if (!VanillaStyle.active) return;
		boolean focused = (outlineColor & 0xFFFFFF) == 0xFFFFFF;
		float x = entry.getX(), y = entry.getY(), w = entry.getWidth(), h = entry.getHeight();
		Glass.fill(g, x, y, w, h, 5, Anim.white(focused ? 0.09f : 0.06f));
		Glass.stroke(g, x, y, w, h, 5, Anim.white(focused ? 0.4f : 0.2f));
		ci.cancel();
	}
}
