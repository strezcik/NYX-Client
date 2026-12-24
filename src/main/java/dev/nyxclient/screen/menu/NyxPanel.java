package dev.nyxclient.screen.menu;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Palette;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Text;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.ResolvableProfile;
import org.jspecify.annotations.Nullable;

/** What the screens about other players share: cards, switches, rows with a face, and lists that scroll. */
abstract class NyxPanel extends NyxMenu {
	protected static final char ICON_USERS = '\ue1a4', ICON_USER_PLUS = '\ue1a2', ICON_USER_X = '\ue1a3', ICON_BAN = '\ue051', ICON_COPY = '\ue09e',
		ICON_DOOR = '\ue3d6', ICON_KEY = '\ue0fd', ICON_SETTINGS = '\ue154', ICON_MINUS = '\ue11c';
	protected static final float ROW = 44;
	/** One per player for good: a new one asks Mojang for the skin again every time. */
	private static final Map<UUID, ResolvableProfile> FACES = new HashMap<>();

	protected final @Nullable Screen parent;
	private final Map<String, Anim> scrolls = new HashMap<>();
	private final Map<String, float[]> areas = new HashMap<>();
	private @Nullable String copied;
	private long copiedAt;

	/** A round button at the end of a row; its name appears when the mouse is on it. */
	protected record Tool(char icon, String label, Runnable run) {
	}

	protected interface Row {
		void draw(int i, float y, float t);
	}

	protected NyxPanel(String title, @Nullable Screen parent) {
		super(Component.literal(title));
		this.parent = parent;
	}

	protected void back() {
		go(() -> parent);
	}

	protected void card(GuiGraphicsExtractor g, float x, float y, float w, float h, float t) {
		Glass.fill(g, x, y, w, h, 16, Anim.alpha(t * 0.6f) << 24 | 0x0C0C0F);
		Glass.fill(g, x, y, w, h, 16, Anim.white(t * 0.03f));
		Glass.stroke(g, x, y, w, h, 16, Anim.white(t * 0.14f));
	}

	/** A line with a switch, 30 high, or 38 with an explanation. */
	protected float option(GuiGraphicsExtractor g, String label, @Nullable String about, float x, float y, float w, boolean on, float t, Runnable run) {
		float h = about == null ? 30 : 38, hv = anim(label + ":hover", hover(x, y, w, h)), k = anim(label + ":on", on, 14f);
		if (hv > 0.01f) Glass.fill(g, x, y, w, h, 9, Anim.white(t * 0.05f * hv));
		Ui.textClipped(g, Type.body(label), x + 12, about == null ? y + 9.5f : y + 8, w - 64, Anim.white(t * (0.75f + 0.25f * k)));
		if (about != null) Ui.textClipped(g, Type.small(about), x + 12, y + 21, w - 64, Anim.white(t * 0.45f));
		float sx = x + w - 40, sy = y + h / 2 - 8;
		Glass.fill(g, sx, sy, 28, 16, 8, Anim.white(t * (0.1f + 0.02f * hv)));
		if (k > 0.01f) Glass.fill(g, sx, sy, 28, 16, 8, Palette.accent(t * k));
		Glass.fill(g, sx + 3 + 12 * k, sy + 3, 10, 10, 5, k > 0.5f ? Anim.alpha(t) << 24 | 0x0B0B0E : Anim.white(t * 0.85f));
		hit(x, y, w, h, run);
		return h;
	}

	/** Minus, number, plus. */
	protected void counter(GuiGraphicsExtractor g, String label, String value, float x, float y, float w, float t, Runnable less, Runnable more) {
		Ui.text(g, Type.body(label), x + 12, y + 9.5f, Anim.white(t * 0.9f));
		round(g, label + "-", x + w - 88, y + 4, 22, ICON_MINUS, t, less);
		Component v = Type.BODY.raw(value);
		Ui.text(g, v, x + w - 50 - Ui.textWidth(v) / 2, y + 9.5f, Anim.white(t));
		round(g, label + "+", x + w - 34, y + 4, 22, ICON_PLUS, t, more);
	}

	protected float round(GuiGraphicsExtractor g, String key, float x, float y, float s, char icon, float t, Runnable run) {
		float hv = anim(key, hover(x, y, s, s));
		Glass.fill(g, x, y, s, s, s / 2, Anim.white(t * (0.06f + 0.1f * hv)));
		Glass.stroke(g, x, y, s, s, s / 2, Anim.white(t * (0.13f + 0.15f * hv)));
		Text.icon(g, icon, s * 0.48f, x + s / 2, y + s / 2, Anim.white(t * (0.7f + 0.3f * hv)));
		hit(x, y, s, s, run);
		return hv;
	}

	protected static void face(GuiGraphicsExtractor g, UUID id, float x, float y, float s, float t) {
		Glass.fill(g, x - 1.5f, y - 1.5f, s + 3, s + 3, s * 0.2f, Anim.white(t * 0.12f));
		if (t < 0.5f) return;
		PlayerFaceExtractor.extractRenderState(g, FACES.computeIfAbsent(id, ResolvableProfile::createUnresolved), Math.round(x), Math.round(y), Math.round(s));
	}

	/** Face, name and a line below, with round buttons on the right. */
	protected void person(GuiGraphicsExtractor g, UUID id, String name, String about, float bright, float x, float y, float w, boolean picked, float t, @Nullable Runnable click, List<Tool> tools) {
		float h = ROW - 4;
		boolean on = (click != null || !tools.isEmpty()) && hover(x, y, w, h);
		float hv = anim(List.of("person", id), on), k = anim(List.of("picked", id), picked);
		if (hv + k > 0.01f) Glass.fill(g, x, y, w, h, 11, Anim.white(t * (0.05f * hv + 0.07f * k)));
		if (click != null) hit(x, y, w, h, click);
		face(g, id, x + 10, y + 8, 24, t);
		float right = x + w - 8, tip = 0;
		String said = "";
		for (int i = tools.size() - 1; i >= 0; i--) {
			Tool b = tools.get(i);
			right -= 26;
			float over = round(g, id + b.label, right, y + 8, 24, b.icon, t, b.run);
			if (over > tip) {
				tip = over;
				said = b.label;
			}
		}
		float room = right - x - 50;
		Ui.textClipped(g, Type.BODY.raw(name), x + 44, y + 9, room, Anim.white(t * (0.6f + 0.4f * bright)));
		// The line below makes room for what the button under the mouse does.
		Ui.textClipped(g, tip > 0.5f ? Type.small(said) : Type.SMALL.raw(about), x + 44, y + 22, room, Anim.white(t * (tip > 0.5f ? 0.8f : 0.45f)));
	}

	protected void list(GuiGraphicsExtractor g, String key, float x, float y, float w, float h, float row, int count, float t, Row each) {
		Anim scroll = scrolls.computeIfAbsent(key, k -> new Anim(16f, 0f, Anim.Kind.SCROLL));
		float most = Math.max(0, count * row - h);
		areas.put(key, new float[] {x, y, w, h, most});
		if (scroll.target() > most) scroll.to(most);
		float at = scroll.get(), realX = mx;
		if (!Ui.inside(mx, my, x, y, w, h)) mx = -1e4f;
		int before = hits.size();
		// In a list's own corner, whatever the menu's entrance is doing around it.
		g.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + w), (int) Math.ceil(y + h));
		for (int i = 0; i < count; i++) {
			float ry = y + i * row - at;
			if (ry > y - row && ry < y + h) each.draw(i, ry, t);
		}
		g.disableScissor();
		mx = realX;
		for (int i = hits.size() - 1; i >= before; i--) {
			Hit a = hits.get(i);
			float top = Math.max(a.y(), y), end = Math.min(a.y() + a.h(), y + h);
			if (end <= top) hits.remove(i);
			else hits.set(i, new Hit(a.x(), top, a.w(), end - top, a.click(), a.rightToo()));
		}
		if (most > 0) {
			float bar = Math.max(20, h * h / (count * row));
			Glass.fill(g, x + w + 3, y + (h - bar) * at / most, 2.5f, bar, 1.25f, Anim.white(t * 0.2f));
		}
	}

	/** Copies and says so on the button for a moment. */
	protected void copy(String key, String text) {
		minecraft.keyboardHandler.setClipboard(text);
		copied = key;
		copiedAt = System.currentTimeMillis();
	}

	protected boolean copied(String key) {
		return key.equals(copied) && System.currentTimeMillis() - copiedAt < 1500;
	}

	/** A circle that is being drawn while something takes its time. */
	protected static void busy(GuiGraphicsExtractor g, float cx, float cy, float t) {
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4;
			float lit = 1 - Math.floorMod((int) (dev.nyxclient.ui.Sky.seconds() * 10) - i, 8) / 8f;
			Glass.fill(g, cx + (float) Math.cos(a) * 5 - 1, cy + (float) Math.sin(a) * 5 - 1, 2, 2, 1, Anim.white(t * (0.12f + 0.7f * lit)));
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		for (var e : areas.entrySet()) {
			float[] a = e.getValue();
			if (!Ui.inside(mx, my, a[0], a[1], a[2], a[3])) continue;
			Anim s = scrolls.get(e.getKey());
			s.to(Math.clamp(s.target() - (float) scrollY * 36, 0, a[4]));
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_ESCAPE) {
			back();
			return true;
		}
		return super.keyPressed(event);
	}
}
