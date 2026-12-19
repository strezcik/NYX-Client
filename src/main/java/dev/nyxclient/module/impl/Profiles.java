package dev.nyxclient.module.impl;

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

	public Profiles() {
		super("profiles", Category.INTERFACE, "Profiles", "Four setups to switch between, by key or by server", false);
		for (int i = 0; i < SLOTS; i++) {
			names[i] = text("name" + i, "Name " + (i + 1), NAMES[i], "Name", 24);
			keys[i] = key("key" + i, "Key " + (i + 1), 0);
			servers[i] = text("server" + i, "Use on server " + (i + 1), "", "play.example.net", 200);
		}
	}

	public void pressed(int key) {
		for (int i = 0; i < SLOTS; i++) {
			if (keys[i].get() == key) active.set(String.valueOf(i + 1));
		}
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (current == null) current = active.get();
		String now = mc.getCurrentServer() == null ? "" : mc.getCurrentServer().ip.toLowerCase(Locale.ROOT);
		if (!now.equals(server)) {
			server = now;
			for (int i = 0; i < SLOTS && !now.isEmpty(); i++) {
				if (servers[i].list().stream().anyMatch(now::contains)) active.set(String.valueOf(i + 1));
			}
		}
		if (active.get().equals(current)) return;
		Config.switchProfile(current, active.get());
		current = active.get();
		mc.gui.hud.setOverlayMessage(Component.literal("Profile: " + names[active.index()].get()), false);
	}
}
