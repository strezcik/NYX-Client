package dev.nyxclient.module.impl;

import dev.nyxclient.mixin.OverlayTextureAccess;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Palette;
import net.minecraft.client.Minecraft;

/** Repaints the half of vanilla's overlay texture that colors hurt entities. */
public final class HitColor extends Flag {
	private static final int VANILLA = 0xB2FF0000;
	private final Setting.Choice color = choice("color", "Color", Palette.NAMES);
	private final Setting.Slider strength = slider("strength", "Strength", 45, 10, 100, 5, "%");
	private int applied = VANILLA;

	public HitColor() {
		super("hit_color", Category.VISUALS, "Hit Color", "The color entities flash when they get hurt", false);
	}

	/** Every tick, also while off, so switching it off brings vanilla's red back. */
	public void apply(Minecraft mc) {
		// In this texture a low alpha means a strong tint.
		int want = enabled() ? Palette.argb(color, 1 - strength.get() / 100f) : VANILLA;
		if (want == applied) return;
		applied = want;
		var texture = ((OverlayTextureAccess) mc.gameRenderer.overlayTexture()).nyx$texture();
		for (int y = 0; y < 8; y++) {
			for (int x = 0; x < 16; x++) texture.getPixels().setPixel(x, y, want);
		}
		texture.upload();
	}
}
