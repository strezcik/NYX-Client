package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class ToggleSneak extends Module {
	public ToggleSneak() {
		super("toggle_sneak", Category.PLAYER, "Toggle Sneak", "Keeps you sneaking; give it a key to switch", false);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		// Only when it is up: with vanilla's toggle mode, pressing again would let go.
		if (mc.player != null && !mc.options.keyShift.isDown()) mc.options.keyShift.setDown(true);
	}

	@Override
	protected void onDisable() {
		KeyMapping.releaseAll();
	}
}
