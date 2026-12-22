package dev.nyxclient.screen;

import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A full-width glass row. A real button underneath, so keyboard navigation and narration still work. */
public final class GlassRow extends AbstractButton {
	private final Component label;
	private final boolean danger;
	private final Supplier<Float> visibility;
	private final Consumer<GlassRow> action;
	private final Anim hover = new Anim(16f, 0f, Anim.Kind.HOVER);
	private final Anim press = new Anim(22f, 0f, Anim.Kind.HOVER);

	public GlassRow(int x, int y, int w, int h, Component message, boolean danger, Supplier<Float> visibility, Consumer<GlassRow> action) {
		super(x, y, w, h, message);
		this.label = Type.body(message);
		this.danger = danger;
		this.visibility = visibility;
		this.action = action;
	}

	@Override
	public void onPress(InputWithModifiers input) {
		press.to(1f);
		action.accept(this);
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		float vis = visibility.get();
		if (vis <= 0.01f) return;
		float h = hover.to(active && isHoveredOrFocused() ? 1f : 0f).get();
		float p = press.get();
		if (p >= 0.99f) press.to(0f);

		float x = getX(), y = getY(), w = getWidth(), ht = getHeight();
		float shrink = p * 1.5f;
		// Danger rows stay neutral until hovered, then warm slightly.
		int rgb = danger ? lerpRgb(0xFFFFFF, 0xFF8A80, h) : 0xFFFFFF;
		Glass.fill(g, x + shrink, y + shrink, w - shrink * 2, ht - shrink * 2, 6f, Anim.alpha(vis * (0.055f + 0.065f * h)) << 24 | rgb);
		Glass.stroke(g, x + shrink, y + shrink, w - shrink * 2, ht - shrink * 2, 6f, Anim.alpha(vis * (0.10f + 0.14f * h)) << 24 | 0xFFFFFF);

		int textColor = Anim.alpha(vis * (0.80f + 0.20f * h)) << 24 | (danger ? lerpRgb(0xFFFFFF, 0xFFB4AC, h) : 0xFFFFFF);
		// This widget lives in GUI units; Nyx text is laid out in Nyx units.
		float k = Ui.k();
		Ui.push(g);
		Ui.text(g, label, (x + 10 + 2.5f * h) / k, (y + ht / 2f) / k - 5.5f, textColor);
		g.pose().popMatrix();
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}

	private static int lerpRgb(int from, int to, float t) {
		int r = Math.round(((from >> 16) & 255) + (((to >> 16) & 255) - ((from >> 16) & 255)) * t);
		int gr = Math.round(((from >> 8) & 255) + (((to >> 8) & 255) - ((from >> 8) & 255)) * t);
		int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
		return r << 16 | gr << 8 | b;
	}
}
