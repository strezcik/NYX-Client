package dev.nyxclient.module.impl;

import dev.nyxclient.Nyx;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;

/** How your world opens to friends; the pause menu has the button. */
public final class WorldHosting extends Flag {
	/** Minecraft has room for eight, and one of them is you. */
	public final Setting.Slider most = slider("most", "Guests at once", 4, 1, 7, 1, "");
	public final Setting.Toggle commands = toggle("commands", "Guests may use commands", false);
	public final Setting.Toggle backup = toggle("backup", "Back up the world first", true);

	public WorldHosting() {
		super("world_hosting", Category.PLAYER, "World Hosting", "Friends join your single player world with a code", true);
	}

	public String keyName() {
		return Nyx.FRIENDS.getTranslatedKeyMessage().getString();
	}
}
