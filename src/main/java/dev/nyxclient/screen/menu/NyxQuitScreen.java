package dev.nyxclient.screen.menu;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The goodbye: the wordmark and "Quitting" fade in on black, fade out, a beat of black, then the game closes. */
public final class NyxQuitScreen extends Screen {
	private static final float IN = 0.45f, HOLD = 1.3f, OUT = 1.8f, CLOSE = 2.3f;
	private final long start = System.nanoTime();
	private boolean stopping;

	public NyxQuitScreen() {
		super(Component.literal("Quitting"));
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		float s = (System.nanoTime() - start) / 1e9f;
		if (s >= CLOSE && !stopping) {
			stopping = true;
			minecraft.stop();
		}
		float alpha = s < IN ? s / IN : s < HOLD ? 1f : 1f - Anim.clamp01((s - HOLD) / (OUT - HOLD));
		alpha = alpha * alpha * (3f - 2f * alpha);
		Ui.push(g);
		float w = Ui.width(), h = Ui.height();
		Glass.fill(g, 0, 0, w, h, 0, 0xFF000000);
		float size = 72, tracking = 0.16f;
		float mw = Text.width(Face.DISPLAY_BOLD, size, "NYX", tracking);
		float rise = (1f - alpha) * 6f;
		Text.draw(g, Face.DISPLAY_BOLD, size, "NYX", w / 2f - mw / 2f, h / 2f - size * 0.75f + rise, Anim.white(alpha), tracking);
		String quitting = Lang.tr("QUITTING");
		float qw = Text.width(Face.MEDIUM, 9f, quitting, 0.4f);
		Text.draw(g, Face.MEDIUM, 9f, quitting, w / 2f - qw / 2f, h / 2f + size * 0.42f + rise, Anim.white(alpha * 0.5f), 0.4f);
		g.pose().popMatrix();
	}
}
