package dev.nyxclient.mixin;

import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import dev.nyxclient.ui.text.Letter;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import dev.nyxclient.ui.CoordSpoof;
import dev.nyxclient.ui.NameHide;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Font.class)
abstract class FontMixin {
	/** Every letter the game draws is looked up here: menus, holograms, signs, item counts. */
	@Inject(method = "getGlyph", at = @At("RETURN"), cancellable = true)
	private void nyx$letter(int codepoint, Style style, CallbackInfoReturnable<BakedGlyph> cir) {
		cir.setReturnValue(Letter.swap(codepoint, style, cir.getReturnValue()));
	}

	@Inject(method = {"prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;",
		"prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;", "prepare8xTextOutline"}, at = @At("RETURN"))
	private void nyx$arrange(CallbackInfoReturnable<Font.PreparedText> cir) {
		Letter.arrange(((PreparedTextAccess) cir.getReturnValue()).nyx$glyphs());
	}

	/** Text in the world: holograms and signs. */
	@ModifyVariable(method = {"prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;", "prepare8xTextOutline"}, at = @At("HEAD"), argsOnly = true)
	private FormattedCharSequence nyx$spoof(FormattedCharSequence text) {
		return NameHide.text(CoordSpoof.text(text));
	}

	@ModifyVariable(method = "prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;", at = @At("HEAD"), argsOnly = true)
	private String nyx$name(String text) {
		return NameHide.text(text);
	}

	/** Measured as it is drawn, so centered names stay centered. */
	@ModifyVariable(method = "width(Ljava/lang/String;)I", at = @At("HEAD"), argsOnly = true)
	private String nyx$nameWidth(String text) {
		return NameHide.text(text);
	}

	@ModifyVariable(method = "width(Lnet/minecraft/util/FormattedCharSequence;)I", at = @At("HEAD"), argsOnly = true)
	private FormattedCharSequence nyx$nameWidth(FormattedCharSequence text) {
		return NameHide.text(text);
	}

	@Inject(method = "width(Lnet/minecraft/network/chat/FormattedText;)I", at = @At("HEAD"), cancellable = true)
	private void nyx$nameWidth(FormattedText text, CallbackInfoReturnable<Integer> cir) {
		if (NameHide.on()) cir.setReturnValue(((Font) (Object) this).width(Language.getInstance().getVisualOrder(text)));
	}

	/** Lets text boxes measure in Inter (see VanillaStyle.interWidths); everything else measures as before. */
	@ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/StringSplitter;<init>(Lnet/minecraft/client/StringSplitter$WidthProvider;)V"))
	private StringSplitter.WidthProvider nyx$widths(StringSplitter.WidthProvider vanilla) {
		return (cp, style) -> VanillaStyle.advance(cp, style, vanilla.getWidth(cp, style));
	}
}
