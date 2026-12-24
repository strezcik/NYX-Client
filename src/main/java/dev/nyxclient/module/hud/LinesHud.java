package dev.nyxclient.module.hud;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.module.HudModule;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A HUD element made of rows: a dim label on the left, its value after it. */
abstract class LinesHud extends HudModule {
	private static final float PAD = 8, ROW = 12, SIZE = 8f, LABEL = 34;

	record Line(String label, String value) {
	}

	protected LinesHud(String id, String name, String description, float x, float y) {
		super(id, name, description, x, y, false);
	}

	protected abstract List<Line> lines(boolean preview);

	@Override
	public float width() {
		float w = 60;
		for (Line l : lines(true)) w = Math.max(w, LABEL + Text.width(Face.SEMIBOLD, SIZE, Lang.tr(l.value), 0));
		return w + PAD * 2;
	}

	@Override
	public float height() {
		return lines(true).size() * ROW + PAD * 2 - 4;
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		box(g, width(), height());
		float y = PAD - 1;
		for (Line l : lines(preview)) {
			Text.draw(g, Face.MEDIUM, 7f, Lang.tr(l.label), PAD, y + 0.8f, Anim.white(0.5f), 0);
			Text.draw(g, Face.SEMIBOLD, SIZE, Lang.tr(l.value), PAD + LABEL, y, Anim.white(0.95f), 0);
			y += ROW;
		}
	}
}
