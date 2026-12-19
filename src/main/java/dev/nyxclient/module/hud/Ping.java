package dev.nyxclient.module.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.jspecify.annotations.Nullable;

/** Your latency to the server, as the server reports it in the tab list. */
public final class Ping extends TextHud {
	public Ping() {
		super("ping", "Ping", "Your latency to the server", '', 0.008f, 0.05f, false);
		graphed();
	}

	@Override
	protected float sample() {
		return latency();
	}

	@Override
	protected @Nullable String text(boolean preview) {
		int ms = latency();
		if (ms >= 0) return ms + " ms";
		return preview ? "32 ms" : null;
	}

	/** -1 in singleplayer, where there is nothing to measure. */
	private static int latency() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.getConnection() == null || mc.isLocalServer()) return -1;
		PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return info == null ? -1 : info.getLatency();
	}
}
