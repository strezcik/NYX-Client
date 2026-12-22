package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Palette;
import dev.nyxclient.ui.Ui;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Crosshair extends Module {
	public final Setting.Choice style = add(new Setting.Choice("style", "Style", "Cross", List.of("Cross", "Cross + dot", "Dot", "Circle", "Circle + dot", "T shape", "Vanilla")));
	public final Setting.Slider length = add(new Setting.Slider("length", "Length", 5f, 1f, 15f, 0.25f, ""));
	public final Setting.Slider thickness = add(new Setting.Slider("thickness", "Thickness", 1f, 0.5f, 5f, 0.25f, ""));
	public final Setting.Slider gap = add(new Setting.Slider("gap", "Gap", 2.5f, 0f, 12f, 0.25f, ""));
	public final Setting.Slider round = add(new Setting.Slider("round", "Round ends", 100, 0, 100, 10, "%"));
	public final Setting.Choice color = add(new Setting.Choice("color", "Color", "White", List.of(Palette.NAMES)));
	public final Setting.Slider alpha = add(new Setting.Slider("alpha", "Strength", 95, 10, 100, 5, "%"));
	public final Setting.Toggle dynamic = add(new Setting.Toggle("dynamic", "Opens up while moving", false));
	public final Setting.Toggle outline = add(new Setting.Toggle("outline", "Dark outline", true));
	public final Setting.Toggle hitMarker = add(new Setting.Toggle("hit_marker", "Hit marker", true));
	private final Anim spread = new Anim(12f, 0f), hit = new Anim(7f, 0f);

	public Crosshair() {
		super("crosshair", Category.VISUALS, "Crosshair", "Your own crosshair, with a marker when you hit", false);
	}

	public void onHit() {
		hit.snap(1f).to(0f);
	}

	/** True if it replaced vanilla's crosshair. */
	public boolean draw(GuiGraphicsExtractor g) {
		if (!enabled()) return false;
		Ui.push(g);
		g.pose().translate(Ui.width() / 2f, Ui.height() / 2f);
		float h = hit.get();
		if (hitMarker.get() && h > 0.01f) {
			for (int i = 0; i < 4; i++) {
				g.pose().pushMatrix();
				g.pose().rotate((float) Math.toRadians(45 + i * 90));
				Glass.fill(g, 5 + 3 * (1 - h), -0.6f, 5, 1.2f, 0.6f, Anim.white(h));
				g.pose().popMatrix();
			}
		}
		boolean vanilla = style.get().equals("Vanilla");
		if (!vanilla) shape(g, 1f);
		g.pose().popMatrix();
		return !vanilla;
	}

	/** The crosshair as it is set up now, in its settings: bigger, over a light and a dark half. */
	@Override
	public float previewHeight() {
		return 96;
	}

	@Override
	public void preview(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
		Glass.fill(g, x, y, w / 2 + 8, h, 8, Anim.alpha(a) << 24 | 0x8FA3B8);
		Glass.fill(g, x + w / 2 - 8, y, w / 2 + 8, h, 8, Anim.alpha(a) << 24 | 0x2A2F2A);
		Glass.fill(g, x + w / 2 - 8, y, 8, h, 0, Anim.alpha(a) << 24 | 0x8FA3B8);
		Glass.fill(g, x + w / 2, y, 9, h, 0, Anim.alpha(a) << 24 | 0x2A2F2A);
		for (int i = -1; i <= 1; i++) {
			g.pose().pushMatrix();
			g.pose().translate(x + w / 2 + i * w / 3.4f, y + h / 2);
			// Its real size at the sides, larger in the middle.
			if (i == 0) g.pose().scale(2f, 2f);
			if (style.get().equals("Vanilla")) g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, net.minecraft.resources.Identifier.withDefaultNamespace("hud/crosshair"), -7, -7, 15, 15);
			else shape(g, a);
			g.pose().popMatrix();
		}
	}

	private void shape(GuiGraphicsExtractor g, float fade) {
		var p = Minecraft.getInstance().player;
		boolean moving = p != null && Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) > 0.05;
		float gp = gap.get() + 4 * spread.to(dynamic.get() && moving ? 1f : 0f).get(), t = thickness.get(), l = length.get();
		String s = style.get();
		if (s.startsWith("Circle")) {
			float r = gp + l / 2f;
			if (outline.get()) Glass.ring(g, 0, 0, r, t + 1, Anim.alpha(0.6f * fade) << 24);
			Glass.ring(g, 0, 0, r, t, color(fade));
		}
		if (s.startsWith("Cross") || s.startsWith("T")) {
			bar(g, -gp - l, -t / 2f, l, t, fade);
			bar(g, gp, -t / 2f, l, t, fade);
			if (!s.startsWith("T")) bar(g, -t / 2f, -gp - l, t, l, fade);
			bar(g, -t / 2f, gp, t, l, fade);
		}
		if (s.toLowerCase().contains("dot")) bar(g, -t, -t, t * 2, t * 2, fade);
	}

	private void bar(GuiGraphicsExtractor g, float x, float y, float w, float h, float fade) {
		float r = Math.min(w, h) / 2f * round.get() / 100f;
		if (outline.get()) Glass.fill(g, x - 0.5f, y - 0.5f, w + 1, h + 1, r + 0.5f, Anim.alpha(0.6f * fade) << 24);
		Glass.fill(g, x, y, w, h, r, color(fade));
	}

	private int color(float fade) {
		return Palette.argb(color, alpha.get() / 100f * fade);
	}
}
