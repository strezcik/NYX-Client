package dev.nyxclient.screen.menu;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Sky;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The first thing Nyx shows: a quiet clock over the night sky. Click, press a key, scroll or
 * drag up to unlock; a short drag springs back.
 */
public final class NyxLockScreen extends NyxMenu {
	/** Once unlocked, the lock screen stays away until the game restarts. */
	public static boolean unlocked;

	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
	private static final float UNLOCK_DRAG = 70;

	private final Anim unlock = new Anim(6.5f, 0f, Anim.Kind.OPEN);
	private final Anim drag = new Anim(18f, 0f, Anim.Kind.HOVER);
	private boolean pressed;
	private float pressY, pullY;

	public NyxLockScreen() {
		super(Component.translatable("narrator.screen.title"));
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	private void unlock() {
		if (unlock.target() > 0) return;
		unlocked = true;
		unlock.to(1f);
	}

	@Override
	protected void content(GuiGraphicsExtractor g, float t) {
		float u = unlock.get();
		if (u > 0.985f) {
			minecraft.gui.setScreen(NyxGuideScreen.due() ? new NyxGuideScreen() : new NyxTitleScreen());
			return;
		}
		float w = Ui.width(), h = Ui.height();
		float d = drag.to(pressed ? pullY : 0f).get();
		// Unlocking carries everything up and away; dragging previews it.
		float rise = d - u * h * 0.28f;
		float a = t * (1f - u) * (1f - Anim.clamp01(-d / (UNLOCK_DRAG * 3f)));
		float time = Sky.seconds();
		LocalDateTime now = LocalDateTime.now();

		// Each group moves through the pose, so text and shapes in it travel together.
		g.pose().pushMatrix();
		g.pose().translate(0, rise * 0.4f);
		g.pose().pushMatrix();
		g.pose().translate(0, (float) Math.sin(time * 1.2f) * 1.2f);
		Text.icon(g, '\ue10b', 15, w / 2f, 40, Anim.white(a * 0.7f));
		g.pose().popMatrix();
		float wm = Text.width(Face.DISPLAY_BOLD, 11, "NYX", 0.42f);
		Text.draw(g, Face.DISPLAY_BOLD, 11, "NYX", w / 2f - wm / 2f, 56, Anim.white(a * 0.85f), 0.42f);
		g.pose().popMatrix();

		g.pose().pushMatrix();
		g.pose().translate(0, rise);
		String date = now.format(DateTimeFormatter.ofPattern(Lang.tr("EEEE, d MMMM"), Lang.locale()));
		float dw = Text.width(Face.DISPLAY_MEDIUM, 15, date, 0);
		float cy = h * 0.5f - 92;
		Text.draw(g, Face.DISPLAY_MEDIUM, 15, date, w / 2f - dw / 2f, cy, Anim.white(a * 0.75f), 0);
		String clock = now.format(CLOCK);
		float size = 150;
		float cw = Text.width(Face.DISPLAY_LIGHT, size, clock, -0.02f);
		Text.draw(g, Face.DISPLAY_LIGHT, size, clock, w / 2f - cw / 2f, cy + 10, Anim.white(a), -0.02f);
		// A hairline that fills over each minute: the screen never looks frozen.
		float lw = 120, ly = cy + 10 + size * 1.12f;
		float sec = (now.getSecond() + now.getNano() / 1e9f) / 60f;
		Glass.fill(g, w / 2f - lw / 2f, ly, lw, 1.5f, 0.75f, Anim.white(a * 0.12f));
		Glass.fill(g, w / 2f - lw / 2f, ly, lw * sec, 1.5f, 0.75f, Anim.white(a * 0.6f));
		g.pose().popMatrix();

		// Hint at the bottom, nudging upwards.
		g.pose().pushMatrix();
		g.pose().translate(0, rise * 0.6f);
		float hy = h - 64;
		g.pose().pushMatrix();
		g.pose().translate(0, (float) Math.abs(Math.sin(time * 1.6f)) * -4f);
		Text.icon(g, ICON_CHEVRON_UP, 16, w / 2f, hy + 6, Anim.white(a * 0.8f));
		g.pose().popMatrix();
		Component hint = Type.small("Click or swipe up to unlock");
		float pulse = 0.55f + 0.2f * (float) Math.sin(time * 1.6f);
		Ui.text(g, hint, w / 2f - Ui.textWidth(hint) / 2f, hy + 20, Anim.white(a * pulse));
		g.pose().popMatrix();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		pressed = true;
		pressY = (float) event.y() / Ui.k();
		pullY = 0;
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!pressed) return false;
		float raw = (float) event.y() / Ui.k() - pressY;
		// Free upwards, stiff downwards.
		pullY = raw < 0 ? raw : (float) Math.sqrt(raw) * 2f;
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (!pressed) return false;
		pressed = false;
		// A click (barely moved) or a long enough swipe unlocks; anything between springs back.
		if (Math.abs(pullY) < 4 || -pullY > UNLOCK_DRAG) unlock();
		pullY = 0;
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (scrollY > 0) unlock();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		unlock();
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		return true;
	}
}
