package dev.nyxclient.ui;

import dev.nyxclient.mixin.InputTimeAccess;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

/** A quiet clock over the game after a while without any input. */
final class Afk {
	private static final Anim SHOWN = new Anim(4f, 0f, Anim.Kind.OPEN);
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

	private Afk() {
	}

	static void draw(GuiGraphicsExtractor g) {
		long idle = Util.getMillis() - ((InputTimeAccess) Minecraft.getInstance().getFramerateLimitTracker()).nyx$lastInput();
		boolean away = Modules.AFK.enabled() && idle > Modules.AFK_AFTER.get() * 60_000;
		float t = SHOWN.to(away ? 1f : 0f).get();
		if (t <= 0.005f) return;
		float w = Ui.width(), h = Ui.height();
		Glass.fill(g, 0, 0, w, h, 0, Anim.alpha(t * 0.7f) << 24 | 0x050507);
		line(g, Face.DISPLAY_SEMIBOLD, 56, LocalTime.now().format(TIME), w, h / 2f - 50 + (1 - t) * 10, t);
		long min = idle / 60_000;
		line(g, Face.MEDIUM, 10, Lang.tr("Away for %s", Lang.tr(min < 60 ? min + " min" : min / 60 + " h " + min % 60 + " min")), w, h / 2f + 18, t * 0.55f);
	}

	private static void line(GuiGraphicsExtractor g, Face f, float size, String s, float w, float y, float a) {
		Text.draw(g, f, size, s, w / 2f - Text.width(f, size, s, 0) / 2f, y, Anim.white(a), 0);
	}
}
