package dev.nyxclient.screen.menu;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.Nyx;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Lang;
import dev.nyxclient.ui.Palette;
import dev.nyxclient.ui.Sky;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** The first start: language, what you play, the look and the keys, one step after another. */
public final class NyxGuideScreen extends NyxMenu {
	private static final int STEPS = 5;
	private static final float W = 480;

	/** What a card switches on. */
	private record Style(char icon, String name, String about, List<String> modules) {
	}

	private static final List<Style> STYLES = List.of(
		new Style('\ue2b4', "PvP", "Keys, clicks, reach and target; totem, shield and fire sit lower", List.of("keystrokes", "cps", "fps", "ping", "combat", "target", "low_totem", "low_shield", "low_fire", "toggle_sprint")),
		new Style('\ue0e8', "Survival", "Minimap, compass, armor and warnings before something breaks", List.of("coordinates", "minimap", "compass", "armor", "held_item", "warnings", "low_health")),
		new Style('\ue1a5', "Recording", "Your name and coordinates stay hidden, screenshots come without the HUD", List.of("name_hide", "coordinate_spoofer", "screenshot_tools")),
		new Style('\ue1b4', "More FPS", "Less detail and less work for the computer", List.of("performance", "potato")));

	private int step;
	private final Anim pos = new Anim(9f, 0f, Anim.Kind.OPEN), arrive = new Anim(6f, 0f, Anim.Kind.OPEN).to(1f);
	private final Set<Style> picked = new HashSet<>();
	/** What this screen switched on, so changing your mind leaves no traces. */
	private final Set<Module> mine = new HashSet<>();
	private int binding = -1;
	private boolean live;

	public NyxGuideScreen() {
		super(Component.literal("Nyx"));
	}

	/** Not yet gone through on this computer. */
	public static boolean due() {
		return !Modules.INTERFACE.guided.get();
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	private void show(int to) {
		binding = -1;
		if (to < 0) return;
		if (to >= STEPS) {
			done();
			return;
		}
		step = to;
		pos.to(to);
		arrive.snap(0).to(1);
	}

	private void done() {
		Modules.INTERFACE.guided.set(true);
		go(() -> minecraft.level != null ? null : new NyxTitleScreen());
	}

	@Override
	protected void content(GuiGraphicsExtractor g, float t) {
		float w = Ui.width(), h = Ui.height(), p = pos.get(), top = Math.max(64, h / 2 - 190);
		Text.draw(g, Face.DISPLAY_BOLD, 15, "NYX", 32, 26, Anim.white(t * 0.9f), 0.3f);
		if (step < STEPS - 1) {
			Component skip = Type.small("Skip");
			float sw = Ui.textWidth(skip) + 28, sx = w - 32 - sw;
			float hv = anim("skip", hover(sx, 22, sw, 24));
			Glass.fill(g, sx, 22, sw, 24, 12, Anim.white(t * (0.05f + 0.07f * hv)));
			Glass.stroke(g, sx, 22, sw, 24, 12, Anim.white(t * (0.12f + 0.16f * hv)));
			Ui.text(g, skip, sx + 14, 30, Anim.white(t * (0.6f + 0.4f * hv)));
			hit(sx, 22, sw, 24, this::done);
		}
		for (int i = 0; i < STEPS; i++) {
			float away = i - p, a = Anim.clamp01(1 - Math.abs(away) * 1.6f);
			if (a <= 0.004f) continue;
			live = i == step;
			int before = hits.size();
			float realX = mx;
			if (!live) mx = -1e4f;
			g.pose().pushMatrix();
			g.pose().translate(away * 150, 0);
			step(g, i, w / 2, top, t * a * a);
			g.pose().popMatrix();
			mx = realX;
			// The mouse only reaches the step that is staying.
			if (!live) while (hits.size() > before) hits.removeLast();
		}
		footer(g, w, Math.min(h - 62, top + 372), p, t);
	}

	private void step(GuiGraphicsExtractor g, int i, float cx, float y, float t) {
		switch (i) {
			case 0 -> {
				heading(g, "Welcome", "Which language should Nyx speak?", cx, y, t);
				languages(g, cx, y + 92, t);
			}
			case 1 -> {
				heading(g, "What do you play?", "Pick as many as you like. Every single thing can be changed later", cx, y, t);
				styles(g, cx, y + 92, t);
			}
			case 2 -> {
				heading(g, "How should it look?", "You see every choice right away", cx, y, t);
				look(g, cx, y + 92, t);
			}
			case 3 -> {
				heading(g, "Your keys", "Click one to change it", cx, y, t);
				keys(g, cx, y + 92, t);
			}
			default -> ready(g, cx, y, t);
		}
	}

	private void heading(GuiGraphicsExtractor g, String title, String about, float cx, float y, float t) {
		String s = Lang.tr(title);
		Text.draw(g, Face.DISPLAY_BOLD, 34, s, cx - Text.width(Face.DISPLAY_BOLD, 34, s, 0) / 2, y, Anim.white(t), 0);
		String b = Lang.tr(about);
		Text.draw(g, Face.MEDIUM, 9.5f, b, cx - Text.width(Face.MEDIUM, 9.5f, b, 0) / 2, y + 50, Anim.white(t * 0.55f), 0);
	}

	/** One after another when a step comes in. */
	private float turn(int i, float t) {
		return live ? t * Anim.clamp01(arrive.get() * 1.8f - i * 0.12f) : t;
	}

	/** A row or card that lights up while it is chosen. */
	private float box(GuiGraphicsExtractor g, String key, float x, float y, float w, float h, boolean on, float t, Runnable run) {
		float hv = anim(key + ":hover", hover(x, y, w, h)), k = anim(key + ":on", on, 12f);
		if (k > 0.01f) Glass.glow(g, x, y + 2, w, h, 11, 14, Anim.white(t * 0.05f * k));
		Glass.fill(g, x, y, w, h, 11, Anim.white(t * (0.05f + 0.04f * hv + 0.07f * k)));
		Glass.stroke(g, x, y, w, h, 11, Anim.white(t * (0.11f + 0.12f * hv + 0.55f * k)));
		hit(x, y, w, h, run);
		return k;
	}

	private static void tick(GuiGraphicsExtractor g, float x, float y, float k, float t) {
		Glass.stroke(g, x - 7, y - 7, 14, 14, 7, Anim.white(t * 0.25f * (1 - k)));
		if (k < 0.01f) return;
		float s = 14 * (0.6f + 0.4f * k);
		Glass.fill(g, x - s / 2, y - s / 2, s, s, s / 2, Palette.accent(t * k));
		Text.icon(g, ICON_CHECK, 9 * k, x, y, Anim.alpha(t * k) << 24 | 0x0B0B0E);
	}

	private void languages(GuiGraphicsExtractor g, float cx, float y, float t) {
		List<String> all = Modules.INTERFACE.language.options;
		float w = 300, x = cx - w / 2;
		for (int i = 1; i < all.size(); i++) {
			String name = all.get(i);
			float a = turn(i - 1, t), ry = y + (i - 1) * 46;
			float k = box(g, "language:" + name, x, ry, w, 38, Lang.current().equals(name), a, () -> Modules.INTERFACE.language.set(name));
			Text.draw(g, Face.DISPLAY_MEDIUM, 14, name, x + 18 + 3 * k, ry + 10, Anim.white(a * (0.75f + 0.25f * k)), 0);
			tick(g, x + w - 22, ry + 19, k, a);
		}
	}

	private void styles(GuiGraphicsExtractor g, float cx, float y, float t) {
		float w = (W - 12) / 2, h = 104;
		for (int i = 0; i < STYLES.size(); i++) {
			Style s = STYLES.get(i);
			float x = cx - W / 2 + i % 2 * (w + 12), ry = y + i / 2 * (h + 12), a = turn(i, t);
			float k = box(g, s.name, x, ry, w, h, picked.contains(s), a, () -> pick(s));
			Text.icon(g, s.icon, 18, x + 24, ry + 25, Anim.white(a * (0.65f + 0.35f * k)));
			tick(g, x + w - 22, ry + 24, k, a);
			Text.draw(g, Face.DISPLAY_SEMIBOLD, 14, Lang.tr(s.name), x + 16, ry + 43, Anim.white(a), 0);
			wrapped(g, Lang.tr(s.about), x + 16, ry + 64, w - 32, a * 0.55f);
		}
	}

	/** Small text over as many lines as it needs. */
	private static void wrapped(GuiGraphicsExtractor g, String text, float x, float y, float w, float a) {
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			if (!line.isEmpty() && Text.width(Face.MEDIUM, 8, line + " " + word, 0) > w) {
				Text.draw(g, Face.MEDIUM, 8, line.toString(), x, y, Anim.white(a), 0);
				y += 12;
				line.setLength(0);
			}
			if (!line.isEmpty()) line.append(' ');
			line.append(word);
		}
		Text.draw(g, Face.MEDIUM, 8, line.toString(), x, y, Anim.white(a), 0);
	}

	private void pick(Style s) {
		if (!picked.remove(s)) picked.add(s);
		Set<String> want = new HashSet<>();
		for (Style p : picked) want.addAll(p.modules);
		for (Module m : Modules.all()) {
			if (want.contains(m.id) && !m.enabled()) {
				m.setEnabled(true);
				mine.add(m);
			} else if (!want.contains(m.id) && mine.remove(m)) m.setEnabled(false);
		}
		if (want.contains("screenshot_tools")) Modules.SHOT_HIDE.set(true);
	}

	private void look(GuiGraphicsExtractor g, float cx, float y, float t) {
		float x = cx - W / 2;
		Setting.Choice back = Modules.INTERFACE.background;
		List<String> skies = List.of("Night sky", "Panorama", "Black");
		float w = (W - 24) / 3, a = turn(0, t);
		Ui.text(g, Type.body(back.name), x + 2, y, Anim.white(a * 0.7f));
		for (int i = 0; i < skies.size(); i++) {
			String s = skies.get(i);
			float bx = x + i * (w + 12), k = box(g, "sky:" + s, bx, y + 16, w, 44, back.get().equals(s), a, () -> back.set(s));
			Ui.text(g, Type.body(s), bx + 16, y + 33, Anim.white(a * (0.7f + 0.3f * k)));
			tick(g, bx + w - 20, y + 38, k, a);
		}

		Setting.Choice accent = Modules.INTERFACE.accent;
		float b = turn(1, t), y2 = y + 82, gap = W / accent.options.size();
		Ui.text(g, Type.body(accent.name), x + 2, y2, Anim.white(b * 0.7f));
		for (int i = 0; i < accent.options.size(); i++) {
			String s = accent.options.get(i);
			float mid = x + gap * (i + 0.5f), my2 = y2 + 34, hv = anim("accent:" + s, hover(mid - 15, my2 - 15, 30, 30)), k = anim("accent:on:" + s, accent.get().equals(s), 14f);
			float r = 9 + 1.5f * hv + 1.5f * k;
			Glass.fill(g, mid - r, my2 - r, r * 2, r * 2, r, Palette.argb(s, b));
			if (k > 0.01f) Glass.ring(g, mid, my2, r + 4 * k, 1.2f, Anim.white(b * 0.9f * k));
			hit(mid - 15, my2 - 15, 30, 30, () -> accent.set(s));
		}

		float c = turn(2, t), y3 = y2 + 70;
		row(g, "Blur behind panels", x, y3, Modules.INTERFACE.blur.get(), c, () -> Modules.INTERFACE.blur.set(!Modules.INTERFACE.blur.get()));
		row(g, "Nyx's font everywhere in the game", x, y3 + 42, Modules.FONT.enabled(), turn(3, t), Modules.FONT::toggle);
	}

	private void row(GuiGraphicsExtractor g, String label, float x, float y, boolean on, float t, Runnable run) {
		float k = box(g, label, x, y, W, 34, on, t, run);
		Ui.text(g, Type.body(label), x + 16, y + 12.5f, Anim.white(t * (0.7f + 0.3f * k)));
		tick(g, x + W - 22, y + 17, k, t);
	}

	private void keys(GuiGraphicsExtractor g, float cx, float y, float t) {
		String[] names = {"Open the Nyx menu", "Move and arrange the HUD", "Zoom", "Look around without turning"};
		float x = cx - W / 2;
		for (int i = 0; i < names.length; i++) {
			int n = i;
			float a = turn(i, t), ry = y + i * 52, k = box(g, names[i], x, ry, W, 42, binding == i, a, () -> binding = binding == n ? -1 : n);
			Ui.text(g, Type.body(names[i]), x + 18, ry + 16.5f, Anim.white(a * (0.8f + 0.2f * k)));
			Component key = Type.small(binding == i ? "Press a key" : keyName(key(i)));
			float kw = Math.max(40, Ui.textWidth(key) + 22), kx = x + W - 12 - kw;
			float beat = binding == i ? 0.65f + 0.35f * (float) Math.sin(Sky.seconds() * 6) : 1;
			Glass.fill(g, kx, ry + 10, kw, 22, 7, Anim.white(a * 0.1f));
			Glass.stroke(g, kx, ry + 10, kw, 22, 7, Anim.white(a * 0.2f));
			Ui.text(g, key, kx + kw / 2 - Ui.textWidth(key) / 2, ry + 17, Anim.white(a * beat));
		}
		if (binding >= 0) {
			Component c = Type.small("Esc cancels, Backspace clears");
			Ui.text(g, c, cx - Ui.textWidth(c) / 2, y + names.length * 52 + 4, Anim.white(t * 0.45f));
		}
	}

	private static int key(int i) {
		return switch (i) {
			case 0 -> Nyx.key(Nyx.OPEN_MENU);
			case 1 -> Nyx.key(Nyx.EDIT_HUD);
			case 2 -> Modules.ZOOM.key();
			default -> Modules.FREELOOK.key();
		};
	}

	private static String keyName(int key) {
		return key <= 0 ? "None" : InputConstants.Type.KEYBOARD.getOrCreate(key).getDisplayName().getString();
	}

	private void bind(int i, int key) {
		if (i == 2) Modules.ZOOM.setKey(key);
		else if (i == 3) {
			Modules.FREELOOK.setKey(key);
			Modules.FREELOOK.setEnabled(key != 0);
		} else {
			// Without a key there would be no way back into the menu.
			if (key == 0 && i == 0) return;
			(i == 0 ? Nyx.OPEN_MENU : Nyx.EDIT_HUD).setKey(key == 0 ? InputConstants.UNKNOWN : InputConstants.Type.KEYBOARD.getOrCreate(key));
			KeyMapping.resetMapping();
			minecraft.options.save();
		}
	}

	private void ready(GuiGraphicsExtractor g, float cx, float y, float t) {
		float a = turn(0, t), grow = live ? arrive.get() : 1, r = 30 * (0.7f + 0.3f * grow), my2 = y + 96;
		Glass.glow(g, cx - r, my2 - r, r * 2, r * 2, r, 34, Anim.white(a * (0.09f + 0.03f * (float) Math.sin(Sky.seconds() * 1.8f))));
		Glass.fill(g, cx - r, my2 - r, r * 2, r * 2, r, Palette.accent(a));
		Text.icon(g, ICON_CHECK, 30 * grow, cx, my2, Anim.alpha(a) << 24 | 0x0B0B0E);
		g.pose().pushMatrix();
		g.pose().translate(0, 150 + 8 * (1 - turn(1, 1)));
		heading(g, "All set", "", cx, y, turn(1, t));
		String s = Lang.tr("%s opens Nyx at any time, in the game and on the title screen", keyName(key(0)));
		Text.draw(g, Face.MEDIUM, 9.5f, s, cx - Text.width(Face.MEDIUM, 9.5f, s, 0) / 2, y + 50, Anim.white(turn(2, t) * 0.6f), 0);
		g.pose().popMatrix();
	}

	private void footer(GuiGraphicsExtractor g, float w, float y, float p, float t) {
		float cx = w / 2, bw = 120, bh = 34, back = anim("back:shown", step > 0, 10f);
		if (back > 0.01f) button(g, "back", cx - W / 2, y, bw, bh, ICON_ARROW_LEFT, "Back", false, t * back, () -> show(step - 1));
		String next = step == STEPS - 1 ? "Start" : "Next";
		button(g, "next", cx + W / 2 - bw, y, bw, bh, step == STEPS - 1 ? ICON_CHECK : ICON_ARROW_RIGHT, next, true, t, () -> show(step + 1));
		// The bright one stretches from dot to dot.
		float gap = 16, x0 = cx - (STEPS - 1) * gap / 2;
		for (int i = 0; i < STEPS; i++) {
			int n = i;
			Glass.fill(g, x0 + i * gap - 2.5f, y + bh / 2 - 2.5f, 5, 5, 2.5f, Anim.white(t * 0.22f));
			hit(x0 + i * gap - 8, y + bh / 2 - 8, 16, 16, () -> show(n));
		}
		float stretch = 12 * Anim.clamp01(Math.abs(step - p)), len = 13 + stretch;
		Glass.fill(g, x0 + p * gap - len / 2, y + bh / 2 - 2.5f, len, 5, 2.5f, Palette.accent(t));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (binding >= 0) {
			if (key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE) bind(binding, 0);
			else if (key != InputConstants.KEY_ESCAPE) bind(binding, key);
			binding = -1;
			return true;
		}
		if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_RIGHT) show(step + 1);
		else if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_BACKSPACE) show(step - 1);
		return true;
	}

}
