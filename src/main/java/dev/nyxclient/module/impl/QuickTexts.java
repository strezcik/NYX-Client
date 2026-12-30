package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.ChatExtras;

/** Messages and commands on a key. */
public final class QuickTexts extends Flag {
	private static final int SLOTS = 6;
	private final Setting.Text[] texts = new Setting.Text[SLOTS];
	private final Setting.Key[] keys = new Setting.Key[SLOTS];

	public QuickTexts() {
		super("quick_texts", Category.PLAYER, "Quick Texts", "Send a message or command with one key", false);
		for (int i = 0; i < SLOTS; i++) {
			texts[i] = text("text" + i, "Text " + (i + 1), "", "Message or /command", 256);
			keys[i] = key("key" + i, "Key " + (i + 1), 0);
		}
	}

	@Override
	public void pressed(int key) {
		for (int i = 0; i < SLOTS; i++) {
			if (keys[i].get() == key) ChatExtras.say(texts[i].get());
		}
	}
}
