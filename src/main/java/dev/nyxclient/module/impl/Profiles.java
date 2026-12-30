package dev.nyxclient.module.impl;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Config;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Four complete setups of every module. Changes always go to the one in use. */
public final class Profiles extends Flag {
	private static final int SLOTS = 4;
	private static final String[] NAMES = {"Main", "PvP", "Building", "Recording"};
	private final Setting.Choice active = choice("active", "In use", "1", "1", "2", "3", "4");
	private final Setting.Text[] names = new Setting.Text[SLOTS], servers = new Setting.Text[SLOTS];
	private final Setting.Key[] keys = new Setting.Key[SLOTS];
	private @Nullable String current;
	private String server = "";
	/** The setup to go back to after a server chose another one; stays over a restart. */
	private final Setting.Text home;

	public Profiles() {
		super("profiles", Category.INTERFACE, "Profiles", "Four setups to switch between", false);
		home = text("home", "Before the server", "", "", 1);
		home.hidden = true;
		action("here", "Use this setup on the server you are on", this::hereLabel, this::here);
		for (int i = 0; i < SLOTS; i++) {
			names[i] = text("name" + i, "Name " + (i + 1), NAMES[i], "Name", 24);
			keys[i] = key("key" + i, "Key " + (i + 1), 0);
			servers[i] = text("server" + i, "Use on server " + (i + 1), "", "play.example.net", 200);
		}
	}

	private static String server() {
		var s = Minecraft.getInstance().getCurrentServer();
		return s == null ? "" : s.ip.toLowerCase(Locale.ROOT);
	}

	/** The setup for a server, or -1. */
	private int chosen(String ip) {
		for (int i = 0; i < SLOTS && !ip.isEmpty(); i++) if (servers[i].list().stream().anyMatch(ip::contains)) return i;
		return -1;
	}

	private String hereLabel() {
		return server().isEmpty() ? "Not on a server" : chosen(server()) == active.index() ? "Added" : "Add";
	}

	private void here() {
		String ip = server();
		if (ip.isEmpty() || chosen(ip) == active.index()) return;
		// One server, one setup.
		for (Setting.Text t : servers) t.set(String.join(", ", t.list().stream().filter(s -> !ip.contains(s)).toList()));
		Setting.Text mine = servers[active.index()];
		mine.set(mine.get().isEmpty() ? ip : mine.get() + ", " + ip);
		setEnabled(true);
	}

	@Override
	public void pressed(int key) {
		for (int i = 0; i < SLOTS; i++) {
			if (keys[i].get() == key) active.set(String.valueOf(i + 1));
		}
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (current == null) current = active.get();
		String now = server();
		if (!now.equals(server) || now.isEmpty() && !home.get().isEmpty()) {
			server = now;
			int want = chosen(now);
			if (want >= 0) {
				if (home.get().isEmpty()) home.set(active.get());
				active.set(String.valueOf(want + 1));
			} else if (!home.get().isEmpty()) {
				active.set(home.get());
				home.set("");
			}
		}
		if (active.get().equals(current)) return;
		Config.switchProfile(current, active.get());
		current = active.get();
		mc.gui.hud.setOverlayMessage(Component.literal(Lang.tr("Profile: %s", names[active.index()].get())), false);
	}
}
