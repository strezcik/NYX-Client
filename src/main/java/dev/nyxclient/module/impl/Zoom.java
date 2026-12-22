package dev.nyxclient.module.impl;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.StreamGuard;

/** Narrows the view while its key is held; applied in CameraMixin, scrolling in MouseHandlerMixin. */
public final class Zoom extends Module {
	public final Setting.Slider strength = add(new Setting.Slider("strength", "Zoom", 4f, 1.5f, 10f, 0.5f, "x"));
	public final Setting.Toggle scroll = add(new Setting.Toggle("scroll", "Scroll to zoom further", true));
	private final Anim factor = new Anim(12f, 1f, Anim.Kind.ZOOM);
	private float extra = 1f;

	public Zoom() {
		super("zoom", Category.VISUALS, "Zoom", "Hold the key to zoom in, scroll to go further", true);
		holdKey(InputConstants.KEY_C);
	}

	@Override
	protected void onHold(boolean down) {
		if (down) extra = 1f;
	}

	/** How much closer things look right now; 1 is normal. */
	public float factor() {
		if (StreamGuard.clean()) return 1;
		return factor.to(held() ? strength.get() * extra : 1f).get();
	}

	/** True if the wheel was used for zooming. */
	public boolean scrolled(double dy) {
		if (!held() || !scroll.get()) return false;
		extra = Math.clamp(extra * (float) Math.pow(1.2, Math.signum(dy)), 1f / strength.get(), 8f);
		return true;
	}
}
