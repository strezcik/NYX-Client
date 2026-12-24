package dev.nyxclient.screen.menu;

import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/**
 * A text field drawn by Nyx. Editing (cursor keys, clipboard, word jumps, selection) is
 * vanilla's EditBox, kept off screen; only the look is Nyx's.
 */
public final class TextInput {
	private final EditBox box;
	private final String placeholder;
	private final char icon;
	private final Anim focusAnim = new Anim(16f, 0f, Anim.Kind.HOVER);
	private final Anim caretX = new Anim(30f, 0f, Anim.Kind.HOVER);
	private boolean focused;
	private long lastEdit;

	public TextInput(String placeholder, char icon, int maxLength) {
		this.box = new EditBox(Minecraft.getInstance().font, 0, 0, 100, 20, Component.literal(placeholder));
		this.box.setMaxLength(maxLength);
		this.placeholder = placeholder;
		this.icon = icon;
	}

	public String value() {
		return box.getValue();
	}

	public void setValue(String v) {
		box.setValue(v);
	}

	public boolean focused() {
		return focused;
	}

	public void setFocused(boolean f) {
		focused = f;
		box.setFocused(f);
	}

	public boolean keyPressed(KeyEvent event) {
		if (!focused) return false;
		String before = box.getValue();
		int cursor = box.getCursorPosition();
		boolean used = box.keyPressed(event);
		if (!before.equals(box.getValue()) || cursor != box.getCursorPosition()) lastEdit = System.currentTimeMillis();
		return used;
	}

	public boolean charTyped(CharacterEvent event) {
		if (!focused) return false;
		lastEdit = System.currentTimeMillis();
		return box.charTyped(event);
	}

	/** Draws the field; returns nothing, the caller adds the click area. */
	public void draw(GuiGraphicsExtractor g, float x, float y, float w, float h, float t, boolean hovered) {
		float f = focusAnim.to(focused ? 1f : 0f).get();
		float r = h / 2f;
		Glass.fill(g, x, y, w, h, r, Anim.white(t * (0.05f + 0.02f * (hovered ? 1 : 0) + 0.03f * f)));
		Glass.stroke(g, x, y, w, h, r, Anim.white(t * (0.12f + 0.22f * f)));
		float tx = x + 12;
		if (icon != 0) {
			dev.nyxclient.ui.text.Text.icon(g, icon, 13, x + 17, y + h / 2f, Anim.white(t * (0.45f + 0.3f * f)));
			tx = x + 31;
		}
		float room = x + w - 12 - tx;
		String v = box.getValue();
		float ty = y + h / 2f - 5.5f;
		if (v.isEmpty()) {
			Ui.text(g, Type.small(placeholder), tx, ty + 0.5f, Anim.white(t * 0.38f));
		}
		// Long values scroll so the caret stays in view.
		int cursor = Math.min(box.getCursorPosition(), v.length());
		float caret = Ui.textWidth(Type.SMALL.raw(v.substring(0, cursor)));
		float scroll = Math.max(0, caret - room + 2);
		g.enableScissor(Math.round(tx - 1), Math.round(y), Math.round(tx + room + 1), Math.round(y + h));
		if (!v.isEmpty()) Ui.text(g, Type.SMALL.raw(v), tx - scroll, ty + 0.5f, Anim.white(t * 0.95f));
		if (focused) {
			float cx = caretX.to(tx + caret - scroll).get();
			// Solid while typing, then a soft blink.
			long since = System.currentTimeMillis() - lastEdit;
			float blink = since < 500 ? 1f : 0.5f + 0.5f * (float) Math.cos((since - 500) / 1000.0 * Math.PI * 2);
			Glass.fill(g, cx, y + h / 2f - 5, 1f, 10, 0.5f, Anim.white(t * f * blink));
		}
		g.disableScissor();
	}
}
