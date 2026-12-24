package dev.nyxclient.screen.menu;

import dev.nyxclient.ui.Lang;
import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Ui;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * A searchable list of cards with a floating action bar: the shape of both the world and the
 * server menu. Subclasses supply the entries and draw each card's inside.
 */
public abstract class NyxListScreen<T> extends NyxMenu {
	protected static final float CARD_H = 60, CARD_GAP = 8, TOP = 82;

	protected final Screen parent;
	protected final TextInput search;
	private static final float STEP = CARD_H + CARD_GAP;
	private final Anim scroll = new Anim(16f, 0f, Anim.Kind.SCROLL);
	/** Where each card is right now, in list units; it glides to where it belongs. */
	private final Map<T, Anim> rows = new IdentityHashMap<>();
	/** The card under a held button, and still while it glides into its place afterwards. */
	private @Nullable T held;
	private boolean pressed, dragging, pressedIcon;
	private final Anim lift = new Anim(18f, 0f, Anim.Kind.HOVER);
	/** The pointer between whole pixels, and where on the card it took hold. */
	private float pointerY, pressY, grabY;
	private long lastFrame;
	private float maxScroll;
	protected @Nullable T selected;
	private @Nullable T lastClicked;
	private long lastClickTime;
	/** Time an action asked to be confirmed (delete); a second press within 3 s goes ahead. */
	protected long confirmAt;

	protected NyxListScreen(Component title, Screen parent, String searchHint) {
		super(title);
		this.parent = parent;
		this.search = new TextInput(searchHint, ICON_SEARCH, 64);
	}

	protected abstract String heading();

	protected abstract String subheading();

	/** All entries, or null while still loading. */
	protected abstract @Nullable List<T> entries();

	protected abstract boolean matches(T entry, String query);

	protected abstract void card(GuiGraphicsExtractor g, T entry, float x, float y, float w, float h, float a, float hover, boolean selected);

	protected abstract List<Action> actions();

	protected abstract void activate(T entry);

	/** Moves an entry within {@link #entries()}. */
	protected abstract void move(T entry, int to);

	protected abstract void saveOrder();

	/** Pinned entries stay on top: neither kind can be moved among the other. */
	protected boolean pinned(T entry) {
		return false;
	}

	protected abstract void empty(GuiGraphicsExtractor g, float cx, float cy, float t);

	protected void back() {
		go(() -> parent);
	}

	protected boolean confirming() {
		return System.currentTimeMillis() - confirmAt < 3000;
	}

	protected List<T> visible() {
		List<T> all = entries();
		if (all == null) return List.of();
		String q = search.value().trim().toLowerCase(Locale.ROOT);
		return q.isEmpty() ? all : all.stream().filter(e -> matches(e, q)).toList();
	}

	@Override
	protected void content(GuiGraphicsExtractor g, float t) {
		float w = Ui.width(), h = Ui.height();
		float f0 = stagger(0);
		backButton(g, 32, 28, f0, this::back);
		header(g, heading(), subheading(), 74, 30, f0);
		float sw = Math.min(240, w * 0.25f);
		boolean sh = hover(w - 32 - sw, 28, sw, 30);
		search.draw(g, w - 32 - sw, 28, sw, 30, f0, sh);
		hit(w - 32 - sw, 28, sw, 30, () -> search.setFocused(true));

		float lw = Math.min(680, w - 160);
		float lx = w / 2f - lw / 2f;
		float bottom = h - 74;
		List<T> all = entries();
		List<T> list = visible();
		if (selected != null && !list.contains(selected)) selected = null;

		float contentH = all == null ? 0 : list.size() * STEP;
		maxScroll = Math.max(0, contentH - (bottom - TOP) + 8);
		if (scroll.target() > maxScroll) scroll.to(maxScroll);
		if (dragging) drag(bottom);
		float sc = scroll.get();

		g.enableScissor(Math.round(lx - 20), Math.round(TOP - 4), Math.round(lx + lw + 20), Math.round(bottom));
		if (all == null) {
			for (int i = 0; i < 4; i++) {
				float y = TOP + i * (CARD_H + CARD_GAP);
				float a = stagger(1 + i) * (1f - i * 0.18f);
				Glass.fill(g, lx, y, lw, CARD_H, 14, Anim.white(a * 0.035f));
				skeleton(g, lx + 10, y + 10, 40, 40, 10, a);
				skeleton(g, lx + 62, y + 14, 150, 9, 4.5f, a);
				skeleton(g, lx + 62, y + 31, 260, 7, 3.5f, a * 0.8f);
				skeleton(g, lx + lw - 70, y + 14, 56, 9, 4.5f, a * 0.8f);
			}
		} else if (list.isEmpty()) {
			if (search.value().isBlank()) {
				empty(g, w / 2f, (TOP + bottom) / 2f - 40, stagger(1));
			} else {
				emptyState(g, w / 2f, (TOP + bottom) / 2f - 40, ICON_SEARCH, "Nothing found", Lang.tr("No match for “%s”", search.value().trim()), stagger(1));
			}
		} else {
			if (rows.size() > list.size()) rows.keySet().retainAll(list);
			for (int i = 0; i < list.size(); i++) {
				if (list.get(i) != held) row(g, list.get(i), i, lx, lw, sc, bottom);
			}
			// Last, so it passes over the others.
			int h0 = held == null ? -1 : list.indexOf(held);
			if (h0 >= 0) row(g, held, h0, lx, lw, sc, bottom);
			if (!pressed && lift.get() < 0.01f) held = null;
			if (maxScroll > 0) {
				float track = bottom - TOP - 8;
				float thumb = Math.max(30, track * (bottom - TOP) / contentH);
				float ty = TOP + 4 + (track - thumb) * (sc / maxScroll);
				Glass.fill(g, lx + lw + 10, ty, 3, thumb, 1.5f, Anim.white(t * 0.2f));
			}
		}
		g.disableScissor();

		// Fade the list into the bar instead of cutting it.
		actionBar(g, w / 2f, h - 54, actions(), stagger(6));
	}

	private void row(GuiGraphicsExtractor g, T e, int i, float lx, float lw, float sc, float bottom) {
		Anim at = rows.computeIfAbsent(e, k -> new Anim(14f, i * STEP, Anim.Kind.HOVER));
		boolean mine = e == held, carried = mine && dragging;
		float y = TOP - sc + (carried ? at.snap(heldY()).get() : at.to(i * STEP).get());
		if (y + CARD_H < TOP - 10 || y > bottom) return;
		float a = stagger(1 + Math.min(i, 8)), up = mine ? lift.to(dragging ? 1f : 0f).get() : 0f;
		boolean inside = my >= TOP && my < bottom;
		float hv = anim(e, carried || !dragging && inside && hover(lx, y, lw, CARD_H), 16f);
		boolean sel = e == selected;
		float sv = anim(new SelKey(e), sel, 18f);
		g.pose().pushMatrix();
		g.pose().translate(0, (1f - a) * 12f);
		if (up > 0.01f) {
			float s = 1f + 0.015f * up, cx = lx + lw / 2f, cy = y + CARD_H / 2f;
			g.pose().translate(cx, cy);
			g.pose().scale(s, s);
			g.pose().translate(-cx, -cy);
			Glass.glow(g, lx, y + 5 * up, lw, CARD_H, 14, 20, Anim.alpha(a * up * 0.6f) << 24);
			// Whatever it passes over must not shine through.
			Glass.fill(g, lx, y, lw, CARD_H, 14, Anim.alpha(a * up * 0.9f) << 24 | 0x0C0C0F);
		}
		drawCardFrame(g, lx, y, lw, CARD_H, a, hv, sv);
		// No play button on a card that is being carried.
		card(g, e, lx, y, lw, CARD_H, a, hv * (1f - up), sel);
		g.pose().popMatrix();
		if (inside && !dragging) {
			hit(lx, y, lw, CARD_H, () -> {
				press(e, y, false);
				click(e);
			});
			// The icon is a play button: one click goes straight in, once it is clear it isn't a drag.
			hit(lx + 10, y + 10, 40, 40, () -> {
				press(e, y, true);
				selected = e;
				lastClicked = null;
			});
		}
	}

	// ---- drag and drop ----

	private void press(T e, float y, boolean icon) {
		held = e;
		lift.snap(0f);
		pressed = true;
		pressedIcon = icon;
		pressY = pointerY;
		grabY = pointerY - y;
	}

	/** First and last place the held card may go to. */
	private int[] range(T e) {
		List<T> all = entries();
		int pins = (int) all.stream().filter(this::pinned).count();
		return pinned(e) ? new int[] {0, pins - 1} : new int[] {pins, all.size() - 1};
	}

	/** Follows the pointer, but past its own group it only gives a little, like a rubber band. */
	private float heldY() {
		int[] r = range(held);
		float y = pointerY - grabY - TOP + scroll.get(), lo = r[0] * STEP, hi = r[1] * STEP;
		if (y < lo) return lo - give(lo - y);
		return y > hi ? hi + give(y - hi) : y;
	}

	private static float give(float past) {
		return 18f * (1f - (float) Math.exp(-past / 50f));
	}

	private void drag(float bottom) {
		long now = System.nanoTime();
		float dt = Math.min((now - lastFrame) / 1e9f, 0.1f);
		lastFrame = now;
		// The list was loaded anew meanwhile.
		if (entries() == null || !entries().contains(held)) {
			held = null;
			pressed = dragging = false;
			return;
		}
		// Near an edge the list scrolls along, faster the closer it gets.
		float edge = Math.max(0, TOP + 36 - pointerY) - Math.max(0, pointerY - (bottom - 36));
		if (edge != 0) scroll.to(Math.clamp(scroll.target() - Math.clamp(edge, -60, 60) * 12 * dt, 0, maxScroll));
		int[] r = range(held);
		int to = Math.clamp(Math.round(heldY() / STEP), r[0], r[1]);
		if (to != entries().indexOf(held)) move(held, to);
	}

	private void drop() {
		pressed = false;
		if (!dragging) return;
		dragging = false;
		saveOrder();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		// A second button must not take hold of another card.
		if (pressed) return true;
		pointerY = (float) event.y() / Ui.k();
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!pressed) return super.mouseDragged(event, dx, dy);
		pointerY = (float) event.y() / Ui.k();
		// A filtered list has gaps, so there is no telling where in the whole one it would go.
		if (!dragging && !leaving() && search.value().isBlank() && Math.abs(pointerY - pressY) > 4) {
			dragging = true;
			lastFrame = System.nanoTime();
			// No jump by the few pixels that tell a drag from a click.
			grabY += Math.signum(pointerY - pressY) * 4;
			lastClicked = null;
			confirmAt = 0;
		}
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (!pressed || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseReleased(event);
		boolean play = pressedIcon && !dragging;
		T e = held;
		drop();
		if (play) activate(e);
		return true;
	}

	@Override
	public void removed() {
		super.removed();
		drop();
	}

	private record SelKey(Object entry) {
	}

	private void drawCardFrame(GuiGraphicsExtractor g, float x, float y, float w, float h, float a, float hv, float sv) {
		Glass.fill(g, x, y, w, h, 14, Anim.alpha(a * 0.55f) << 24 | 0x0C0C0F);
		Glass.fill(g, x, y, w, h, 14, Anim.white(a * (0.03f + 0.03f * hv + 0.04f * sv)));
		Glass.stroke(g, x, y, w, h, 14, Anim.white(a * (0.1f + 0.1f * hv + 0.25f * sv)));
		// Selected: a short bar on the left edge grows to full height.
		if (sv > 0.01f) {
			float bh = (h - 24) * sv;
			Glass.fill(g, x + 3, y + h / 2f - bh / 2f, 2.5f, bh, 1.25f, Anim.white(a * sv));
		}
	}

	private void click(T e) {
		long now = System.currentTimeMillis();
		if (e == lastClicked && now - lastClickTime < 350) {
			activate(e);
		}
		selected = e;
		lastClicked = e;
		lastClickTime = now;
		confirmAt = 0;
		search.setFocused(false);
	}

	@Override
	protected boolean clickedNothing(float x, float y, MouseButtonEvent event, boolean doubleClick) {
		search.setFocused(false);
		return false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		scroll.to(Math.max(0, Math.min(maxScroll, scroll.target() - (float) scrollY * 40)));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key == InputConstants.KEY_ESCAPE) {
			if (search.focused() && !search.value().isEmpty()) {
				search.setValue("");
			} else {
				back();
			}
			return true;
		}
		List<T> list = visible();
		if (event.hasAltDown() && (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP) && selected != null && !pressed && search.value().isBlank()) {
			int to = list.indexOf(selected) + (key == InputConstants.KEY_DOWN ? 1 : -1);
			int[] r = range(selected);
			if (to >= r[0] && to <= r[1]) {
				move(selected, to);
				saveOrder();
				reveal(to);
			}
			return true;
		}
		if ((key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP) && !list.isEmpty()) {
			int i = selected == null ? -1 : list.indexOf(selected);
			i = Math.max(0, Math.min(list.size() - 1, i + (key == InputConstants.KEY_DOWN ? 1 : -1)));
			selected = list.get(i);
			reveal(i);
			return true;
		}
		if (key == InputConstants.KEY_RETURN && selected != null && !search.focused()) {
			activate(selected);
			return true;
		}
		if (search.keyPressed(event)) return true;
		if (key == InputConstants.KEY_RETURN && search.focused()) {
			search.setFocused(false);
			if (selected == null && !list.isEmpty()) selected = list.get(0);
			return true;
		}
		return super.keyPressed(event);
	}

	/** Scrolls just far enough to show this one. */
	private void reveal(int i) {
		float y = i * STEP, view = Ui.height() - 74 - TOP;
		if (y < scroll.target()) scroll.to(y);
		if (y + CARD_H > scroll.target() + view) scroll.to(Math.min(maxScroll, y + CARD_H - view + 8));
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		// Typing anywhere searches.
		if (!search.focused() && event.isAllowedChatCharacter()) search.setFocused(true);
		return search.charTyped(event);
	}
}
