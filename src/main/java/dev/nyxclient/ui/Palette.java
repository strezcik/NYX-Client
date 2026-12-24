package dev.nyxclient.ui;

import dev.nyxclient.module.Setting;

/** The colors a setting can offer; white first, because Nyx is black and white. */
public final class Palette {
	public static final String[] NAMES = {"White", "Black", "Grey", "Red", "Orange", "Yellow", "Green", "Blue", "Purple", "Pink"};
	private static final int[] RGB = {0xFFFFFF, 0x000000, 0x9A9AA2, 0xFF4D4D, 0xFF9A3D, 0xFFE04D, 0x5BE37D, 0x5AA2FF, 0xA678FF, 0xFF85C8};

	private Palette() {
	}

	/** The color of solid highlights: main buttons, ticks, knobs. */
	public static int accent(float alpha) {
		Setting.Choice c = dev.nyxclient.module.Modules.INTERFACE.accent;
		return c.index() == 0 ? Anim.alpha(alpha) << 24 | 0xF4F4F6 : argb(c, alpha);
	}

	public static int argb(Setting.Choice c, float alpha) {
		return argb(c.get(), alpha);
	}

	public static int argb(String name, float alpha) {
		for (int i = 0; i < NAMES.length; i++) {
			if (NAMES[i].equals(name)) return Anim.alpha(alpha) << 24 | RGB[i];
		}
		return Anim.white(alpha);
	}
}
