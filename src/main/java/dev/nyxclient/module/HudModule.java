package dev.nyxclient.module;

import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.HudLayer;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A HUD element: a box drawn in Nyx units at a saved spot on screen. Drag it around in the HUD
 * editor; its x and y are stored as fractions of the screen so it stays put at any window size.
 */
public abstract class HudModule extends Module {
	public final Setting.Slider x, y;
	public final Setting.Slider scale = add(new Setting.Slider("scale", "Size", 1f, 0.5f, 2f, 0.05f, "x"));
	public final Setting.Toggle background = add(new Setting.Toggle("background", "Background", true));

	protected HudModule(String id, String name, String description, float defaultX, float defaultY, boolean enabledByDefault) {
		super(id, Category.HUD, name, description, enabledByDefault);
		x = add(new Setting.Slider("x", "X", defaultX, Math.min(0f, defaultX), 1f, 0.0001f, ""));
		y = add(new Setting.Slider("y", "Y", defaultY, Math.min(0f, defaultY), 1f, 0.0001f, ""));
		x.hidden = y.hidden = true;
	}

	/** Size in Nyx units at size 1; may change from frame to frame. */
	public abstract float width();

	public abstract float height();

	/**
	 * Draws the element with its top-left at 0, 0. preview is true in the HUD editor, where an
	 * element with nothing to show (no effects, no armour) shows sample data instead.
	 */
	public abstract void draw(GuiGraphicsExtractor g, boolean preview);

	/** False hides the element this frame, e.g. Armor with nothing worn. The editor always shows it. */
	public boolean visible() {
		return true;
	}

	/** Whether the HUD editor offers it. */
	public boolean placeable() {
		return true;
	}

	/** Its left edge on a screen this wide, in Nyx units. */
	public float left(float sw) {
		return HudLayer.clamp(x.get() * sw, sw - width() * scale.get());
	}

	public float top(float sh) {
		return HudLayer.clamp(y.get() * sh, sh - height() * scale.get());
	}

	/** The usual dark glass box behind an element. */
	protected void box(GuiGraphicsExtractor g, float w, float h) {
		if (!background.get()) return;
		Glass.fill(g, 0, 0, w, h, Math.min(8, h / 2f), Anim.alpha(0.55f) << 24 | 0x0B0B0E);
		Glass.stroke(g, 0, 0, w, h, Math.min(8, h / 2f), Anim.white(0.09f));
	}
}
