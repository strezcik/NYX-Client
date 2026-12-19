package dev.nyxclient.module.impl;

import dev.nyxclient.Nyx;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Mixes in a bit of the last frame, as one of vanilla's post effects; requested in GameRendererMixin. */
public final class MotionBlur extends Flag {
	private final Setting.Slider strength = slider("strength", "Strength", 40, 10, 100, 5, "%");
	private int keep = 50;
	private long checked;

	public MotionBlur() {
		super("motion_blur", Category.VISUALS, "Motion Blur", "Smooths fast movement a little", false);
	}

	/** The trail lasts equally long at any frame rate, so more frames means keeping more of each. */
	public Identifier effect() {
		long now = System.currentTimeMillis();
		// Switching the level drops the kept frame, so don't do it more than once a second.
		if (now - checked > 1000) {
			checked = now;
			double frameMs = 1000.0 / Math.max(20, Minecraft.getInstance().getFps());
			double k = Math.exp(-frameMs / (strength.get() * 0.6));
			keep = Math.clamp(Math.round(k * 20) * 5, 50, 95);
		}
		return Identifier.fromNamespaceAndPath(Nyx.ID, "motion_blur_" + keep);
	}
}
