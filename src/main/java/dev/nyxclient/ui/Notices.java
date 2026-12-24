package dev.nyxclient.ui;

import net.minecraft.client.Minecraft;
import dev.nyxclient.ui.text.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Small cards that slide in at the top: someone wants to join, a friend asks. Viewers of a guarded stream don't get them. */
public final class Notices {
	public static final char WORLD = '\ue0e8', FRIEND = '\ue1a4';
	private static final int MOST = 3;

	private record Notice(char icon, String title, String body, long until, BooleanSupplier done, Anim shown) {
	}

	private static final List<Notice> ALL = new ArrayList<>();

	private Notices() {
	}

	public static void show(char icon, String title, String body) {
		show(icon, title, body, 6000, () -> false);
	}

	/** Stays for so long, or until it is done with. */
	public static void show(char icon, String title, String body, long millis, BooleanSupplier done) {
		ALL.removeIf(n -> n.title.equals(title));
		ALL.add(new Notice(icon, title, body, System.currentTimeMillis() + millis, done, new Anim(11f, 0f, Anim.Kind.OPEN)));
	}

	public static void draw(GuiGraphicsExtractor g) {
		if (ALL.isEmpty() || StreamGuard.clean()) return;
		// That screen shows it all already.
		boolean told = Minecraft.getInstance().gui.screen() instanceof dev.nyxclient.screen.menu.NyxHostScreen;
		Ui.push(g);
		float y = 14;
		for (int i = 0, n = 0; i < ALL.size(); i++) {
			Notice c = ALL.get(i);
			boolean over = System.currentTimeMillis() > c.until || c.done.getAsBoolean() || told && c.icon == WORLD;
			float a = c.shown.to(over ? 0 : n < MOST ? 1 : c.shown.get()).get();
			if (over && a < 0.02f) {
				ALL.remove(i--);
				continue;
			}
			if (n++ >= MOST) break;
			Component title = Type.BODY.raw(c.title), body = Type.SMALL.raw(c.body);
			float w = Math.max(Ui.textWidth(title), Ui.textWidth(body)) + 58, h = 40, x = Ui.width() / 2f - w / 2f, top = y - (1 - a) * 24;
			Glass.glow(g, x, top + 5, w, h, 14, 24, Anim.alpha(a * 0.55f) << 24);
			Glass.fill(g, x, top, w, h, 14, Anim.alpha(a * 0.94f) << 24 | 0x0D0D10);
			Glass.stroke(g, x, top, w, h, 14, Anim.white(a * 0.2f));
			Text.icon(g, c.icon, 15, x + 22, top + h / 2f, Anim.white(a * 0.9f));
			Ui.text(g, title, x + 40, top + 9, Anim.white(a));
			Ui.text(g, body, x + 40, top + 22, Anim.white(a * 0.55f));
			y += (h + 6) * a;
		}
		g.pose().popMatrix();
	}

	/** For the tests. */
	public static List<String> titles() {
		return ALL.stream().map(Notice::title).toList();
	}
}
