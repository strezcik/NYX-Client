package dev.nyxclient.module.hud;

import dev.nyxclient.module.HudModule;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/** A strip of directions that slides as you turn, fading out toward its ends. */
public final class Compass extends HudModule {
	private static final float W = 200, H = 24, SPAN = 130;
	private static final String[] NAMES = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

	public Compass() {
		super("compass", "Compass", "A direction strip that slides as you turn", 0.396f, 0.01f, false);
	}

	/** How far boss bars move down, in GUI units, so they don't sit under a compass at the top centre. */
	public float bossBarShift() {
		float w = W * scale.get() / Ui.width(), bottom = y.get() * Ui.height() + H * scale.get();
		boolean inTheWay = enabled() && bottom < 60 && x.get() < 0.6f && x.get() + w > 0.4f;
		return inTheWay ? bottom * Ui.k() : 0;
	}

	/** The player list opens in the same place. */
	@Override
	public boolean visible() {
		return !Minecraft.getInstance().options.keyPlayerList.isDown();
	}

	@Override
	public float width() {
		return W;
	}

	@Override
	public float height() {
		return H;
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		var cam = Minecraft.getInstance().getCameraEntity();
		float yaw = cam == null ? 180f : cam.getViewYRot(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
		box(g, W, H);
		for (int i = 0; i < 24; i++) {
			float d = Mth.wrapDegrees(i * 15 - yaw);
			float a = 1f - Math.abs(d) / (SPAN / 2f);
			if (a <= 0.05f) continue;
			float x = W / 2f + d / SPAN * (W - 12);
			a = Math.min(1f, a * 1.6f);
			if (i % 3 == 0) {
				String n = NAMES[i / 3];
				boolean main = n.length() == 1;
				Face f = main ? Face.SEMIBOLD : Face.MEDIUM;
				float s = main ? 9f : 7f;
				Text.draw(g, f, s, n, x - Text.width(f, s, n, 0) / 2f, main ? 5 : 6.5f, Anim.white(a * (main ? 0.95f : 0.6f)), 0);
			} else {
				Glass.fill(g, x - 0.4f, 9, 0.8f, 5, 0, Anim.white(a * 0.3f));
			}
		}
		Glass.fill(g, W / 2f - 5, H - 4, 10, 1.5f, 0.75f, Anim.white(0.95f));
	}
}
