package dev.nyxclient.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import dev.nyxclient.ui.text.Text;

/**
 * Nyx draws in its own units instead of Minecraft's GUI scale: one unit is window height / 540
 * screen pixels (2 at 1080p). Menus therefore look the same at every GUI scale.
 */
public final class Ui {
	private Ui() {
	}

	/** Screen pixels per Nyx unit. */
	public static float ppu() {
		// Not rounded: shapes and text are drawn from distance fields, so any density stays sharp.
		return Math.max(1f, Minecraft.getInstance().getWindow().getHeight() / 540f);
	}

	/** Minecraft GUI units per Nyx unit. */
	public static float k() {
		return ppu() / (float) Minecraft.getInstance().getWindow().getGuiScale();
	}

	public static float width() {
		return Minecraft.getInstance().getWindow().getWidth() / (float) ppu();
	}

	public static float height() {
		return Minecraft.getInstance().getWindow().getHeight() / (float) ppu();
	}

	/** Switches the pose to Nyx units; pair with g.pose().popMatrix(). */
	public static void push(GuiGraphicsExtractor g) {
		g.pose().pushMatrix();
		g.pose().scale(k(), k());
	}

	public static float textWidth(Component text) {
		Type.Style st = Type.of(text);
		return Text.width(st.face(), st.size(), text.getString(), 0);
	}

	public static void text(GuiGraphicsExtractor g, Component text, float x, float y, int argb) {
		Type.Style st = Type.of(text);
		Text.draw(g, st.face(), st.size(), text.getString(), x, y + st.shift(), argb, 0);
	}

	/** Draws text cut to maxWidth with an ellipsis. */
	public static void textClipped(GuiGraphicsExtractor g, Component text, float x, float y, float maxWidth, int argb) {
		Type.Style st = Type.of(text);
		Text.draw(g, st.face(), st.size(), Text.fit(st.face(), st.size(), text.getString(), maxWidth), x, y + st.shift(), argb, 0);
	}

	/** Rounds to a whole screen pixel so glyphs land on the pixel grid and stay sharp. */
	public static float snap(float v) {
		float p = ppu();
		return Math.round(v * p) / p;
	}

	public static boolean inside(double mx, double my, float x, float y, float w, float h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}
}
