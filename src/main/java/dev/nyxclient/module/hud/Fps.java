package dev.nyxclient.module.hud;

import net.minecraft.client.Minecraft;

public final class Fps extends TextHud {
	public Fps() {
		super("fps", "FPS", "Frames per second", '', 0.008f, 0.012f, false);
		graphed();
	}

	@Override
	protected float sample() {
		return Minecraft.getInstance().getFps();
	}

	@Override
	protected String text(boolean preview) {
		return Minecraft.getInstance().getFps() + " FPS";
	}
}
