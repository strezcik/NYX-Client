package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.text.Text;
import java.util.function.Consumer;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

/**
 * Chat in Nyx style. Vanilla still lays out, wraps and hit-tests every line; this only changes
 * how it is drawn: one glass panel instead of a strip per line, new lines rise in, scrolling glides.
 */
public final class NyxChat {
	private static final float LINE = 9f;
	/** Set while vanilla draws the chat (not while it only measures clickable text). */
	public static @Nullable GuiGraphicsExtractor drawing;
	/** How far the lines still sit below their place after a new message, in lines (1 -> 0). */
	private static final Anim RISE = new Anim(7f, 0f);
	/** Scroll glide, in lines. */
	private static final Anim SCROLL = new Anim(11f, 0f);
	/** The chat bar opening. */
	public static final Anim OPEN = new Anim(9f, 0f);
	private static final Anim TOP = new Anim(16f, Float.NaN);
	private static final char SEND = '';

	private NyxChat() {
	}

	private static boolean on(Setting.Toggle part) {
		return VanillaStyle.on(Modules.CHAT, part);
	}

	/** Glass instead of Minecraft's flat strips. */
	public static boolean look() {
		return on(Modules.CHAT_LOOK);
	}

	public static boolean font() {
		return on(Modules.CHAT_FONT);
	}

	/** Whether the command list and its hints on this screen are glass; command blocks have them too. */
	public static boolean look(@Nullable Screen screen) {
		return screen instanceof ChatScreen ? look() : VanillaStyle.styles(screen);
	}

	public static void open() {
		OPEN.snap(on(Modules.CHAT_MOVE) ? 0f : 1f).to(1f);
	}

	public static void newMessage() {
		if (on(Modules.CHAT_MOVE)) RISE.snap(1f).to(0f);
	}

	public static void scrolled(int lines) {
		if (lines != 0 && on(Modules.CHAT_MOVE)) SCROLL.snap(SCROLL.get() - lines).to(0f);
	}

	/** The chat bar: a glass pill that rises as chat opens, with a send glyph at its end. */
	public static void inputBar(GuiGraphicsExtractor g, int w, int h) {
		float o = OPEN.get();
		float y = h - 15 + (1f - o) * 16f;
		Glass.glow(g, 2, y + 2, w - 4, 14, 6, 8, Anim.alpha(o * 0.3f) << 24);
		Glass.fill(g, 2, y, w - 4, 14, 6, Anim.alpha(o * 0.72f) << 24 | 0x0B0B0E);
		Glass.stroke(g, 2, y, w - 4, 14, 6, Anim.white(o * 0.16f));
		Text.icon(g, SEND, 8, w - 12, y + 7, Anim.white(o * (sendHover ? 0.95f : 0.5f)));
	}

	/** Set by ChatScreenMixin while the mouse is over the send glyph. */
	public static boolean sendHover;
	/** Text sits this far in from the panel's left edge. */
	private static final float PAD = 3f;

	private static @Nullable Access current;

	public static ChatComponent.ChatGraphicsAccess wrap(ChatComponent.ChatGraphicsAccess inner, GuiGraphicsExtractor g) {
		return current = new Access(inner, g);
	}

	/** End of the chat pass: lift the panel's clip. */
	public static void finish() {
		if (current != null && current.scissor) current.g.disableScissor();
		current = null;
	}

	private static final class Access implements ChatComponent.ChatGraphicsAccess {
		private final ChatComponent.ChatGraphicsAccess inner;
		private final GuiGraphicsExtractor g;
		private float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE, alpha;
		private boolean flushed;
		private int fills, messages;
		private final float rise = RISE.get(), scroll = SCROLL.get();

		Access(ChatComponent.ChatGraphicsAccess inner, GuiGraphicsExtractor g) {
			this.inner = inner;
			this.g = g;
		}

		@Override
		public void updatePose(Consumer<Matrix3x2f> updater) {
			inner.updatePose(updater);
		}

		@Override
		public void fill(int ax, int ay, int bx, int by, int color) {
			if (!flushed) {
				// Line backgrounds: gather them into one panel.
				x0 = Math.min(x0, Math.min(ax, bx) + 2);
				x1 = Math.max(x1, Math.max(ax, bx) + PAD);
				y0 = Math.min(y0, Math.min(ay, by));
				y1 = Math.max(y1, Math.max(ay, by));
				alpha = Math.max(alpha, (color >>> 24) / 255f);
				fills++;
				return;
			}
			// After the text only the scrollbar is drawn: a slim pill.
			if (bx > ax) Glass.fill(g, ax, Math.min(ay, by), 2, Math.abs(by - ay), 1, Anim.white((color >>> 24) / 255f * 0.8f));
		}

		private void flush() {
			if (flushed) return;
			flushed = true;
			if (fills == 0 || alpha <= 0.002f) return;
			float top = y0 + rise * LINE;
			if (!on(Modules.CHAT_MOVE) || Float.isNaN(TOP.get()) || Math.abs(TOP.target() - y0) > LINE * 6) TOP.snap(top);
			// The top edge eases to its place as lines arrive or fade away.
			float t = Math.min(TOP.to(y0).get(), y1 - 2) - 1;
			float r = Math.min(6f, (y1 - t) / 2f);
			Glass.fill(g, x0, t, x1 - x0, y1 - t, r, Anim.alpha(alpha * 1.05f) << 24 | 0x141418);
			Glass.stroke(g, x0, t, x1 - x0, y1 - t, r, Anim.white(alpha * 0.3f));
			panelTop = t;
		}

		private boolean scissor;
		private float panelTop = -Float.MAX_VALUE;

		@Override
		public boolean handleMessage(int textTop, float opacity, FormattedCharSequence message) {
			flush();
			boolean newest = messages++ == fills - 1;
			float dy = (rise + scroll) * LINE;
			float dx = PAD + (newest ? -18f * rise : 0f);
			if (newest) opacity *= 1f - rise;
			// Chat text ignores clips, so a line sliding past the panel's edge fades out there instead.
			float lineTop = textTop + dy;
			opacity *= Anim.clamp01(Math.min(lineTop + LINE - panelTop, y1 + 1 - lineTop) / LINE);
			if (opacity <= 0.01f) return false;
			inner.updatePose(p -> p.translate(dx, dy));
			boolean hovered = inner.handleMessage(textTop, opacity, message);
			inner.updatePose(p -> p.translate(-dx, -dy));
			return hovered;
		}

		@Override
		public void handleTag(int ax, int ay, int bx, int by, float opacity, GuiMessageTag tag) {
			flush();
			inner.handleTag(ax, ay, bx, by, opacity, tag);
		}

		@Override
		public void handleTagIcon(int left, int bottom, boolean forceVisible, GuiMessageTag tag, GuiMessageTag.Icon icon) {
			inner.handleTagIcon(left, bottom, forceVisible, tag, icon);
		}
	}
}
