package dev.nyxclient.screen.menu;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Sky;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Text;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Base for Nyx's full-screen menus. They share the sky, so changing menus only moves the
 * content: the old one fades and lifts away, the new one settles in.
 */
public abstract class NyxMenu extends Screen {
	private final Anim enter = new Anim(9f, 0f, Anim.Kind.OPEN);
	private final Anim leave = new Anim(16f, 0f, Anim.Kind.OPEN);
	private @Nullable Runnable next;
	private final Map<Object, Anim> anims = new HashMap<>();
	protected final List<Hit> hits = new ArrayList<>();
	protected float mx, my;
	private float barX, barW;

	protected record Hit(float x, float y, float w, float h, Runnable click, boolean rightToo) {
	}

	protected NyxMenu(Component title) {
		super(title);
	}

	@Override
	protected void init() {
		// Plays the entrance on first open and after leaving for another menu. Coming back from an
		// overlay (Nyx settings) or a window resize keeps the menu as it was.
		boolean left = leave.get() > 0.01f || next != null;
		next = null;
		if (left || enter.get() == 0f) {
			leave.snap(0f);
			enter.snap(0f).to(1f);
		}
		minecraft.textInputManager().startTextInput(this);
	}

	@Override
	public void removed() {
		minecraft.textInputManager().stopTextInput(this);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Leaves this menu with the exit animation, then opens what the supplier gives (null = no screen). */
	protected void go(Supplier<@Nullable Screen> screen) {
		goThen(() -> minecraft.gui.setScreen(screen.get()));
	}

	/** Leaves with the exit animation, then runs the action (for flows that open their own screens). */
	protected void goThen(Runnable action) {
		if (next != null) return;
		next = action;
		leave.to(1f);
	}

	protected boolean leaving() {
		return next != null;
	}

	/** Eased 0..1 visibility of the content: rises in on enter, fades out on leave. */
	protected float shown() {
		return enter.get() * (1f - leave.get());
	}

	/** A hover/press animation keyed by anything stable (an entry, a string). */
	protected float anim(Object key, boolean on) {
		return anim(key, on, 15f);
	}

	protected float anim(Object key, boolean on, float speed) {
		return anims.computeIfAbsent(key, k -> new Anim(speed, on ? 1f : 0f, Anim.Kind.HOVER)).to(on ? 1f : 0f).get();
	}

	protected float animTo(Object key, float target, float speed) {
		return anims.computeIfAbsent(key, k -> new Anim(speed, target, Anim.Kind.HOVER)).to(target).get();
	}

	protected void hit(float x, float y, float w, float h, Runnable click) {
		hits.add(new Hit(x, y, w, h, click, false));
	}

	protected boolean hover(float x, float y, float w, float h) {
		return !leaving() && Ui.inside(mx, my, x, y, w, h);
	}

	/** Staggered entrance for item i: 0 until its turn, then eases to 1. */
	protected float stagger(int i) {
		return Anim.clamp01(enter.get() * 1.7f - i * 0.07f) * (1f - leave.get());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		if (Sky.background(g) && minecraft.options.getMenuBackgroundBlurriness() >= 1f) {
			g.nextStratum();
			g.blurBeforeThisStratum();
			g.fill(0, 0, width, height, 0x80000000);
		}
	}

	@Override
	public final void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		if (next != null && leave.get() >= 0.98f) {
			Runnable action = next;
			next = null;
			action.run();
			// The action stayed here (e.g. it failed and showed a toast): come back in.
			if (minecraft.gui.screen() == this) {
				leave.snap(0f);
				enter.snap(0f).to(1f);
			}
			return;
		}
		hits.clear();
		float k = Ui.k();
		mx = mouseX / k;
		my = mouseY / k;
		Ui.push(g);
		float t = shown();
		// Content settles from slightly lower and smaller; leaving lifts it slightly up.
		float lift = (1f - enter.get()) * 10f - leave.get() * 8f;
		float s = 0.985f + 0.015f * t;
		float cx = Ui.width() / 2f, cy = Ui.height() / 2f;
		g.pose().translate(cx, cy + lift);
		g.pose().scale(s, s);
		g.pose().translate(-cx, -cy);
		boolean interactive = contentInteractive();
		float realX = mx, realY = my;
		if (!interactive) {
			mx = my = -1e4f;
		}
		content(g, t);
		g.pose().popMatrix();
		mx = realX;
		my = realY;
		if (!interactive) hits.clear();
		Ui.push(g);
		extractOverlay(g);
		g.pose().popMatrix();
	}

	/** Draw the menu in Nyx units; t is overall visibility. */
	protected abstract void content(GuiGraphicsExtractor g, float t);

	/** False while a dialog is up: the content below then ignores the mouse. */
	protected boolean contentInteractive() {
		return true;
	}

	/** Drawn after content in Nyx units, without the entrance transform (dialogs, toasts). */
	protected void extractOverlay(GuiGraphicsExtractor g) {
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (leaving()) return true;
		float k = Ui.k();
		float x = (float) event.x() / k, y = (float) event.y() / k;
		boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if ((left || h.rightToo) && Ui.inside(x, y, h.x, h.y, h.w, h.h)) {
				AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
				h.click.run();
				return true;
			}
		}
		return clickedNothing(x, y, event, doubleClick);
	}

	protected boolean clickedNothing(float x, float y, MouseButtonEvent event, boolean doubleClick) {
		return false;
	}

	// ---- shared pieces ----

	public static final char ICON_BACK = '\ue06e', ICON_SEARCH = '\ue151', ICON_PLAY = '\ue13c', ICON_PLUS = '\ue13d',
		ICON_PENCIL = '\ue1f9', ICON_TRASH = '\ue18e', ICON_REFRESH = '\ue145', ICON_LOGIN = '\ue10d', ICON_GLOBE = '\ue0e8',
		ICON_WIFI_OFF = '\ue1af', ICON_X = '\ue1b2', ICON_CHECK = '\ue06c', ICON_CHEVRON_UP = '\ue070', ICON_CHEVRON_RIGHT = '\ue06f',
		ICON_ARROW_LEFT = '\ue048', ICON_ARROW_RIGHT = '\ue049';

	/** One entry of a bottom action bar. */
	protected record Action(char icon, String label, boolean enabled, boolean primary, Runnable run) {
	}

	/** Round glass back button. */
	protected void backButton(GuiGraphicsExtractor g, float x, float y, float t, Runnable back) {
		float s = 36;
		boolean on = hover(x, y, s, s);
		float hv = anim("nyx:back", on);
		Glass.fill(g, x, y, s, s, s / 2f, Anim.white(t * (0.06f + 0.08f * hv)));
		Glass.stroke(g, x, y, s, s, s / 2f, Anim.white(t * (0.16f + 0.16f * hv)));
		// The arrow leans the way it goes.
		Text.icon(g, ICON_ARROW_LEFT, 16, x + s / 2f - 2f * hv, y + s / 2f, Anim.white(t * (0.8f + 0.2f * hv)));
		hit(x, y, s, s, back);
	}

	/** Title with a muted line under it. */
	protected void header(GuiGraphicsExtractor g, String title, String subtitle, float x, float y, float t) {
		Ui.text(g, Type.title(Component.literal(title)), x, y, Anim.white(t));
		Ui.text(g, Type.small(subtitle), x, y + 18, Anim.white(t * 0.5f));
	}

	/**
	 * A floating pill of actions, centred on cx. A highlight glides to whichever action is hovered.
	 */
	protected void actionBar(GuiGraphicsExtractor g, float cx, float y, List<Action> actions, float t) {
		float h = 32, pad = 4, gap = 2;
		float[] widths = new float[actions.size()];
		float total = pad * 2 + gap * (actions.size() - 1);
		for (int i = 0; i < actions.size(); i++) {
			Action a = actions.get(i);
			widths[i] = 14 + 12 + 7 + Ui.textWidth(Type.body(a.label)) + 14;
			total += widths[i];
		}
		float x0 = cx - total / 2f;
		Glass.glow(g, x0, y + 4, total, h, h / 2f, 22, Anim.alpha(t * 0.5f) << 24);
		Glass.fill(g, x0, y, total, h, h / 2f, Anim.alpha(t * 0.78f) << 24 | 0x0C0C0F);
		Glass.stroke(g, x0, y, total, h, h / 2f, Anim.white(t * 0.2f));

		int hovered = -1;
		float ix = x0 + pad;
		float[] xs = new float[actions.size()];
		for (int i = 0; i < actions.size(); i++) {
			xs[i] = ix;
			if (actions.get(i).enabled && !actions.get(i).primary && hover(ix, y + pad, widths[i], h - pad * 2)) hovered = i;
			ix += widths[i] + gap;
		}
		float on = anim("nyx:bar:on", hovered >= 0, 18f);
		if (hovered >= 0) {
			// Appearing from nothing: start under the cursor instead of sliding in from the last spot.
			if (on < 0.05f) {
				anims.computeIfAbsent("nyx:bar:x", k -> new Anim(22f, 0f, Anim.Kind.HOVER)).snap(xs[hovered]);
				anims.computeIfAbsent("nyx:bar:w", k -> new Anim(22f, 0f, Anim.Kind.HOVER)).snap(widths[hovered]);
			}
			barX = xs[hovered];
			barW = widths[hovered];
		}
		float hx = animTo("nyx:bar:x", barX, 22f);
		float hw = animTo("nyx:bar:w", barW, 22f);
		if (on > 0.01f) Glass.fill(g, hx, y + pad, hw, h - pad * 2, (h - pad * 2) / 2f, Anim.white(t * 0.1f * on));

		for (int i = 0; i < actions.size(); i++) {
			Action a = actions.get(i);
			float bx = xs[i], bw = widths[i], by = y + pad, bh = h - pad * 2;
			float alpha = a.enabled ? 1f : 0.32f;
			int textRgb = 0xFFFFFF;
			if (a.primary && a.enabled) {
				boolean pon = hover(bx, by, bw, bh);
				float ph = anim(a.label + ":primary", pon);
				Glass.fill(g, bx - ph, by - ph * 0.5f, bw + ph * 2, bh + ph, bh / 2f, dev.nyxclient.ui.Palette.accent(t * (0.92f + 0.08f * ph)));
				textRgb = 0x0B0B0E;
			}
			float textA = t * alpha * (a.primary && a.enabled ? 1f : 0.85f);
			Text.icon(g, a.icon, 12, bx + 14 + 6, by + bh / 2f, Anim.alpha(textA) << 24 | textRgb);
			Ui.text(g, Type.body(a.label), bx + 14 + 12 + 7, by + bh / 2f - 5.5f, Anim.alpha(textA) << 24 | textRgb);
			if (a.enabled) hit(bx, by, bw, bh, a.run);
		}
	}

	/** A pill button; primary is solid white with dark text. */
	protected void button(GuiGraphicsExtractor g, String key, float x, float y, float w, float h, char icon, String label, boolean primary, float t, Runnable run) {
		boolean on = hover(x, y, w, h);
		float hv = anim(key, on);
		float grow = hv * 1.2f;
		float bx = x - grow, by = y - grow * 0.5f, bw = w + grow * 2, bh = h + grow;
		int textRgb;
		if (primary) {
			Glass.glow(g, bx, by + 3, bw, bh, bh / 2f, 16, Anim.alpha(t * (0.15f + 0.2f * hv)) << 24 | 0xFFFFFF);
			Glass.fill(g, bx, by, bw, bh, bh / 2f, dev.nyxclient.ui.Palette.accent(t));
			textRgb = 0x0B0B0E;
		} else {
			Glass.fill(g, bx, by, bw, bh, bh / 2f, Anim.white(t * (0.07f + 0.07f * hv)));
			Glass.stroke(g, bx, by, bw, bh, bh / 2f, Anim.white(t * (0.18f + 0.16f * hv)));
			textRgb = 0xFFFFFF;
		}
		Component lc = Type.body(label);
		float iw = icon == 0 ? 0 : 12 + 7;
		float cw = iw + Ui.textWidth(lc);
		float tx = x + w / 2f - cw / 2f;
		if (icon != 0) Text.icon(g, icon, 12, tx + 6, y + h / 2f, Anim.alpha(t) << 24 | textRgb);
		Ui.text(g, lc, tx + iw, y + h / 2f - 5.5f, Anim.alpha(t) << 24 | textRgb);
		hit(x, y, w, h, run);
	}

	/** A loading placeholder that breathes and has a soft light sweeping across it. */
	protected void skeleton(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, float t) {
		float time = Sky.seconds();
		float pulse = 0.5f + 0.5f * (float) Math.sin(time * 3.2f);
		Glass.fill(g, x, y, w, h, r, Anim.white(t * (0.05f + 0.025f * pulse)));
		float p = (time % 1.6f) / 1.6f;
		float sx = x - w * 0.3f + w * 1.6f * p;
		g.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + w), (int) Math.ceil(y + h));
		Glass.glow(g, sx, y, 1, h, 0, Math.max(8, w * 0.22f), Anim.white(t * 0.07f));
		g.disableScissor();
	}

	/** An empty state: an icon in a ring, a heading and a line of help. */
	protected void emptyState(GuiGraphicsExtractor g, float cx, float cy, char icon, String title, String body, float t) {
		float s = 48;
		// The badge floats as one piece: moved by the pose, so the glyph can't step apart from its ring.
		g.pose().pushMatrix();
		g.pose().translate(0, (float) Math.sin(Sky.seconds() * 1.4f) * 2f);
		Glass.glow(g, cx - s / 2f, cy - s / 2f, s, s, s / 2f, 26, Anim.white(t * 0.05f));
		Glass.fill(g, cx - s / 2f, cy - s / 2f, s, s, s / 2f, Anim.white(t * 0.06f));
		Glass.stroke(g, cx - s / 2f, cy - s / 2f, s, s, s / 2f, Anim.white(t * 0.22f));
		Text.icon(g, icon, 20, cx, cy, Anim.white(t * 0.9f));
		g.pose().popMatrix();
		Component tc = Type.body(title);
		Ui.text(g, tc, cx - Ui.textWidth(tc) / 2f, cy + 36, Anim.white(t));
		Component bc = Type.small(body);
		Ui.text(g, bc, cx - Ui.textWidth(bc) / 2f, cy + 50, Anim.white(t * 0.5f));
	}
}
