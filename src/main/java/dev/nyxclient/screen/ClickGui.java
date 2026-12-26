package dev.nyxclient.screen;

import java.util.stream.Stream;
import dev.nyxclient.ui.Lang;
import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Codes;
import dev.nyxclient.module.Config;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Setting;
import dev.nyxclient.screen.menu.TextInput;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.ProfileCard;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * The module menu: a glass window with a category sidebar, a two-column module grid, search,
 * and a settings panel that slides in over the grid. Everything is laid out in Nyx units.
 */
public final class ClickGui extends Screen {
	private static final char ICON_SEARCH = '', ICON_GEAR = '', ICON_BACK = '',
		ICON_NEXT = '', ICON_PREV = '', ICON_MOVE = '';
	private static final float WIN_W = 560, WIN_H = 360, SIDE = 124, RADIUS = 12, PAD = 16,
		CARD_H = 40, GAP = 8, HEADER = 50;

	private static Category lastCategory = Category.VISUALS;

	private final Anim open = new Anim(13f, 0f, Anim.Kind.OPEN).to(1f);
	private final Anim content = new Anim(14f, 1f, Anim.Kind.OPEN);
	private final Anim panel = new Anim(15f, 0f, Anim.Kind.OPEN);
	private final Anim navY = new Anim(20f, -1f, Anim.Kind.HOVER);
	private final Anim scroll = new Anim(18f, 0f, Anim.Kind.SCROLL), panelScroll = new Anim(18f, 0f, Anim.Kind.SCROLL);
	private float maxPanelScroll, panelTop, panelBottom;
	/** The settings rows' hits sit at [rowHitsFrom, rowHitsTo) in hits. */
	private int rowHitsFrom, rowHitsTo;
	private final Map<Object, Anim> anims = new HashMap<>();
	private final List<Hit> hits = new ArrayList<>();
	private final ProfileCard card = new ProfileCard();
	private float cardX, cardY;

	private Category category = lastCategory;
	private String query = "";
	private @Nullable Module opened;
	private @Nullable Module shown;
	private @Nullable Module binding;
	private Setting.@Nullable Key bindingKey;
	private Setting.@Nullable Text editing;
	private @Nullable TextInput input;
	private Setting.@Nullable Slider dragging;
	private float dragX, dragW;
	private float maxScroll;
	private boolean closing;
	private float wx, wy, ww, wh;

	/** The screen to draw blurred behind the menu and return to, e.g. the title screen; null in game. */
	private final @Nullable Screen parent;

	public ClickGui() {
		this(null);
	}

	public ClickGui(@Nullable Screen parent) {
		super(Component.literal("Nyx"));
		this.parent = parent;
		// Built once per open: the skin cache keys on this object, so a new one every frame would re-resolve it.
	}

	/** Opens on this module's settings, e.g. from the HUD editor. */
	public ClickGui show(Module m) {
		direct = true;
		category = lastCategory = m.category;
		openPanel(m);
		panel.snap(1f);
		return this;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private boolean searchFocused;
	private long codeAt;
	/** Opened straight on one module's settings: Esc leaves the menu instead of going back to the grid. */
	private boolean direct;

	private record Hit(float x, float y, float w, float h, Runnable click, Setting.@Nullable Slider slider) {
	}

	private void hit(float x, float y, float w, float h, Runnable click) {
		hits.add(new Hit(x, y, w, h, click, null));
	}

	private float anim(Object key, float target, float speed) {
		return anims.computeIfAbsent(key, k -> new Anim(speed, target, Anim.Kind.HOVER)).to(target).get();
	}

	private boolean blurOn() {
		// Over a Nyx menu the background stays sharp and moving; blur is for the world.
		return parent == null && Modules.INTERFACE.blurs() && minecraft.options.getMenuBackgroundBlurriness() >= 1f;
	}

	private void layout() {
		ww = Math.min(WIN_W, Ui.width() - 40);
		wh = Math.min(WIN_H + (Modules.PLUS ? 40 : 0), Ui.height() - 40);
		wx = (Ui.width() - ww) / 2f;
		wy = (Ui.height() - wh) / 2f;
	}

	/** Every module's key in one place, the bound ones first. */
	private boolean keybinds() {
		return category == Category.KEYBINDS && query.isEmpty();
	}

	private List<Module> visible() {
		if (keybinds()) return Modules.all().stream().filter(Module::canToggle).sorted(java.util.Comparator.comparing((Module m) -> m.key() == 0)).toList();
		if (query.isEmpty()) return Modules.all().stream().filter(m -> m.category == category).toList();
		String q = query.toLowerCase(Locale.ROOT);
		return Modules.all().stream()
			.filter(m -> Stream.of(m.name.getString(), m.description.getString()).anyMatch(s -> s.toLowerCase(Locale.ROOT).contains(q) || Lang.tr(s).toLowerCase(Lang.locale()).contains(q) || Lang.tr(s).toLowerCase(Locale.ROOT).contains(q)))
			.toList();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		if (parent != null) {
			// The menu behind keeps living (sky, animations), just out of reach of the mouse.
			parent.extractBackground(g, -1, -1, a);
			parent.extractRenderState(g, -1, -1, a);
			g.nextStratum();
		}
		if (blurOn()) g.blurBeforeThisStratum();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		float t = open.get();
		if (closing && t <= 0.02f) {
			minecraft.gui.setScreen(parent);
			return;
		}
		hits.clear();
		layout();
		float k = Ui.k();
		float mx = mouseX / k, my = mouseY / k;
		float s = 0.96f + 0.04f * t;
		float cxw = wx + ww / 2f, cyw = wy + wh / 2f;

		Ui.push(g);
		if (blurOn()) {
			Glass.backdrop(g, cxw - ww * s / 2f, cyw - wh * s / 2f, ww * s, wh * s, RADIUS * s, 1f - t, Ui.width(), Ui.height());
			g.nextStratum();
		}
		// Dim the world and lift the window off it with a soft shadow.
		Glass.fill(g, 0, 0, Ui.width(), Ui.height(), 0, Anim.alpha(t * (parent == null ? 0.38f : 0.3f)) << 24);
		Glass.glow(g, cxw - ww * s / 2f, cyw - wh * s / 2f + 6, ww * s, wh * s, RADIUS * s, 36, Anim.alpha(t * 0.55f) << 24);
		g.pose().translate(cxw, cyw);
		g.pose().scale(s, s);
		g.pose().translate(-cxw, -cyw);

		Glass.fill(g, wx, wy, ww, wh, RADIUS, Anim.alpha(t * (parent == null ? 0.84f : 0.95f)) << 24 | 0x0B0B0E);
		Glass.stroke(g, wx, wy, ww, wh, RADIUS, Anim.white(t * 0.24f));
		Glass.fill(g, wx + SIDE, wy, 0.5f, wh, 0, Anim.white(t * 0.09f));

		sidebar(g, t, mx, my);
		main(g, t, mx, my);
		card.draw(g, cardX, cardY, mx, my);

		g.pose().popMatrix();
	}

	// ---- sidebar ----

	private void sidebar(GuiGraphicsExtractor g, float t, float mx, float my) {
		float x = wx + 10, y = wy + 16;
		Text.draw(g, Face.DISPLAY_BOLD, 26, Modules.PLUS ? "NYX+" : "NYX", x + 6, y - 2, Anim.white(t), 0.14f);
		Ui.text(g, Type.small("Visual client"), x + 7, y + 26, Anim.white(t * 0.5f));
		y += 50;

		// Nyx+ has more to list: rows get lower when the window is.
		long rows = java.util.Arrays.stream(Category.values()).filter(c -> Modules.PLUS || c.section != Category.Section.PLUS).count();
		int sections = Category.Section.values().length - (Modules.PLUS ? 0 : 1);
		float room = wy + wh - 46 - y, gap = Math.min(9, Math.max(2, (room - rows * 23 - sections * 13) / sections));
		float iw = SIDE - 20, ih = Math.min(20, (room - sections * (13 + gap)) / rows - 3), dy = (ih - 20) / 2;
		Float activeY = null;
		List<Runnable> items = new ArrayList<>();
		int index = 0;
		for (Category.Section section : Category.Section.values()) {
			if (section == Category.Section.PLUS && !Modules.PLUS) continue;
			float sectionAlpha = t * stagger(index++);
			float labelY = y;
			items.add(() -> Ui.text(g, Type.small(section.label), x + 6, labelY, Anim.white(sectionAlpha * 0.45f)));
			y += 13;
			for (Category c : Category.values()) {
				if (c.section != section) continue;
				float itemY = y, itemAlpha = t * stagger(index++);
				boolean active = query.isEmpty() && c == category;
				if (active) activeY = itemY;
				boolean hover = Ui.inside(mx, my, x, itemY, iw, ih);
				float h = anim(c, hover && !active ? 1f : 0f, 18f);
				hit(x, itemY, iw, ih, () -> selectCategory(c));
				long on = Modules.all().stream().filter(m -> c == Category.KEYBINDS ? m.canToggle() && m.key() != 0 : m.category == c && m.enabled() && m.canToggle()).count();
				items.add(() -> {
					if (h > 0.01f) Glass.fill(g, x, itemY, iw, ih, 6, Anim.white(itemAlpha * 0.045f * h));
					float bright = active ? 1f : 0.68f + 0.32f * h;
					Ui.text(g, Type.icon(c.icon), x + 7, itemY + 6 + dy, Anim.white(itemAlpha * bright));
					Ui.text(g, Type.body(c.label), x + 23 + 1.5f * h, itemY + 6 + dy, Anim.white(itemAlpha * bright));
					if (on > 0) {
						Component n = Type.small(String.valueOf(on));
						float bw = Math.max(14, Ui.textWidth(n) + 8);
						Glass.fill(g, x + iw - bw - 4, itemY + 4 + dy, bw, 12, 6, Anim.white(itemAlpha * (active ? 0.16f : 0.08f)));
						Ui.text(g, n, x + iw - 4 - bw / 2f - Ui.textWidth(n) / 2f, itemY + 6.5f + dy, Anim.white(itemAlpha * 0.8f));
					}
				});
				y += ih + 3;
			}
			y += gap;
		}

		// The highlight glides between items rather than jumping.
		if (activeY != null) {
			if (navY.target() < 0) navY.snap(activeY);
			float ny = navY.to(activeY).get();
			Glass.fill(g, x, ny, iw, ih, 6, Anim.white(t * 0.10f));
			Glass.stroke(g, x, ny, iw, ih, 6, Anim.white(t * 0.10f));
		}
		items.forEach(Runnable::run);

		// Profile: click for the full card.
		float py = wy + wh - 40, ph = 30;
		float pv = anim("profile", Ui.inside(mx, my, x, py, iw, ph) || card.open ? 1f : 0f, 12f);
		Glass.fill(g, x, py, iw, ph, 8, Anim.white(t * (0.04f + 0.05f * pv)));
		Glass.stroke(g, x, py, iw, ph, 8, Anim.white(t * (0.08f + 0.14f * pv)));
		ProfileCard.face(g, x + 7, py + 7, 16, t);
		hit(x, py, iw, ph, () -> card.open = true);
		cardX = x + iw + 14;
		cardY = Math.min(Math.max(10, py + ph - ProfileCard.H), Ui.height() - ProfileCard.H - 10);
		Ui.textClipped(g, Type.BODY.raw(minecraft.getUser().getName()), x + 30, py + 6.5f, iw - 36, Anim.white(t * 0.95f));
		Ui.text(g, Type.small("Nyx"), x + 30, py + 17, Anim.white(t * 0.5f));
	}

	/** Items fade in one after another while the window opens. */
	private float stagger(int i) {
		return Anim.clamp01(open.get() * 1.6f - i * 0.06f);
	}

	private void selectCategory(Category c) {
		binding = null;
		if (c == category && query.isEmpty() && opened == null) return;
		category = lastCategory = c;
		query = "";
		closePanel();
		scroll.snap(0);
		content.snap(0).to(1f);
	}

	// ---- main area ----

	private void main(GuiGraphicsExtractor g, float t, float mx, float my) {
		float cx = wx + SIDE, cw = ww - SIDE;
		float pt = panel.get();
		float ct = content.get();
		if (pt <= 0.001f && opened == null) shown = null;

		// Header and search fade out as the settings panel takes over.
		float headA = t * (1f - pt);
		List<Module> list = visible();
		String title = query.isEmpty() ? category.label : "Search";
		Ui.text(g, Type.title(Component.literal(title)), cx + PAD, wy + 16, Anim.white(headA));
		long on = list.stream().filter(m -> m.enabled() && m.canToggle()).count();
		Ui.text(g, Type.small(list.size() + (list.size() == 1 ? " module" : " modules") + " · " + on + " on"), cx + PAD, wy + 30, Anim.white(headA * 0.55f));
		searchBox(g, cx + cw - PAD - 150, wy + 15, 150, 22, headA);
		if (headA > 0.01f) {
			float bx = headButton(g, "Share", null, cx + cw - PAD - 150 - 8, wy + 15, headA, mx, my, () -> openPanel(Modules.SHARE));
			if (category == Category.HUD && query.isEmpty()) headButton(g, "Edit layout", Type.icon(ICON_MOVE), bx - 8, wy + 15, headA, mx, my, () -> minecraft.gui.setScreen(new HudEditor(new ClickGui(this.parent))));
		}
		Glass.fill(g, cx + PAD, wy + HEADER - 0.5f, cw - PAD * 2, 0.5f, 0, Anim.white(t * 0.07f));

		float top = wy + HEADER, bottom = wy + wh - 1;
		g.enableScissor(Math.round(cx), Math.round(top), Math.round(cx + cw), Math.round(bottom));
		if (pt < 0.999f) grid(g, list, t * ct * (1f - pt), cx - 20 * pt + 10 * (1f - ct), cw, top, bottom, mx, my, opened == null);
		if (shown != null && pt > 0.001f) {
			float px = cx + 24 * (1f - pt), live = shown.previewHeight();
			if (live > 0) {
				// Stays in place while the settings under it scroll.
				shown.preview(g, px + PAD, top + 8, cw - PAD * 2, live, t * pt);
				top += live + 8;
				g.disableScissor();
				g.enableScissor(Math.round(cx), Math.round(top + 4), Math.round(cx + cw), Math.round(bottom));
			}
			settings(g, shown, t * pt, px, cw, top, mx, my);
		}
		g.disableScissor();
		if (shown != null && pt > 0.001f) panelHeader(g, shown, t * pt, cx + 24 * (1f - pt), cw, mx, my);
	}

	/** A small button in the header, right-aligned at rx; gives back where it starts. */
	private float headButton(GuiGraphicsExtractor g, String label, @Nullable Component icon, float rx, float y, float a, float mx, float my, Runnable run) {
		Component c = Type.small(label);
		float left = icon == null ? 11 : 22, w = Ui.textWidth(c) + left + 11, x = rx - w, h = 22;
		float hv = anim("head:" + label, Ui.inside(mx, my, x, y, w, h) ? 1f : 0f, 16f);
		Glass.fill(g, x, y, w, h, 7, Anim.white(a * (0.06f + 0.08f * hv)));
		Glass.stroke(g, x, y, w, h, 7, Anim.white(a * (0.12f + 0.2f * hv)));
		if (icon != null) Ui.text(g, icon, x + 9, y + 6.25f, Anim.white(a * (0.6f + 0.4f * hv)));
		Ui.text(g, c, x + left, y + 6.25f, Anim.white(a * (0.75f + 0.25f * hv)));
		hit(x, y, w, h, run);
		return x;
	}

	private void searchBox(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
		if (a <= 0.01f) return;
		float focus = anim("search", query.isEmpty() ? 0f : 1f, 16f);
		// Clicked into: a lit ring, a soft halo and a waiting caret. Typing without clicking skips all that.
		float ready = anim("search:ready", searchFocused ? 1f : 0f, 14f);
		if (ready > 0.01f) Glass.glow(g, x, y, w, h, 7, 10, Anim.white(a * 0.07f * ready));
		Glass.fill(g, x, y, w, h, 7, Anim.white(a * (0.05f + 0.03f * focus + 0.04f * ready)));
		Glass.stroke(g, x, y, w, h, 7, Anim.white(a * (0.10f + 0.10f * focus + 0.45f * ready)));
		Ui.text(g, Type.icon(ICON_SEARCH), x + 8, y + 6.25f, Anim.white(a * (0.5f + 0.4f * ready)));
		hit(x, y, w, h, () -> searchFocused = true);
		if (query.isEmpty()) {
			Ui.text(g, Type.small("Type to search"), x + 22 + 3 * ready, y + 6.25f, Anim.white(a * (0.35f - 0.12f * ready)));
			if (searchFocused && (System.currentTimeMillis() / 530) % 2 == 0) {
				Glass.fill(g, x + 22, y + 6, 0.75f, 10, 0, Anim.white(a * 0.8f * ready));
			}
		} else {
			Component q = Type.SMALL.raw(query);
			Ui.textClipped(g, q, x + 22, y + 6.25f, w - 30, Anim.white(a * 0.95f));
			if ((System.currentTimeMillis() / 530) % 2 == 0) {
				Glass.fill(g, x + 23 + Math.min(Ui.textWidth(q), w - 31), y + 6, 0.75f, 10, 0, Anim.white(a * 0.8f));
			}
		}
	}

	private void grid(GuiGraphicsExtractor g, List<Module> list, float a, float cx, float cw, float top, float bottom, float mx, float my, boolean interactive) {
		float colW = (cw - PAD * 2 - GAP) / 2f;
		int rows = (list.size() + 1) / 2;
		float contentH = rows * (CARD_H + GAP) - GAP + PAD * 2;
		maxScroll = Math.max(0, contentH - (bottom - top));
		if (scroll.target() > maxScroll) scroll.to(maxScroll);
		float sc = scroll.get();

		if (list.isEmpty()) {
			String msg = query.isEmpty() ? "Nothing here yet" : Lang.tr("No modules match “%s”", query);
			Component c = Type.small(msg);
			Ui.text(g, c, cx + cw / 2f - Ui.textWidth(c) / 2f, (top + bottom) / 2f - 4, Anim.white(a * 0.4f));
			return;
		}

		for (int i = 0; i < list.size(); i++) {
			Module m = list.get(i);
			float x = cx + PAD + (i % 2) * (colW + GAP);
			float y = top + PAD + (i / 2) * (CARD_H + GAP) - sc;
			if (y + CARD_H < top || y > bottom) continue;
			float ca = a * Anim.clamp01(content.get() * 1.4f - (i / 2) * 0.08f);
			card(g, m, x, y, colW, ca, mx, my, interactive && my >= top && my < bottom);
		}

		if (maxScroll > 0) {
			float trackH = bottom - top - 16;
			float thumbH = Math.max(24, trackH * (bottom - top) / contentH);
			float thumbY = top + 8 + (trackH - thumbH) * (sc / maxScroll);
			Glass.fill(g, cx + cw - 7, thumbY, 2.5f, thumbH, 1.25f, Anim.white(a * 0.18f));
		}
	}

	private void card(GuiGraphicsExtractor g, Module m, float x, float y, float w, float a, float mx, float my, boolean interactive) {
		boolean hover = interactive && Ui.inside(mx, my, x, y, w, CARD_H);
		float h = anim(m, hover ? 1f : 0f, 16f);
		Glass.fill(g, x, y, w, CARD_H, 9, Anim.white(a * (0.055f + 0.035f * h)));
		Glass.stroke(g, x, y, w, CARD_H, 9, Anim.white(a * (0.09f + 0.09f * h)));

		float right = x + w - 12;
		float textW = w - 12 - 62;
		Ui.textClipped(g, Type.body(m.name), x + 12, y + 8, textW, Anim.white(a));
		if (keybinds()) {
			Module twin = m.key() == 0 ? null : Modules.all().stream().filter(o -> o != m && o.canToggle() && o.key() == m.key()).findFirst().orElse(null);
			String note = twin != null ? Lang.tr("Same key as %s", Lang.tr(twin.name.getString())) : m.holds() ? "Hold" : "Switches on and off";
			Ui.textClipped(g, Type.small(note), x + 12, y + 23, textW, Anim.white(a * (twin != null ? 0.95f : 0.55f)));
			keyPill(g, m.key(), binding == m, right, y + 12, a);
			if (interactive) hit(x, y, w, CARD_H, () -> binding = binding == m ? null : m);
			return;
		}
		Ui.textClipped(g, Type.small(m.description), x + 12, y + 23, textW, Anim.white(a * 0.55f));

		if (m.canToggle()) {
			// Card first: later hits sit on top, so the gear wins over the card.
			if (interactive) hit(x, y, w, CARD_H, m::toggle);
			float tx = right - 22, ty = y + (CARD_H - 12) / 2f;
			toggle(g, m, tx, ty, a);
			if (!m.settings.isEmpty()) {
				float gx = tx - 20, gy = y + (CARD_H - 12) / 2f;
				boolean gh = interactive && Ui.inside(mx, my, gx - 3, gy - 3, 16, 18);
				float gearH = anim(m.id + ":gear", gh ? 1f : 0f, 18f);
				Ui.text(g, Type.icon(ICON_GEAR), gx, gy + 2, Anim.white(a * (0.5f + 0.45f * gearH)));
				if (interactive) hit(gx - 3, gy - 3, 16, 18, () -> openPanel(m));
			}
		} else {
			Ui.text(g, Type.icon(ICON_NEXT), right - 8, y + 14, Anim.white(a * (0.35f + 0.5f * h)));
			if (interactive) hit(x, y, w, CARD_H, () -> openPanel(m));
		}
	}

	/** A pill switch whose knob glides across and whose track fills in. */
	private void toggle(GuiGraphicsExtractor g, Object key, boolean on, float x, float y, float a) {
		float k = anim(key + ":knob", on ? 1f : 0f, 17f);
		float w = 22, h = 12;
		Glass.fill(g, x, y, w, h, 6, Anim.white(a * (0.12f + 0.83f * k)));
		Glass.stroke(g, x, y, w, h, 6, Anim.white(a * 0.15f * (1f - k)));
		float d = h - 4;
		float kx = x + 2 + (w - 4 - d) * k;
		int knob = Anim.alpha(a) << 24 | lerp(0xE6E6E6, 0x0A0A0C, k);
		Glass.fill(g, kx, y + 2, d, d, d / 2f, knob);
	}

	private void toggle(GuiGraphicsExtractor g, Module m, float x, float y, float a) {
		toggle(g, m, m.enabled(), x, y, a);
	}

	// ---- settings panel ----

	private void openPanel(Module m) {
		opened = shown = m;
		panelScroll.snap(0);
		binding = null;
		panel.to(1f);
	}

	private void closePanel() {
		opened = null;
		binding = null;
		bindingKey = null;
		editing = null;
		dragging = null;
		panel.to(0f);
	}

	private void settings(GuiGraphicsExtractor g, Module m, float a, float cx, float cw, float top, float mx, float my) {
		boolean live = opened == m;
		float x = cx + PAD, w = cw - PAD * 2;
		panelTop = top;
		panelBottom = wy + wh - 1;

		float y = top + PAD - panelScroll.get();
		float startY = y;
		rowHitsFrom = rowHitsTo = hits.size();
		int row = 0;
		if (m.canToggle()) {
			float ry = y;
			rowBox(g, x, ry, w, 30, a, row++);
			Ui.text(g, Type.body("Enabled"), x + 12, ry + 11, Anim.white(a * 0.9f));
			toggle(g, m, x + w - 34, ry + 9, a);
			if (live) hit(x, ry, w, 30, m::toggle);
			y += 36;
		}
		for (Setting<?> s : m.settings) {
			if (s.hidden) continue;
			float ra = a * rowStagger(row);
			switch (s) {
				case Setting.Toggle b -> {
					float ry = y;
					rowBox(g, x, ry, w, 30, a, row);
					Ui.text(g, Type.body(s.name), x + 12, ry + 11, Anim.white(ra * 0.9f));
					toggle(g, b, b.get(), x + w - 34, ry + 9, ra);
					if (live) hit(x, ry, w, 30, () -> b.set(!b.get()));
					y += 36;
				}
				case Setting.Slider sl -> {
					float ry = y;
					rowBox(g, x, ry, w, 40, a, row);
					Ui.text(g, Type.body(s.name), x + 12, ry + 9, Anim.white(ra * 0.9f));
					Component v = Type.small(sl.display());
					Ui.text(g, v, x + w - 12 - Ui.textWidth(v), ry + 10, Anim.white(ra * 0.6f));
					float tx = x + 12, tw = w - 24, ty = ry + 27;
					float f = anim(sl, (sl.get() - sl.min) / (sl.max - sl.min), 22f);
					Glass.fill(g, tx, ty, tw, 3, 1.5f, Anim.white(ra * 0.12f));
					Glass.fill(g, tx, ty, Math.max(3, tw * f), 3, 1.5f, Anim.white(ra * 0.85f));
					boolean active = dragging == sl;
					float grow = anim(sl.id + ":grab", active ? 1f : 0f, 20f);
					float d = 9 + 2 * grow;
					Glass.fill(g, tx + tw * f - d / 2f, ty + 1.5f - d / 2f, d, d, d / 2f, Anim.alpha(ra) << 24 | 0xF2F2F2);
					if (live) hits.add(new Hit(tx - 4, ry + 18, tw + 8, 18, () -> {
					}, sl));
					y += 46;
				}
				case Setting.Choice c -> {
					float ry = y;
					rowBox(g, x, ry, w, 30, a, row);
					Ui.text(g, Type.body(s.name), x + 12, ry + 11, Anim.white(ra * 0.9f));
					Component v = Type.small(c.get());
					float vw = Ui.textWidth(v);
					float vx = x + w - 26 - vw;
					Ui.text(g, Type.icon(ICON_PREV), vx - 16, ry + 10, Anim.white(ra * 0.45f));
					Ui.text(g, v, vx, ry + 11.5f, Anim.white(ra * 0.85f));
					Ui.text(g, Type.icon(ICON_NEXT), x + w - 20, ry + 10, Anim.white(ra * 0.45f));
					if (live) {
						hit(x, ry, w / 2f + (vx - x - w / 2f) - 4, 30, () -> c.cycle(-1));
						hit(vx - 4, ry, x + w - vx + 4, 30, () -> c.cycle(1));
					}
					y += 36;
				}
				case Setting.Action act -> {
					float ry = y;
					rowBox(g, x, ry, w, 30, a, row);
					Ui.text(g, Type.body(s.name), x + 12, ry + 11, Anim.white(ra * 0.9f));
					Component c = Type.small(act.button.get());
					float bw = anim(act, Ui.textWidth(c) + 24, 20f), bx = x + w - 8 - bw, hv = anim(act.id + ":button", live && Ui.inside(mx, my, x, ry, w, 30) ? 1 : 0, 16f);
					Glass.fill(g, bx, ry + 5, bw, 20, 10, Anim.white(ra * (0.07f + 0.09f * hv)));
					Glass.stroke(g, bx, ry + 5, bw, 20, 10, Anim.white(ra * (0.14f + 0.2f * hv)));
					Ui.text(g, c, bx + bw / 2 - Ui.textWidth(c) / 2, ry + 10.25f, Anim.white(ra * (0.8f + 0.2f * hv)));
					if (live) hit(x, ry, w, 30, act.run);
					y += 36;
				}
				case Setting.Items it -> {
					y += 6 + picker(g, it, x, y, w, a, ra, row, mx, my, live);
				}
				case Setting.Particles pt -> {
					y += 6 + particles(g, pt, x, y, w, a, ra, row, mx, my, live);
				}
				case Setting.Text tx -> {
					float ry = y, fw = w * 0.56f, fx = x + w - fw - 8;
					rowBox(g, x, ry, w, 30, a, row);
					Ui.text(g, Type.body(s.name), x + 12, ry + 11, Anim.white(ra * 0.9f));
					if (editing == tx && input != null) {
						input.draw(g, fx, ry + 5, fw, 20, ra, true);
					} else {
						boolean hover = live && Ui.inside(mx, my, fx, ry + 5, fw, 20);
						Glass.fill(g, fx, ry + 5, fw, 20, 10, Anim.white(ra * (hover ? 0.07f : 0.05f)));
						Glass.stroke(g, fx, ry + 5, fw, 20, 10, Anim.white(ra * 0.12f));
						Ui.textClipped(g, tx.get().isEmpty() ? Type.small(tx.hint) : Type.SMALL.raw(tx.get()), fx + 12, ry + 11, fw - 24, Anim.white(ra * (tx.get().isEmpty() ? 0.38f : 0.95f)));
					}
					if (live) hit(x, ry, w, 30, () -> edit(tx));
					y += 36;
				}
				case Setting.Key kb -> {
					float ry = y;
					rowBox(g, x, ry, w, 30, a, row);
					Ui.text(g, Type.body(s.name), x + 12, ry + 11, Anim.white(ra * 0.9f));
					keyPill(g, kb.get(), bindingKey == kb, x + w - 12, ry + 7, ra);
					if (live) hit(x, ry, w, 30, () -> bindingKey = bindingKey == kb ? null : kb);
					y += 36;
				}
			}
			row++;
		}

		rowHitsTo = hits.size();
		if (!m.canToggle()) {
			maxPanelScroll = Math.max(0, y - startY + PAD - (panelBottom - panelTop));
			return;
		}

		// Keybind.
		float ry = y;
		rowBox(g, x, ry, w, 30, a, row);
		float ra = a * rowStagger(row);
		Ui.text(g, Type.body("Keybind"), x + 12, ry + 11, Anim.white(ra * 0.9f));
		boolean listening = binding == m;
		keyPill(g, m.key(), listening, x + w - 12, ry + 7, ra);
		if (live) hit(x, ry, w, 30, () -> binding = binding == m ? null : m);
		if (listening) {
			Ui.text(g, Type.small("Esc cancels, Backspace clears"), x + 12, ry + 36, Anim.white(ra * 0.35f));
		}
		rowHitsTo = hits.size();
		maxPanelScroll = Math.max(0, y + 36 + 14 - startY + PAD - (panelBottom - panelTop));
		if (panelScroll.target() > maxPanelScroll) panelScroll.to(maxPanelScroll);
	}

	/** A search field over a grid of items: the picked ones, or while you type all that fit. A click picks one or lets it go. */
	private float picker(GuiGraphicsExtractor g, Setting.Items it, float x, float y, float w, float a, float ra, int row, float mx, float my, boolean live) {
		float cell = 24, fw = w * 0.5f, fx = x + w - fw - 8;
		boolean typing = editing == it && input != null;
		String q = typing ? input.value() : "";
		int cols = (int) ((w - 20) / cell), most = cols * 4;
		List<Item> show = q.isBlank() ? it.items() : find(q, most);
		if (show.size() > most) show = show.subList(0, most);
		float h = 32 + Math.max(1, (show.size() + cols - 1) / cols) * cell + 8;
		rowBox(g, x, y, w, h, a, row);
		Component label = it.name;
		for (int i = 0; i < show.size(); i++) {
			Item item = show.get(i);
			float cx = x + 10 + i % cols * cell, cy = y + 32 + i / cols * cell;
			boolean on = it.has(item), hover = live && my >= panelTop && Ui.inside(mx, my, cx, cy, cell - 2, cell - 2);
			if (hover) label = item.getName(item.getDefaultInstance());
			float k = anim("item:" + it.id + BuiltInRegistries.ITEM.getId(item), on ? 1 : 0, 18f);
			Glass.fill(g, cx, cy, cell - 2, cell - 2, 6, Anim.white(ra * (0.04f + (hover ? 0.06f : 0) + 0.1f * k)));
			Glass.stroke(g, cx, cy, cell - 2, cell - 2, 6, Anim.white(ra * (0.08f + (hover ? 0.12f : 0) + 0.6f * k)));
			if (ra > 0.5f) {
				g.pose().pushMatrix();
				g.pose().translate(cx + 3, cy + 3);
				g.item(item.getDefaultInstance(), 0, 0);
				g.pose().popMatrix();
			}
			if (live) hit(cx, cy, cell - 2, cell - 2, () -> {
				it.toggle(item);
				if (typing) editing = it;
			});
		}
		if (show.isEmpty()) Ui.text(g, Type.small(q.isBlank() ? "Nothing picked yet. Type a name to find an item" : "No item has this name"), x + 12, y + 39, Anim.white(ra * 0.4f));
		Ui.textClipped(g, Type.body(label), x + 12, y + 11, w - fw - 28, Anim.white(ra * 0.9f));
		if (typing) {
			input.draw(g, fx, y + 5, fw, 20, ra, true);
		} else {
			boolean hover = live && Ui.inside(mx, my, fx, y + 5, fw, 20);
			Glass.fill(g, fx, y + 5, fw, 20, 10, Anim.white(ra * (hover ? 0.07f : 0.05f)));
			Glass.stroke(g, fx, y + 5, fw, 20, 10, Anim.white(ra * 0.12f));
			Ui.textClipped(g, Type.small(it.hint), fx + 12, y + 11, fw - 24, Anim.white(ra * 0.38f));
		}
		if (live) hit(fx, y + 2, fw, 26, () -> {
			if (!typing) {
				edit(it);
				input.setValue("");
			} else editing = it;
		});
		return h;
	}

	/** Every kind of particle with a switch of its own; what is off is dim. */
	private float particles(GuiGraphicsExtractor g, Setting.Particles it, float x, float y, float w, float a, float ra, int row, float mx, float my, boolean live) {
		boolean typing = editing == it && input != null;
		String q = typing ? input.value().strip().toLowerCase(Locale.ROOT) : "";
		List<ParticleType<?>> show = new ArrayList<>();
		for (ParticleType<?> p : PARTICLES) {
			if (particleName(p).toLowerCase(Locale.ROOT).contains(q)) show.add(p);
		}
		int cols = Math.max(1, (int) ((w - 20) / 118));
		float cell = (w - 20 + 4) / cols, high = 19, fw = w * 0.5f, fx = x + w - fw - 8;
		float h = 32 + Math.max(1, (show.size() + cols - 1) / cols) * high + 6;
		rowBox(g, x, y, w, h, a, row);
		Ui.text(g, Type.body(it.name), x + 12, y + 11, Anim.white(ra * 0.9f));
		for (int i = 0; i < show.size(); i++) {
			ParticleType<?> p = show.get(i);
			float cx = x + 10 + i % cols * cell, cy = y + 32 + i / cols * high;
			if (cy + high < panelTop || cy > panelBottom) continue;
			boolean on = !it.has(p), hover = live && my >= panelTop && Ui.inside(mx, my, cx, cy, cell - 4, high - 3);
			float k = anim("particle:" + particleName(p), on ? 1 : 0, 18f);
			Glass.fill(g, cx, cy, cell - 4, high - 3, 5, Anim.white(ra * (0.02f + (hover ? 0.05f : 0) + 0.05f * k)));
			Glass.fill(g, cx + 6, cy + 6, 4, 4, 2, Anim.white(ra * (0.15f + 0.8f * k)));
			Ui.textClipped(g, Type.SMALL.raw(particleName(p)), cx + 15, cy + 4.5f, cell - 24, Anim.white(ra * (0.35f + 0.55f * k)));
			if (live) hit(cx, cy, cell - 4, high - 3, () -> {
				it.toggle(p);
				if (typing) editing = it;
			});
		}
		if (show.isEmpty()) Ui.text(g, Type.small("No particle has this name"), x + 12, y + 37, Anim.white(ra * 0.4f));
		if (typing) input.draw(g, fx, y + 5, fw, 20, ra, true);
		else {
			boolean hover = live && Ui.inside(mx, my, fx, y + 5, fw, 20);
			Glass.fill(g, fx, y + 5, fw, 20, 10, Anim.white(ra * (hover ? 0.07f : 0.05f)));
			Glass.stroke(g, fx, y + 5, fw, 20, 10, Anim.white(ra * 0.12f));
			Ui.textClipped(g, Type.small(it.hint), fx + 12, y + 11, fw - 24, Anim.white(ra * 0.38f));
		}
		if (live) hit(fx, y + 2, fw, 26, () -> {
			if (!typing) {
				edit(it);
				input.setValue("");
			} else editing = it;
		});
		return h;
	}

	private static final List<ParticleType<?>> PARTICLES = BuiltInRegistries.PARTICLE_TYPE.stream().sorted(java.util.Comparator.comparing(ClickGui::particleName)).toList();

	private static String particleName(ParticleType<?> p) {
		String s = BuiltInRegistries.PARTICLE_TYPE.getKey(p).getPath().replace('_', ' ');
		return Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	private String found = "";
	private List<Item> matches = List.of();

	/** Names that start with it come first. */
	private List<Item> find(String query, int most) {
		String q = query.strip().toLowerCase(Locale.ROOT);
		if (q.equals(found)) return matches;
		found = q;
		return matches = BuiltInRegistries.ITEM.stream()
			.filter(i -> i != Items.AIR && (itemName(i).contains(q) || BuiltInRegistries.ITEM.getKey(i).getPath().contains(q.replace(' ', '_'))))
			.sorted(java.util.Comparator.comparing((Item i) -> !itemName(i).startsWith(q))).limit(most).toList();
	}

	private static String itemName(Item i) {
		return i.getName(i.getDefaultInstance()).getString().toLowerCase(Locale.ROOT);
	}

	/** A key's name in a pill that ends at rx; it breathes while waiting for a key. */
	private static void keyPill(GuiGraphicsExtractor g, int key, boolean listening, float rx, float y, float a) {
		Component c = Type.small(listening ? "Press a key" : keyName(key));
		float w = Ui.textWidth(c) + 16;
		float pulse = listening ? 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 160.0) : 1f;
		Glass.fill(g, rx - w, y, w, 16, 6, Anim.white(a * (listening ? 0.14f : 0.07f)));
		Ui.text(g, c, rx - w + 8, y + 3.25f, Anim.white(a * 0.85f * pulse));
	}

	static String keyName(int key) {
		return key == 0 ? "None" : InputConstants.Type.KEYBOARD.getOrCreate(key).getDisplayName().getString();
	}

	private void edit(Setting.Text t) {
		editing = t;
		input = new TextInput(t.hint, (char) 0, t.maxLength);
		input.setValue(t.get());
		input.setFocused(true);
	}

	/** Back arrow, name and description; drawn outside the grid's clip. */
	private void panelHeader(GuiGraphicsExtractor g, Module m, float a, float cx, float cw, float mx, float my) {
		boolean live = opened == m;
		float x = cx + PAD, w = cw - PAD * 2, hy = wy + 14;
		boolean backHover = live && Ui.inside(mx, my, x - 4, hy, 20, 24);
		float bh = anim("back", backHover ? 1f : 0f, 18f);
		Ui.text(g, Type.icon(ICON_BACK), x - 1 - 2 * bh, hy + 5, Anim.white(a * (0.5f + 0.5f * bh)));
		if (live) hit(x - 4, hy, 20, 24, this::closePanel);
		float room = w - 20;
		if (Codes.shares(m)) {
			Component c = Type.small(System.currentTimeMillis() - codeAt < 2000 ? "Copied" : "Copy code");
			float bw = Ui.textWidth(c) + 20, bx = x + w - bw, hv = anim("code", live && Ui.inside(mx, my, bx, hy + 1, bw, 20) ? 1f : 0f, 16f);
			Glass.fill(g, bx, hy + 1, bw, 20, 10, Anim.white(a * (0.05f + 0.08f * hv)));
			Glass.stroke(g, bx, hy + 1, bw, 20, 10, Anim.white(a * (0.1f + 0.2f * hv)));
			Ui.text(g, c, bx + 10, hy + 6.25f, Anim.white(a * (0.6f + 0.4f * hv)));
			if (live) hit(bx, hy + 1, bw, 20, () -> {
				minecraft.keyboardHandler.setClipboard(Codes.make(m));
				codeAt = System.currentTimeMillis();
			});
			room -= bw + 10;
		}
		Ui.text(g, Type.title(m.name), x + 16, hy + 2, Anim.white(a));
		Ui.textClipped(g, Type.small(m.description), x + 16, hy + 16, room, Anim.white(a * 0.55f));
	}

	private float rowStagger(int row) {
		return Anim.clamp01(panel.get() * 1.5f - row * 0.08f);
	}

	private void rowBox(GuiGraphicsExtractor g, float x, float y, float w, float h, float a, int row) {
		float ra = a * rowStagger(row);
		Glass.fill(g, x, y, w, h, 8, Anim.white(ra * 0.04f));
		Glass.stroke(g, x, y, w, h, 8, Anim.white(ra * 0.07f));
	}

	// ---- input ----

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (closing) return true;
		float k = Ui.k();
		float mx = (float) event.x() / k, my = (float) event.y() / k;
		if (card.open) {
			// A click outside closes the card.
			if (!card.click(mx, my)) card.open = false;
			return true;
		}
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (!Ui.inside(mx, my, h.x, h.y, h.w, h.h)) continue;
			// Settings rows scrolled out of the clip are hidden, so they can't be clicked.
			if (opened != null && i >= rowHitsFrom && i < rowHitsTo && (my < panelTop || my >= panelBottom)) continue;
			searchFocused = false;
			editing = null;
			if (h.slider != null) {
				dragging = h.slider;
				dragX = h.x + 4;
				dragW = h.w - 8;
				drag(mx);
			} else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && opened == null) {
				// Right-click a card to open its settings.
				Module m = moduleAt(mx, my);
				if (m != null && !keybinds()) openPanel(m);
			} else if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
				h.click.run();
			}
			return true;
		}
		searchFocused = false;
		// A click outside the window closes the menu.
		if (!Ui.inside(mx, my, wx, wy, ww, wh) && binding == null && bindingKey == null && editing == null) onClose();
		editing = null;
		return true;
	}

	private @Nullable Module moduleAt(float mx, float my) {
		float cx = wx + SIDE, cw = ww - SIDE;
		float colW = (cw - PAD * 2 - GAP) / 2f;
		float top = wy + HEADER;
		if (my < top || my >= wy + wh) return null;
		List<Module> list = visible();
		for (int i = 0; i < list.size(); i++) {
			float x = cx + PAD + (i % 2) * (colW + GAP);
			float y = top + PAD + (i / 2) * (CARD_H + GAP) - scroll.get();
			if (Ui.inside(mx, my, x, y, colW, CARD_H)) return list.get(i);
		}
		return null;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (card.drag(dx, dy)) return true;
		if (dragging != null) drag((float) event.x() / Ui.k());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (card.release()) return true;
		dragging = null;
		return true;
	}

	private void drag(float mx) {
		if (dragging == null) return;
		float f = Anim.clamp01((mx - dragX) / dragW);
		dragging.set(dragging.min + f * (dragging.max - dragging.min));
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (opened == null) scroll.to(Math.max(0, Math.min(maxScroll, scroll.target() - (float) scrollY * 32)));
		else panelScroll.to(Math.max(0, Math.min(maxPanelScroll, panelScroll.target() - (float) scrollY * 32)));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (editing != null && input != null) {
			if (editing instanceof Setting.Items || editing instanceof Setting.Particles) {
				// What is typed here is a search, not the value.
				if (key == InputConstants.KEY_ESCAPE) editing = null;
				else if (editing instanceof Setting.Items it && key == InputConstants.KEY_RETURN && !input.value().isBlank() && !find(input.value(), 60).isEmpty()) it.toggle(matches.getFirst());
				else input.keyPressed(event);
				return true;
			}
			if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_RETURN) editing = null;
			else if (input.keyPressed(event)) editing.set(input.value());
			return true;
		}
		if (bindingKey != null) {
			if (key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE) bindingKey.set(0);
			else if (key != InputConstants.KEY_ESCAPE) bindingKey.set(key);
			bindingKey = null;
			return true;
		}
		if (binding != null) {
			if (key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE) binding.setKey(0);
			else if (key != InputConstants.KEY_ESCAPE) binding.setKey(key);
			binding = null;
			return true;
		}
		if (key == InputConstants.KEY_ESCAPE) {
			if (card.open) card.open = false;
			else if (opened != null && direct) onClose();
			else if (opened != null) closePanel();
			else if (!query.isEmpty()) setQuery("");
			else if (searchFocused) searchFocused = false;
			else onClose();
			return true;
		}
		if (key == InputConstants.KEY_BACKSPACE && opened == null && !query.isEmpty()) {
			setQuery(query.substring(0, query.offsetByCodePoints(query.length(), -1)));
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (editing != null && input != null) {
			if (input.charTyped(event) && !(editing instanceof Setting.Items || editing instanceof Setting.Particles)) editing.set(input.value());
			return true;
		}
		// Typing anywhere searches.
		if (binding != null || opened != null || !event.isAllowedChatCharacter() || query.length() >= 32) return false;
		setQuery(query + event.codepointAsString());
		return true;
	}

	private void setQuery(String q) {
		if (q.isEmpty() != query.isEmpty()) content.snap(0).to(1f);
		query = q;
		scroll.snap(0);
	}

	@Override
	public void onClose() {
		if (closing) return;
		closing = true;
		open.to(0f);
		Config.saveIfDirty();
	}

	@Override
	protected void init() {
		// SDL only sends typed characters while text input is on; the menu has no text box to switch it on.
		minecraft.textInputManager().startTextInput(this);
	}

	@Override
	public void removed() {
		minecraft.textInputManager().stopTextInput(this);
		Config.saveIfDirty();
	}

	private static int lerp(int from, int to, float t) {
		int r = Math.round(((from >> 16) & 255) + (((to >> 16) & 255) - ((from >> 16) & 255)) * t);
		int gr = Math.round(((from >> 8) & 255) + (((to >> 8) & 255) - ((from >> 8) & 255)) * t);
		int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
		return r << 16 | gr << 8 | b;
	}
}
