package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The edge of the screen closes in while your health is low. */
public final class LowHealth {
	private static final Anim SHOWN = new Anim(5, 0);

	private LowHealth() {
	}

	/** 0 at the health it starts at, 1 with nothing left. */
	static float danger(float health, float from) {
		return health <= 0 || from <= 0 ? 0 : Anim.clamp01((from - health) / from + (health <= from ? 0.15f : 0));
	}

	static void draw(GuiGraphicsExtractor g, float sw, float sh) {
		var p = Minecraft.getInstance().player;
		boolean on = Modules.LOW_HEALTH.enabled() && p != null && !p.isSpectator() && !p.isCreative();
		float a = SHOWN.to(on ? danger(p.getHealth(), Modules.LOW_HEALTH_FROM.get() * 2) : 0).get();
		if (a < 0.004f) return;
		if (Modules.LOW_HEALTH_PULSE.get()) {
			// Two short beats and a pause, faster the closer it gets.
			double beat = System.nanoTime() / 1e9 * (0.8 + 0.7 * a) % 1;
			a *= 1 + 0.35f * (float) (Math.exp(-Math.pow((beat - 0.15) / 0.07, 2)) + 0.7 * Math.exp(-Math.pow((beat - 0.38) / 0.08, 2)));
		}
		float strength = a * Modules.LOW_HEALTH_ALPHA.get() / 100;
		// The palette's red is made for text; laid over the sky it looks pink.
		int color = Modules.LOW_HEALTH_COLOR.get().equals("Red") ? Anim.alpha(strength) << 24 | 0xB01010 : Palette.argb(Modules.LOW_HEALTH_COLOR, strength);
		Glass.edge(g, sw, sh, sh * Modules.LOW_HEALTH_SIZE.get() / 100, color);
	}
}
