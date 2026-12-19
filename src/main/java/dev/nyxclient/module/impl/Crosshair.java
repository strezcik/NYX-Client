package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Ui;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Crosshair extends Module {
	public final Setting.Choice style = add(new Setting.Choice("style", "Style", "Cross", List.of("Cross", "Cross + dot", "Dot", "Circle", "Vanilla")));
	public final Setting.Slider length = add(new Setting.Slider("length", "Length", 5f, 1f, 15f, 0.5f, ""));
	public final Setting.Slider thickness = add(new Setting.Slider("thickness", "Thickness", 1f, 0.5f, 4f, 0.5f, ""));
	public final Setting.Slider gap = add(new Setting.Slider("gap", "Gap", 2.5f, 0f, 12f, 0.5f, ""));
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
		if (!vanilla) shape(g);
		g.pose().popMatrix();
		return !vanilla;
	}

	private void shape(GuiGraphicsExtractor g) {
		var p = Minecraft.getInstance().player;
		boolean moving = p != null && Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) > 0.05;
		float gp = gap.get() + 4 * spread.to(dynamic.get() && moving ? 1f : 0f).get(), t = thickness.get(), l = length.get();
		String s = style.get();
		if (s.equals("Circle")) {
			float r = gp + l / 2f;
			if (outline.get()) Glass.stroke(g, -r - 0.5f, -r - 0.5f, r * 2 + 1, r * 2 + 1, r + 0.5f, Anim.alpha(0.6f) << 24);
			Glass.stroke(g, -r, -r, r * 2, r * 2, r, Anim.white(0.95f));
		}
		if (s.startsWith("Cross")) {
			bar(g, -gp - l, -t / 2f, l, t);
			bar(g, gp, -t / 2f, l, t);
			bar(g, -t / 2f, -gp - l, t, l);
			bar(g, -t / 2f, gp, t, l);
		}
		if (s.toLowerCase().contains("dot")) bar(g, -t, -t, t * 2, t * 2);
	}

	private void bar(GuiGraphicsExtractor g, float x, float y, float w, float h) {
		if (outline.get()) Glass.fill(g, x - 0.5f, y - 0.5f, w + 1, h + 1, 0.4f, Anim.alpha(0.6f) << 24);
		Glass.fill(g, x, y, w, h, 0, Anim.white(0.95f));
	}
}
