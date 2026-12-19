package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;

/** Applied in GameRendererMixin. */
public final class NoHurtCam extends Module {
	public NoHurtCam() {
		super("no_hurt_cam", Category.VISUALS, "No Hurt Cam", "Stops the camera shaking when you take damage", false);
	}
}
