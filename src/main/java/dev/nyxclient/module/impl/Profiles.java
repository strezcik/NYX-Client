package dev.nyxclient.module.impl;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.module.Codes;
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
	private final Setting.Action undo;
	private long copied, asked, refused, used;

	public Profiles() {
		super("profiles", Category.INTERFACE, "Profiles", "Four setups to switch between, and codes to share them", false);
		action("copy", "Setup code of everything", () -> fresh(copied) ? "Copied" : "Copy", () -> {
			Minecraft.getInstance().keyboardHandler.setClipboard(Codes.make(null));
			copied = System.currentTimeMillis();
		});
		action("paste", "Use the code you copied", this::pasteLabel, this::paste);
		undo = action("undo", "Go back to before the last code", () -> "Undo", this::undo);
		undo.hidden = true;
		for (int i = 0; i < SLOTS; i++) {
			names[i] = text("name" + i, "Name " + (i + 1), NAMES[i], "Name", 24);
			keys[i] = key("key" + i, "Key " + (i + 1), 0);
			servers[i] = text("server" + i, "Use on server " + (i + 1), "", "play.example.net", 200);
		}
	}

	private static boolean fresh(long since) {
		return System.currentTimeMillis() - since < 3000;
	}

	private String pasteLabel() {
		return fresh(refused) ? "No code found" : fresh(used) ? "Done" : fresh(asked) ? "Replace settings?" : "Paste";
	}

	private void undo() {
		Codes.undo();
		undo.hidden = true;
	}

	/** Asks once more: a code can change every setting. */
	private void paste() {
		var code = Codes.read(Minecraft.getInstance().keyboardHandler.getClipboard());
		long now = System.currentTimeMillis();
		if (code == null) refused = now;
		else if (!fresh(asked)) {
			asked = now;
			refused = used = 0;
		} else {
			asked = 0;
			used = now;
			Codes.use(code);
			undo.hidden = false;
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
		mc.gui.hud.setOverlayMessage(Component.literal(Lang.tr("Profile: %s", names[active.index()].get())), false);
	}
}
