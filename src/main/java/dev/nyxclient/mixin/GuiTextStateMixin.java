package dev.nyxclient.mixin;

import dev.nyxclient.ui.CoordSpoof;
import dev.nyxclient.ui.NameHide;
import dev.nyxclient.ui.VanillaStyle;
import dev.nyxclient.ui.text.Letter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GuiTextRenderState.class)
abstract class GuiTextStateMixin {
	@Shadow
	@Final
	@Mutable
	private FormattedCharSequence text;

	@Unique
	private final boolean nyx$plain = VanillaStyle.plain();
	@Shadow
	@Final
	@Mutable
	private int color;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void nyx$spoof(CallbackInfo ci) {
		text = NameHide.text(CoordSpoof.text(text));
		// Pixel letters on Nyx's dark panels: dark ones would vanish.
		if (nyx$plain && VanillaStyle.active) color = VanillaStyle.readable(color);
	}

	/** Letters are picked later than the line is made, so the line remembers whose it wants. */
	@Inject(method = "ensurePrepared", at = @At("HEAD"))
	private void nyx$letters(CallbackInfoReturnable<Font.PreparedText> cir) {
		Letter.plain = nyx$plain;
	}

	@Inject(method = "ensurePrepared", at = @At("RETURN"))
	private void nyx$lettersDone(CallbackInfoReturnable<Font.PreparedText> cir) {
		Letter.plain = null;
	}
}
