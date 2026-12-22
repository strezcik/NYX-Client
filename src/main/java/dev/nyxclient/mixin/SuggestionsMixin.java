package dev.nyxclient.mixin;

import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.NyxChat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.mojang.brigadier.suggestion.Suggestion;
import java.util.List;
import net.minecraft.client.renderer.Rect2i;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The command autocomplete list: one glass panel and a highlight that glides. */
@Mixin(targets = "net.minecraft.client.gui.components.CommandSuggestions$SuggestionsList")
abstract class SuggestionsMixin {
	@Shadow
	@Final
	private Rect2i rect;
	@Shadow
	@Final
	private List<Suggestion> suggestionList;
	@Shadow
	private int offset;
	@Shadow
	private int current;
	@Unique
	private final Anim nyx$row = new Anim(24f, -1f, Anim.Kind.HOVER);
	@Unique
	private final Anim nyx$scroll = new Anim(18f, 0f, Anim.Kind.SCROLL);

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void nyx$panel(GuiGraphicsExtractor g, int mx, int my, CallbackInfo ci) {
		if (!NyxChat.look(Minecraft.getInstance().gui.screen())) return;
		float x = rect.getX() - 4, y = rect.getY() - 2, w = rect.getWidth() + 10, h = rect.getHeight() + 4;
		Glass.glow(g, x, y + 2, w, h, 6, 12, Anim.alpha(0.4f) << 24);
		Glass.fill(g, x, y, w, h, 6, Anim.alpha(0.92f) << 24 | 0x0D0D10);
		Glass.stroke(g, x, y, w, h, 6, Anim.white(0.18f));
		float target = rect.getY() + (current - offset) * 12;
		if (nyx$row.target() < 0) nyx$row.snap(target);
		float ry = nyx$row.to(target).get();
		if (ry >= y && ry + 12 <= y + h) Glass.fill(g, x + 2, ry, w - 4, 12, 4, Anim.white(0.12f));
		int shown = rect.getHeight() / 12;
		if (suggestionList.size() > shown) {
			float bar = Math.max(8, (h - 8) * shown / suggestionList.size());
			float at = nyx$scroll.to((float) offset / (suggestionList.size() - shown)).get();
			Glass.fill(g, x + w - 3.5f, y + 4 + (h - 8 - bar) * at, 1.5f, bar, 0.75f, Anim.white(0.45f));
		}
	}

	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private void nyx$noFill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
		if (!NyxChat.look(Minecraft.getInstance().gui.screen())) g.fill(x0, y0, x1, y1, color);
	}

	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"), index = 4)
	private int nyx$color(int color) {
		return !NyxChat.look(Minecraft.getInstance().gui.screen()) ? color : color == -256 ? -1 : 0xFF9A9AA2;
	}
}
