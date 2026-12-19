package dev.nyxclient.module.hud;

import dev.nyxclient.Clicks;
import dev.nyxclient.module.Setting;

public final class Cps extends TextHud {
	public final Setting.Toggle right = add(new Setting.Toggle("right", "Show right click", true));

	public Cps() {
		super("cps", "CPS", "Clicks per second", '', 0.008f, 0.088f, false);
	}

	@Override
	protected String text(boolean preview) {
		return (right.get() ? Clicks.left() + " | " + Clicks.right() : String.valueOf(Clicks.left())) + " CPS";
	}
}
