package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Setting;

/** Locks the sky to a time of day on your screen; applied in ClockMixin. */
public final class TimeChanger extends Module {
	public final Setting.Slider hour = add(new Setting.Slider("hour", "Time of day", 12f, 0f, 24f, 0.25f, "h"));
	/** Set while something needs the world's real time, like the Clock. */
	public boolean bypass;

	public TimeChanger() {
		super("time_changer", Category.WORLD, "Time Changer", "Locks the time of day on your screen", false);
	}

	public boolean active() {
		return enabled() && !bypass;
	}

	/** Keeps the day, so the moon phase stays right. */
	public long apply(long real) {
		return real - Math.floorMod(real, 24000L) + Math.floorMod((long) (hour.get() * 1000) - 6000, 24000L);
	}
}
