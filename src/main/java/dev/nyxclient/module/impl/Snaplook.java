package dev.nyxclient.module.impl;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

public final class Snaplook extends Module {
	private CameraType before = CameraType.FIRST_PERSON;

	public Snaplook() {
		super("snaplook", Category.VISUALS, "Snaplook", "Hold the key to see what is behind you", false);
		holdKey(InputConstants.KEY_V);
	}

	@Override
	protected void onHold(boolean down) {
		var o = Minecraft.getInstance().options;
		if (down) before = o.getCameraType();
		o.setCameraType(down ? CameraType.THIRD_PERSON_FRONT : before);
	}
}
