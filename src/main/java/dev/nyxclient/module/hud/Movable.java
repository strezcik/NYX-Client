package dev.nyxclient.module.hud;

import dev.nyxclient.module.HudModule;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.HudLayer;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The scoreboard and the boss bars: Minecraft still draws them, this moves and sizes what it draws. */
public final class Movable extends HudModule {
	private final boolean board;
	private final Setting.Toggle hide;
	/** Where Minecraft put it, in its own units, and when that was. */
	private float left, top, wide, high;
	private long seen;

	public Movable(String id, String name, String description, boolean board, String hide) {
		// Below 0 it was never moved.
		super(id, name, description, -1, -1, true);
		this.board = board;
		background.hidden = !board;
		this.hide = add(new Setting.Toggle("hide", hide, false));
		add(new Setting.Action("reset", "Usual place and size", () -> "Reset", () -> {
			x.set(-1f);
			y.set(-1f);
			scale.set(1f);
		}));
	}

	public Setting.Toggle toggle(String id, String name, boolean value) {
		return add(new Setting.Toggle(id, name, value));
	}

	/** Switched on, but not to be seen at all. */
	public boolean gone() {
		return enabled() && hide.get();
	}

	public boolean moved() {
		return x.get() >= 0;
	}

	private boolean there() {
		return System.nanoTime() - seen < 300_000_000L;
	}

	/** Without a scoreboard or a boss the editor shows an example where one would be. */
	private void example() {
		if (there()) return;
		float k = Ui.k(), sw = Ui.width() * k, sh = Ui.height() * k;
		wide = board ? 92 : 182;
		high = board ? 78 : 15;
		left = board ? sw - wide : (sw - wide) / 2;
		top = board ? (sh - high) / 2 : 3;
	}

	/** From here on Minecraft draws it in its place; pair with popMatrix. */
	public void begin(GuiGraphicsExtractor g, float left, float top, float wide, float high) {
		this.left = left;
		this.top = top;
		this.wide = wide;
		this.high = high;
		seen = System.nanoTime();
		g.pose().pushMatrix();
		float s = scale.get(), k = Ui.k();
		if (!moved() && s == 1) return;
		g.pose().translate(Ui.snap(left(Ui.width())) * k, Ui.snap(top(Ui.height())) * k);
		g.pose().scale(s, s);
		g.pose().translate(-left, -top);
	}

	public float high() {
		return high;
	}

	public void high(float high) {
		this.high = high;
	}

	@Override
	public float width() {
		example();
		return wide / Ui.k();
	}

	@Override
	public float height() {
		example();
		return high / Ui.k();
	}

	/** In its usual place the scoreboard keeps to the right edge and the boss bars to the top while they grow. */
	@Override
	public float left(float sw) {
		if (moved()) return super.left(sw);
		float w = width(), s = scale.get();
		return HudLayer.clamp(left / Ui.k() + w * (1 - s) * (board ? 1 : 0.5f), sw - w * s);
	}

	@Override
	public float top(float sh) {
		if (moved()) return super.top(sh);
		float h = height(), s = scale.get();
		return HudLayer.clamp(top / Ui.k() + h * (1 - s) * (board ? 0.5f : 0), sh - h * s);
	}

	/** Minecraft draws the real one. */
	@Override
	public boolean visible() {
		return false;
	}

	@Override
	public boolean placeable() {
		return !hide.get();
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		if (there()) return;
		float w = width(), h = height();
		String title = dev.nyxclient.ui.Lang.tr(name.getString());
		Text.draw(g, Face.SEMIBOLD, 8, title, (w - Text.width(Face.SEMIBOLD, 8, title, 0)) / 2, board ? 5 : 0, Anim.white(0.9f), 0);
		if (!board) {
			Glass.fill(g, 0, h - 5, w, 4, 2, Anim.white(0.2f));
			Glass.fill(g, 0, h - 5, w * 0.7f, 4, 2, Anim.white(0.9f));
			return;
		}
		box(g, w, h);
		for (int i = 0; i < 5; i++) Glass.fill(g, 7, 21 + i * (h - 25) / 5, w * (0.45f + 0.35f * (i * 3 % 5) / 5), 3, 1.5f, Anim.white(0.35f));
	}
}
