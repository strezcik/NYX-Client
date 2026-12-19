package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Setting;
import java.util.List;

/** Applied in LevelMixin: your client sees other weather, the server's is untouched. */
public final class ClearWeather extends Module {
	public final Setting.Choice weather = add(new Setting.Choice("weather", "Weather", "Clear", List.of("Clear", "Rain", "Thunder")));

	public ClearWeather() {
		super("clear_weather", Category.WORLD, "Weather", "Clear skies, rain or thunder on your screen only", false);
	}
}
