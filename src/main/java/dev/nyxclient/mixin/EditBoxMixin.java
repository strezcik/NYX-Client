package dev.nyxclient.mixin;

import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A text box draws its text in pieces around the caret, placed by measured widths. Measured in
 * the pixel font, the Inter pieces drifted apart; measured in Inter, they meet at the caret.
 */
@Mixin(EditBox.class)
abstract class EditBoxMixin {
	@Unique
	private static boolean nyx$on() {
		return VanillaStyle.styles(Minecraft.getInstance().gui.screen());
	}

	@Unique
	private static void nyx$start() {
		if (nyx$on()) VanillaStyle.interWidths++;
	}

	@Unique
	private static void nyx$stop() {
		if (VanillaStyle.interWidths > 0) VanillaStyle.interWidths--;
	}

	@Inject(method = {"extractWidgetRenderState", "updateTextPosition", "scrollTo"}, at = @At("HEAD"))
	private void nyx$begin(CallbackInfo ci) {
		nyx$start();
	}

	@Inject(method = {"extractWidgetRenderState", "updateTextPosition", "scrollTo"}, at = @At("RETURN"))
	private void nyx$end(CallbackInfo ci) {
		nyx$stop();
	}

	@Inject(method = {"findClickedPositionInText", "getScreenX"}, at = @At("HEAD"))
	private void nyx$beginI(CallbackInfoReturnable<Integer> cir) {
		nyx$start();
	}

	@Inject(method = {"findClickedPositionInText", "getScreenX"}, at = @At("RETURN"))
	private void nyx$endI(CallbackInfoReturnable<Integer> cir) {
		nyx$stop();
	}
}
