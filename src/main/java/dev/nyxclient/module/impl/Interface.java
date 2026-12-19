package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Setting;

/** How Nyx's own menus look and move. Always on. */
public final class Interface extends Module {
	public final Setting.Toggle blur = add(new Setting.Toggle("blur", "Blur behind panels", true));
	public final Setting.Slider speed = add(new Setting.Slider("speed", "Animation speed", 1f, 0.5f, 2f, 0.1f, "x"));
	public final Setting.Choice accent = add(new Setting.Choice("accent", "Accent color", "White", java.util.List.of("White", "Grey", "Red", "Orange", "Yellow", "Green", "Blue", "Purple", "Pink")));
	public final Setting.Slider corners = add(new Setting.Slider("corners", "Corner roundness", 100, 0, 180, 10, "%"));
	public final Setting.Slider panels = add(new Setting.Slider("panels", "Panel darkness", 100, 40, 100, 5, "%"));
	public final Setting.Toggle font = add(new Setting.Toggle("font", "Nyx font everywhere, also holograms", true));
	public final Setting.Choice background = add(new Setting.Choice("background", "Menu background", "Night sky", java.util.List.of("Night sky", "Panorama", "Own image", "Black")));
	public final Setting.Toggle settle = add(new Setting.Toggle("settle", "Animate every screen", true));
	public final Setting.Slider toasts = add(new Setting.Slider("toasts", "Pop-up size", 80, 50, 120, 5, "%"));
	public final Setting.Toggle pauseMenu = add(new Setting.Toggle("pause_menu", "Glass pause menu", true));
	public final Setting.Toggle titleScreen = add(new Setting.Toggle("title_screen", "Nyx menus", true));

	public Interface() {
		super("interface", Category.INTERFACE, "Interface", "How Nyx's menus look and move", true);
	}

	@Override
	public boolean canToggle() {
		return false;
	}
}
