package dev.nyxclient.module.hud;

import dev.nyxclient.Stats;
/** Time played since launch. */
public final class Session extends TextHud {
	public Session() {
		super("session", "Session Time", "How long you have played since starting the game", '\ue1e0', 0.008f, 0.38f, false);
	}

	@Override
	protected String text(boolean preview) {
		return Stats.time(Stats.sessionTicks());
	}
}
