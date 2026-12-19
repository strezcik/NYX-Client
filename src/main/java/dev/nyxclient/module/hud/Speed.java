package dev.nyxclient.module.hud;

import net.minecraft.client.Minecraft;

/** Horizontal speed. */
public final class Speed extends TextHud {
	private float speed;

	public Speed() {
		super("speed", "Speedometer", "How fast you move, in blocks per second", '\ue1b4', 0.008f, 0.34f, false);
	}

	@Override
	public void tick() {
		var p = Minecraft.getInstance().player;
		// Average a few ticks so the number doesn't flicker.
		float now = p == null ? 0 : (float) Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) * 20;
		speed += (now - speed) * 0.3f;
	}

	@Override
	protected String text(boolean preview) {
		return String.format(java.util.Locale.ROOT, "%.1f b/s", speed);
	}
}
