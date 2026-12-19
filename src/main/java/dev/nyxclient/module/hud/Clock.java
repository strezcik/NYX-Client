package dev.nyxclient.module.hud;

import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Setting;
import net.minecraft.client.Minecraft;

/** The wall clock and the world clock. */
public final class Clock extends TextHud {
	private static final java.time.format.DateTimeFormatter FORMAT = java.time.format.DateTimeFormatter.ofPattern("HH:mm");
	public final Setting.Toggle world = add(new Setting.Toggle("world", "World time", true));

	public Clock() {
		super("clock", "Clock", "Real time and the time in the world", '\ue087', 0.008f, 0.3f, false);
	}

	@Override
	protected String text(boolean preview) {
		String real = java.time.LocalTime.now().format(FORMAT);
		var level = Minecraft.getInstance().level;
		if (!world.get() || level == null) return real;
		// A Minecraft day starts at 6:00.
		Modules.TIME.bypass = true;
		long t = level.getOverworldClockTime();
		Modules.TIME.bypass = false;
		long minutes = Math.floorMod(t + 6000, 24000L) * 60 / 1000;
		return real + "  |  Day " + t / 24000 + "  " + String.format("%02d:%02d", minutes / 60, minutes % 60);
	}
}
