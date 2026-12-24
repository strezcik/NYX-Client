package dev.nyxclient.ui;

import dev.nyxclient.module.HudModule;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Modules;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Draws every enabled HUD element at its saved spot. */
public final class HudLayer {
	private HudLayer() {
	}

	public static void draw(GuiGraphicsExtractor g) {
		if (StreamGuard.clean()) return;
		// The editor draws the elements itself.
		if (net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof dev.nyxclient.screen.HudEditor) return;
		Ui.push(g);
		float sw = Ui.width(), sh = Ui.height();
		LowHealth.draw(g, sw, sh);
		for (Module m : Modules.all()) {
			if (!(m instanceof HudModule h) || !h.enabled() || !h.visible()) continue;
			place(g, h, sw, sh);
			h.draw(g, false);
			g.pose().popMatrix();
		}
		Afk.draw(g);
		g.pose().popMatrix();
	}

	/** Pushes the pose to the element's top-left and size; pair with popMatrix. */
	public static void place(GuiGraphicsExtractor g, HudModule h, float sw, float sh) {
		float s = h.scale.get();
		float px = clamp(h.x.get() * sw, sw - h.width() * s), py = clamp(h.y.get() * sh, sh - h.height() * s);
		g.pose().pushMatrix();
		g.pose().translate(Ui.snap(px), Ui.snap(py));
		g.pose().scale(s, s);
	}

	public static float clamp(float v, float max) {
		return Math.max(0, Math.min(v, Math.max(0, max)));
	}
}
