package dev.nyxclient.module.hud;

import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** The address you are connected to. */
public final class Address extends TextHud {
	public Address() {
		super("address", "Server Address", "The address of the server you are on", '\ue0e8', 0.15f, 0.05f, false);
	}

	@Override
	protected @Nullable String text(boolean preview) {
		Minecraft mc = Minecraft.getInstance();
		var s = mc.getCurrentServer();
		if (s != null) return s.ip;
		return mc.hasSingleplayerServer() && !preview ? "Singleplayer" : preview ? "play.example.net" : null;
	}
}
