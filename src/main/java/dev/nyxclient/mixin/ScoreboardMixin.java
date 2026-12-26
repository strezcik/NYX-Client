package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The sidebar scoreboard as one glass panel in Inter. */
@Mixin(Hud.class)
abstract class ScoreboardMixin {
	@Unique
	private boolean nyx$textWas;
	@Unique
	private int nyx$top;
	@Unique
	private boolean nyx$placed;

	@Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void nyx$begin(GuiGraphicsExtractor g, Objective objective, CallbackInfo ci) {
		if (Modules.SCOREBOARD.gone()) {
			ci.cancel();
			return;
		}
		nyx$textWas = VanillaStyle.active;
		VanillaStyle.active = Modules.SCOREBOARD.enabled();
	}

	@Inject(method = "displayScoreboardSidebar", at = @At("RETURN"))
	private void nyx$end(GuiGraphicsExtractor g, Objective objective, CallbackInfo ci) {
		VanillaStyle.active = nyx$textWas;
		if (nyx$placed) g.pose().popMatrix();
		nyx$placed = false;
	}

	/** Vanilla fills the title strip, then the rows: the first call only remembers the top, the second draws the whole panel. */
	@Redirect(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private void nyx$panel(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
		if (!Modules.SCOREBOARD.enabled()) {
			g.fill(x0, y0, x1, y1, color);
			return;
		}
		boolean title = y1 - y0 == 9;
		if (title && nyx$top == 0) {
			nyx$top = y0;
			// Its height is only known with the rows; the one from the frame before will do.
			if (!nyx$placed) Modules.SCOREBOARD.begin(g, x0 - 3, y0 - 3, x1 - x0 + 4, Modules.SCOREBOARD.high());
			nyx$placed = true;
			return;
		}
		float x = x0 - 3, y = nyx$top - 3, w = x1 - x0 + 4, h = y1 - nyx$top + 6;
		Modules.SCOREBOARD.high(h);
		if (Modules.SCOREBOARD.background.get()) {
			Glass.fill(g, x, y, w, h, 6, Anim.alpha(0.62f) << 24 | 0x0B0B0E);
			Glass.stroke(g, x, y, w, h, 6, Anim.white(0.1f));
		}
		Glass.fill(g, x + 6, y0 + 0.5f, w - 12, 0.5f, 0, Anim.white(0.14f));
		nyx$top = 0;
	}

	/** Score numbers off: an empty text takes no space. */
	@Redirect(method = "lambda$displayScoreboardSidebar$1", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/PlayerScoreEntry;formatValue(Lnet/minecraft/network/chat/numbers/NumberFormat;)Lnet/minecraft/network/chat/MutableComponent;"))
	private MutableComponent nyx$score(PlayerScoreEntry score, NumberFormat format) {
		return Modules.SCOREBOARD.enabled() && !Modules.SCOREBOARD_NUMBERS.get() ? Component.empty() : score.formatValue(format);
	}
}
