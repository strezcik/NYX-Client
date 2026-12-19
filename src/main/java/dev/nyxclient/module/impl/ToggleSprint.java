package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;
import net.minecraft.client.Minecraft;

/** Holds the sprint key for you; vanilla still decides when sprinting is allowed. */
public final class ToggleSprint extends Module {
	public ToggleSprint() {
		super("toggle_sprint", Category.PLAYER, "Toggle Sprint", "Keeps you sprinting while you move forward", false);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		// Only when it is up: with vanilla's toggle mode, pressing again would let go.
		if (mc.player != null && !mc.options.keySprint.isDown()) mc.options.keySprint.setDown(true);
	}

	@Override
	protected void onDisable() {
		Minecraft.getInstance().options.keySprint.setDown(false);
	}
}
