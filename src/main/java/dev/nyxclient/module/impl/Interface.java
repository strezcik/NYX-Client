package dev.nyxclient.module.impl;

import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Setting;

/** Colors and shapes of everything Nyx draws. Always on. */
public final class Interface extends Module {
	/** Whether menus blur what is behind them: the setting, unless Potato Mode keeps them simple. */
	public boolean blurs() {
		return blur.get() && !(Modules.POTATO.enabled() && Modules.POTATO_MENUS.get());
	}

	public final Setting.Choice language = add(new Setting.Choice("language", "Language", "As Minecraft", java.util.List.of("As Minecraft", "English", "Deutsch", "Türkçe", "Italiano", "Español")));
	public final Setting.Toggle everywhere = add(new Setting.Toggle("minecraft_language", "Minecraft in this language too", true));
	/** The first steps were shown; Config clears it on a computer without any settings yet. */
	public final Setting.Toggle guided = add(new Setting.Toggle("guided", "First steps done", true));
	public final Setting.Toggle blur = add(new Setting.Toggle("blur", "Blur behind panels", true));
	public final Setting.Choice accent = add(new Setting.Choice("accent", "Accent color", "White", java.util.List.of("White", "Grey", "Red", "Orange", "Yellow", "Green", "Blue", "Purple", "Pink")));
	public final Setting.Slider corners = add(new Setting.Slider("corners", "Corner roundness", 100, 0, 180, 10, "%"));
	public final Setting.Slider panels = add(new Setting.Slider("panels", "Panel darkness", 100, 40, 100, 5, "%"));
	public final Setting.Choice background = add(new Setting.Choice("background", "Menu background", "Night sky", java.util.List.of("Night sky", "Panorama", "Own image", "Black")));
	public final Setting.Slider toasts = add(new Setting.Slider("toasts", "Pop-up size", 80, 50, 120, 5, "%"));

	public Interface() {
		super("interface", Category.INTERFACE, "Interface", "Language, colors, corners and backgrounds of everything Nyx draws", true);
		guided.hidden = true;
		add(new Setting.Action("guide", "First steps", () -> "Show again", () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new dev.nyxclient.screen.menu.NyxGuideScreen())));
	}

	@Override
	public boolean canToggle() {
		return false;
	}
}
