package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.VanillaStyle;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The player list in glass, with ping as a number or white bars. */
@Mixin(PlayerTabOverlay.class)
abstract class TabListMixin {
	@Unique
	private boolean nyx$textWas;

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void nyx$begin(GuiGraphicsExtractor g, int screenWidth, Scoreboard scoreboard, @Nullable Objective objective, CallbackInfo ci) {
		nyx$textWas = VanillaStyle.active;
		VanillaStyle.active = Modules.TAB_LIST.enabled();
	}

	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void nyx$end(GuiGraphicsExtractor g, int screenWidth, Scoreboard scoreboard, @Nullable Objective objective, CallbackInfo ci) {
		VanillaStyle.active = nyx$textWas;
	}

	/** Header, list and footer boxes are vanilla's half-black; everything else is a player's row. */
	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private void nyx$box(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
		if (!Modules.TAB_LIST.enabled()) g.fill(x0, y0, x1, y1, color);
		else if (color == Integer.MIN_VALUE) Glass.fill(g, x0 - 4, y0, x1 - x0 + 8, y1 - y0 + 0.5f, 3, Anim.alpha(0.72f) << 24 | 0x0B0B0E);
		else Glass.fill(g, x0, y0, x1 - x0, y1 - y0, 2, Anim.white(0.06f));
	}

	@Inject(method = "extractPingIcon", at = @At("HEAD"), cancellable = true)
	private void nyx$ping(GuiGraphicsExtractor g, int slotWidth, int x, int y, PlayerInfo info, CallbackInfo ci) {
		if (!Modules.TAB_LIST.enabled()) return;
		ci.cancel();
		int ms = info.getLatency();
		float right = x + slotWidth - 2;
		if (Modules.TAB_PING.get()) {
			// The slot leaves 13 units: a number shrinks to fit instead of running into the name.
			String t = ms < 0 ? "?" : ms > 999 ? "999" : String.valueOf(ms);
			Text.draw(g, Face.MEDIUM, 5.2f, t, right - Text.width(Face.MEDIUM, 5.2f, t, 0), y + 1.2f, Anim.white(0.65f), 0);
			return;
		}
		int bars = ms < 0 ? 0 : ms < 150 ? 4 : ms < 300 ? 3 : ms < 600 ? 2 : 1;
		for (int i = 0; i < 4; i++) {
			float h = 1.5f + i * 1.5f;
			Glass.fill(g, right - 8 + i * 2, y + 7 - h, 1.2f, h, 0, Anim.white(i < bars ? 0.9f : 0.2f));
		}
	}
}
