package dev.nyxclient.screen;

import dev.nyxclient.ui.Lang;
import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.module.Config;
import dev.nyxclient.module.HudModule;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.HudLayer;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Move HUD elements: drag to place (snapping to the screen edges, its centre and other
 * elements), scroll to resize, right-click for the element's settings.
 */
public final class HudEditor extends Screen {
	private static final float SNAP = 5, MARGIN = 4;
	private final Anim open = new Anim(12f, 0f, Anim.Kind.OPEN).to(1f);
	private final Map<HudModule, Anim> hovers = new HashMap<>();
	private final @Nullable Screen back;
	private @Nullable HudModule dragging;
	private float grabX, grabY;
	/** Guide lines shown while an element is snapped: x positions, then y positions. */
	private final List<Float> guideX = new ArrayList<>(), guideY = new ArrayList<>();

	public HudEditor(@Nullable Screen back) {
		super(Component.literal("HUD editor"));
		this.back = back;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static List<HudModule> elements() {
		List<HudModule> list = new ArrayList<>();
		for (Module m : Modules.all()) {
			if (m instanceof HudModule h && h.enabled()) list.add(h);
		}
		return list;
	}

	private static float[] rect(HudModule h) {
		float sw = Ui.width(), sh = Ui.height(), s = h.scale.get();
		float w = h.width() * s, hh = h.height() * s;
		return new float[] {HudLayer.clamp(h.x.get() * sw, sw - w), HudLayer.clamp(h.y.get() * sh, sh - hh), w, hh};
	}

	private @Nullable HudModule at(float mx, float my) {
		List<HudModule> list = elements();
		for (int i = list.size() - 1; i >= 0; i--) {
			float[] r = rect(list.get(i));
			if (Ui.inside(mx, my, r[0], r[1], r[2], r[3])) return list.get(i);
		}
		return null;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		float t = open.get(), k = Ui.k(), mx = mouseX / k, my = mouseY / k;
		float sw = Ui.width(), sh = Ui.height();
		Ui.push(g);
		Glass.fill(g, 0, 0, sw, sh, 0, Anim.alpha(t * 0.3f) << 24);
		// Faint centre lines help line things up even before snapping.
		Glass.fill(g, sw / 2f - 0.25f, 0, 0.5f, sh, 0, Anim.white(t * 0.05f));
		Glass.fill(g, 0, sh / 2f - 0.25f, sw, 0.5f, 0, Anim.white(t * 0.05f));
		for (float gx : guideX) Glass.fill(g, gx - 0.25f, 0, 0.5f, sh, 0, Anim.white(t * 0.5f));
		for (float gy : guideY) Glass.fill(g, 0, gy - 0.25f, sw, 0.5f, 0, Anim.white(t * 0.5f));

		HudModule over = dragging != null ? dragging : at(mx, my);
		for (HudModule h : elements()) {
			float[] r = rect(h);
			float hv = hovers.computeIfAbsent(h, x -> new Anim(16f, 0f, Anim.Kind.HOVER)).to(h == over ? 1f : 0f).get();
			Glass.fill(g, r[0] - 3, r[1] - 3, r[2] + 6, r[3] + 6, 8, Anim.white(t * 0.04f * hv));
			Glass.stroke(g, r[0] - 3, r[1] - 3, r[2] + 6, r[3] + 6, 8, Anim.white(t * (0.32f + 0.5f * hv)));
			HudLayer.place(g, h, sw, sh);
			h.draw(g, true);
			g.pose().popMatrix();
			if (hv > 0.01f) {
				Component name = Type.small(Lang.tr(h.name.getString()) + "  " + Math.round(h.scale.get() * 100) + "%");
				float ty = r[1] > 14 ? r[1] - 13 : r[1] + r[3] + 5;
				Ui.text(g, name, r[0], ty, Anim.white(t * 0.85f * hv));
			}
		}

		// Help bar.
		String help = elements().isEmpty()
			? "Turn on HUD elements in the Nyx menu first"
			: "Drag to move   ·   Scroll to resize   ·   Right-click for settings   ·   Esc when done";
		Component hc = Type.small(help);
		float hw = Ui.textWidth(hc) + 28, hx = sw / 2f - hw / 2f, hy = sh - 46 + (1f - t) * 10;
		Glass.fill(g, hx, hy, hw, 22, 11, Anim.alpha(t * 0.8f) << 24 | 0x0B0B0E);
		Glass.stroke(g, hx, hy, hw, 22, 11, Anim.white(t * 0.15f));
		Ui.text(g, hc, hx + 14, hy + 7.5f, Anim.white(t * 0.75f));
		g.pose().popMatrix();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		float k = Ui.k(), mx = (float) event.x() / k, my = (float) event.y() / k;
		HudModule h = at(mx, my);
		if (h == null) return true;
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			minecraft.gui.setScreen(new ClickGui(this).show(h));
			return true;
		}
		float[] r = rect(h);
		dragging = h;
		grabX = mx - r[0];
		grabY = my - r[1];
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging == null) return true;
		float k = Ui.k(), mx = (float) event.x() / k, my = (float) event.y() / k;
		float sw = Ui.width(), sh = Ui.height();
		float[] r = rect(dragging);
		float x = mx - grabX, y = my - grabY, w = r[2], h = r[3];
		guideX.clear();
		guideY.clear();
		// Candidate lines: screen edges (with a margin), the centre, and every other element's edges and centre.
		List<Float> xs = new ArrayList<>(List.of(MARGIN, sw / 2f, sw - MARGIN)), ys = new ArrayList<>(List.of(MARGIN, sh / 2f, sh - MARGIN));
		for (HudModule o : elements()) {
			if (o == dragging) continue;
			float[] q = rect(o);
			xs.addAll(List.of(q[0], q[0] + q[2] / 2f, q[0] + q[2]));
			ys.addAll(List.of(q[1], q[1] + q[3] / 2f, q[1] + q[3]));
		}
		x = snap(x, w, xs, guideX);
		y = snap(y, h, ys, guideY);
		x = HudLayer.clamp(x, sw - w);
		y = HudLayer.clamp(y, sh - h);
		dragging.x.set(x / sw);
		dragging.y.set(y / sh);
		return true;
	}

	/** Moves pos so its start, centre or end sits on the nearest line within SNAP units. */
	private static float snap(float pos, float size, List<Float> lines, List<Float> guides) {
		float best = SNAP, out = pos, line = Float.NaN;
		float[] offs = {0, size / 2f, size};
		for (float l : lines) {
			for (float o : offs) {
				float d = Math.abs(pos + o - l);
				if (d < best) {
					best = d;
					out = l - o;
					line = l;
				}
			}
		}
		if (!Float.isNaN(line)) guides.add(line);
		return out;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = null;
		guideX.clear();
		guideY.clear();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		float k = Ui.k();
		HudModule h = at((float) x / k, (float) y / k);
		if (h != null) h.scale.set(h.scale.get() + (float) Math.signum(scrollY) * 0.05f);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_ESCAPE) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		Config.saveIfDirty();
		minecraft.gui.setScreen(back);
	}
}
