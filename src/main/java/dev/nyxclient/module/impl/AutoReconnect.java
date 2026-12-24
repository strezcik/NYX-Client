package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.jspecify.annotations.Nullable;

/** Joins the last server again by itself; the buttons for it are drawn by DisconnectedMixin. */
public final class AutoReconnect extends Flag {
	/** Trying again won't help here, or only makes it worse. */
	private static final Pattern NO = Pattern.compile("\\bban(ned)?\\b|blacklist|white-?list|another location|already (connected|online)|outdated|incompatible|not authenticated|failed to verify");
	private static final Pattern KICKED = Pattern.compile("\\bkick(ed)?\\b"), RESTARTS = Pattern.compile("clos|restart|reboot|shut|stopp|maintenance|fallback|lobby|hub");
	private static final int LONGEST = 300, SETTLED = 200;

	private final Setting.Slider delay = slider("delay", "Wait", 5, 1, 120, 1, " s");
	private final Setting.Toggle grow = toggle("grow", "Wait longer after every try", true);
	private final Setting.Slider most = slider("most", "Give up after", 20, 1, 100, 1, " tries");
	private final Setting.Toggle careful = toggle("careful", "Not after a ban or kick", true);
	private static @Nullable ServerData last;
	private int tries, inGame, left = -1;
	private boolean own;

	public AutoReconnect() {
		super("auto_reconnect", Category.PLAYER, "Auto Reconnect", "Joins the server again after you lost the connection", false);
	}

	/** Every connection that starts, also those that never get anywhere. */
	public void connecting(@Nullable ServerData server) {
		last = server;
		if (!own) tries = 0;
		own = false;
	}

	public static boolean known() {
		return last != null && !last.isRealm();
	}

	public static boolean pointless(String reason) {
		String r = reason.toLowerCase(Locale.ROOT);
		return NO.matcher(r).find() || KICKED.matcher(r).find() && !RESTARTS.matcher(r).find();
	}

	public static int wait(float seconds, boolean grow, int tries) {
		return Math.round(Math.min(seconds * (grow ? 1 << Math.min(tries, 6) : 1), Math.max(seconds, LONGEST)) * 20);
	}

	/** The disconnect screen came up; starts to count unless there is no point. */
	public void lost(String reason) {
		left = enabled() && known() && tries < most.get() && !(careful.get() && pointless(reason)) ? wait(delay.get(), grow.get(), tries) : -1;
	}

	/** Seconds until the next try; -1 when nothing is going to happen. */
	public int seconds() {
		return left < 0 ? -1 : (left + 19) / 20;
	}

	public void stop() {
		left = -1;
	}

	/** Each tick on the disconnect screen. */
	public void count() {
		if (left < 0) return;
		if (left-- > 0) return;
		tries++;
		own = true;
		join();
	}

	public static void join() {
		join(last);
	}

	public static void join(@Nullable ServerData to) {
		if (to == null) return;
		ConnectScreen.startConnecting(new JoinMultiplayerScreen(new TitleScreen()), Minecraft.getInstance(), ServerAddress.parseString(to.ip), to, false, null);
	}

	/** Out of this server and straight back in. */
	public static void rejoin(Minecraft mc) {
		last = mc.getCurrentServer();
		mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE);
		join();
	}

	/** Every tick, on or off. */
	public void track(Minecraft mc) {
		if (mc.player == null) {
			inGame = 0;
			return;
		}
		last = mc.getCurrentServer();
		// Only being in for a while counts as success: some servers let you in and drop you at once.
		if (++inGame == SETTLED) tries = 0;
	}

	/** For the tests. */
	public int tries() {
		return tries;
	}
}
