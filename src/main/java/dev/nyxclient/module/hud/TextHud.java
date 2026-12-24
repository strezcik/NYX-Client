package dev.nyxclient.module.hud;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.module.HudModule;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** A one-line HUD element: an icon and a short text in a glass pill. */
public abstract class TextHud extends HudModule {
	static final float H = 18, PAD = 7, SIZE = 8.5f, ICON = 10;
	public final Setting.Toggle icon = add(new Setting.Toggle("icon", "Show icon", true));
	private static final int SAMPLES = 30;
	private final char glyph;
	private Setting.@Nullable Toggle graph;
	private final float[] samples = new float[SAMPLES];
	private int next;
	private long lastSample;

	private final @Nullable String[] made = new String[2];
	private final long[] madeAt = new long[2];

	protected TextHud(String id, String name, String description, char glyph, float x, float y, boolean on) {
		super(id, name, description, x, y, on);
		this.glyph = glyph;
	}

	/** What to show; null hides the element (outside the editor). */
	protected abstract @Nullable String text(boolean preview);

	/** Adds a small live graph of sample() next to the text; call from the constructor. */
	protected final void graphed() {
		graph = add(new Setting.Toggle("graph", "Live graph", true));
	}

	/** The number the graph plots. */
	protected float sample() {
		return 0;
	}

	/** A picture to show instead of the glyph. */
	protected @Nullable Identifier image() {
		return null;
	}

	private float graphW() {
		return graph != null && graph.get() ? SAMPLES + 6 : 0;
	}

	/** Asked for several times a frame, but no number here has to change more than 30 times a second. */
	private @Nullable String current(boolean preview) {
		int i = preview ? 1 : 0;
		long now = System.nanoTime();
		if (madeAt[i] == 0 || now - madeAt[i] > 33_000_000) {
			String t = text(preview);
			made[i] = t == null ? null : Lang.tr(t);
			madeAt[i] = now;
		}
		return made[i];
	}

	@Override
	public boolean visible() {
		return current(false) != null;
	}

	private String shown(boolean preview) {
		String t = current(preview);
		return t == null ? "" : t;
	}

	@Override
	public float width() {
		return PAD * 2 + (icon.get() ? ICON + 5 : 0) + Text.width(Face.SEMIBOLD, SIZE, shown(true), 0) + graphW();
	}

	@Override
	public float height() {
		return H;
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		String t = shown(preview);
		float w = PAD * 2 + (icon.get() ? ICON + 5 : 0) + Text.width(Face.SEMIBOLD, SIZE, t, 0) + graphW();
		box(g, w, H);
		float x = PAD;
		if (icon.get()) {
			Identifier image = image();
			if (image != null) Glass.image(g, image, x, H / 2f - ICON / 2f, ICON, ICON, 2, Anim.white(1f));
			else Text.icon(g, glyph, ICON, x + ICON / 2f, H / 2f, Anim.white(0.6f));
			x += ICON + 5;
		}
		Text.draw(g, Face.SEMIBOLD, SIZE, t, x, H / 2f - SIZE * 0.6f, Anim.white(0.95f), 0);
		if (graphW() > 0) graph(g, w - PAD - SAMPLES);
	}

	private void graph(GuiGraphicsExtractor g, float x) {
		long now = System.currentTimeMillis();
		if (now - lastSample >= 250) {
			lastSample = now;
			samples[next] = sample();
			next = (next + 1) % SAMPLES;
		}
		float max = 1;
		for (float v : samples) max = Math.max(max, v);
		for (int i = 0; i < SAMPLES; i++) {
			float h = Math.max(0.5f, 10 * samples[(next + i) % SAMPLES] / max);
			Glass.fill(g, x + i, 14 - h, 0.7f, h, 0, Anim.white(0.25f + 0.5f * i / SAMPLES));
		}
	}
}
