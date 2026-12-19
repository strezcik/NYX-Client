package dev.nyxclient.module.impl;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/** Look around in third person while the player keeps facing the same way. */
public final class Freelook extends Module {
	public float yaw, pitch;
	private CameraType before = CameraType.FIRST_PERSON;

	public Freelook() {
		super("freelook", Category.VISUALS, "Freelook", "Hold the key to look around without turning. Some servers forbid it", false);
		holdKey(InputConstants.KEY_LALT);
	}

	@Override
	protected void onHold(boolean down) {
		Minecraft mc = Minecraft.getInstance();
		if (down) {
			before = mc.options.getCameraType();
			yaw = mc.player.getYRot();
			pitch = mc.player.getXRot();
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		} else {
			mc.options.setCameraType(before);
		}
	}

	/** Same scale as Entity.turn. */
	public void turn(double x, double y) {
		yaw += (float) x * 0.15f;
		pitch = Math.clamp(pitch + (float) y * 0.15f, -90f, 90f);
	}
}
