package dev.nyxclient.ui;

import dev.nyxclient.Calc;
import dev.nyxclient.mixin.ChatAccess;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import org.jspecify.annotations.Nullable;

/** Nyx Chat's times, repeats, highlights, tabs, copying and calculator; plus Auto GG. */
public final class ChatExtras {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
	private static final String[] TABS = {"All", "Players", "Server", "Mentions"};
	private static int tab;
	private static String last = "";
	private static int repeats;
	private static long ggAt, ggLast;

	private ChatExtras() {
	}

	/** Every new chat line passes here before it is shown. */
	public static Component incoming(Component c, GuiMessageSource source) {
		String raw = c.getString();
		if (source != GuiMessageSource.SYSTEM_CLIENT) checkGg(raw);
		// Viewers read the same chat, so it stays as the game writes it.
		if (!Modules.CHAT.enabled() || StreamGuard.on()) return c;
		Component out = c;
		if (source != GuiMessageSource.SYSTEM_CLIENT && mentions(raw)) {
			out = highlight(c);
			if (Modules.CHAT_SOUND.get()) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2f));
		}
		ChatAccess chat = (ChatAccess) Minecraft.getInstance().gui.hud.getChat();
		if (Modules.CHAT_STACK.get() && raw.equals(last) && !raw.isBlank() && !chat.nyx$all().isEmpty()) {
			repeats++;
			GuiMessage old = chat.nyx$all().removeFirst();
			chat.nyx$lines().removeIf(l -> l.parent() == old);
			out = out.copy().append(Component.literal("  x" + repeats).withStyle(ChatFormatting.GRAY));
		} else {
			last = raw;
			repeats = 1;
		}
		if (Modules.CHAT_TIME.get()) {
			out = Component.empty().append(Component.literal(LocalTime.now().format(TIME) + "  ").withStyle(ChatFormatting.GRAY)).append(out);
		}
		return out;
	}

	private static List<String> words() {
		List<String> words = new ArrayList<>(Modules.CHAT_WORDS.list());
		if (Modules.CHAT_NAME.get()) words.add(Minecraft.getInstance().getUser().getName().toLowerCase(Locale.ROOT));
		return words;
	}

	/** Only what was said counts, not who said it, so your own lines don't ping you. */
	private static boolean mentions(String raw) {
		String said = raw.toLowerCase(Locale.ROOT);
		for (int i = 0; i < Math.min(said.length(), 60); i++) {
			if (">:»]".indexOf(said.charAt(i)) >= 0) {
				said = said.substring(i + 1);
				break;
			}
		}
		for (String w : words()) if (said.contains(w)) return true;
		return false;
	}

	private static Component highlight(Component c) {
		MutableComponent out = Component.empty();
		List<String> words = words();
		c.visit((style, text) -> {
			String low = text.toLowerCase(Locale.ROOT);
			int from = 0;
			// A few letters change length in lower case; leave such text alone.
			while (from < text.length() && low.length() == text.length()) {
				int at = -1, len = 0;
				for (String w : words) {
					int i = low.indexOf(w, from);
					if (i >= 0 && (at < 0 || i < at)) {
						at = i;
						len = w.length();
					}
				}
				if (at < 0) break;
				out.append(Component.literal(text.substring(from, at)).withStyle(style));
				out.append(Component.literal(text.substring(at, at + len)).withStyle(style.withColor(0xFFE27A).withBold(true)));
				from = at + len;
			}
			out.append(Component.literal(text.substring(from)).withStyle(style));
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	/** False hides the line on the current tab; it stays in the history. */
	public static boolean shown(GuiMessage m) {
		if (!tabs()) return true;
		return switch (tab) {
			case 1 -> m.source() == GuiMessageSource.PLAYER;
			case 2 -> m.source() != GuiMessageSource.PLAYER;
			case 3 -> mentions(m.content().getString().replaceFirst("^\\d\\d:\\d\\d {2}", ""));
			default -> true;
		};
	}

	private static boolean tabs() {
		return Modules.CHAT.enabled() && Modules.CHAT_TABS.get();
	}

	private static float tabWidth(int i) {
		return Text.width(Face.SEMIBOLD, 6.5f, Lang.tr(TABS[i]), 0) + 10;
	}

	/** The tab row, or the calculator's answer in its place, over the chat bar. */
	public static void draw(GuiGraphicsExtractor g, int h, int mx, int my, String typed) {
		float o = NyxChat.OPEN.get(), x = 2, y = h - 29;
		String answer = answer(typed);
		if (answer != null) {
			float w = Text.width(Face.SEMIBOLD, 7.5f, answer, 0) + 12;
			Glass.fill(g, x, y - 1, w, 13, 5, Anim.alpha(o * 0.9f) << 24 | 0x0D0D10);
			Glass.stroke(g, x, y - 1, w, 13, 5, Anim.white(o * 0.25f));
			Text.draw(g, Face.SEMIBOLD, 7.5f, answer, x + 6, y + 0.8f, Anim.white(o), 0);
			return;
		}
		// The command list opens where the tabs are.
		if (!tabs() || typed.startsWith("/")) return;
		for (int i = 0; i < TABS.length; i++) {
			float w = tabWidth(i);
			boolean hover = Ui.inside(mx, my, x, y, w, 11), on = i == tab;
			Glass.fill(g, x, y, w, 11, 5.5f, on ? Palette.accent(o * 0.95f) : Anim.alpha(o * 0.72f) << 24 | 0x0B0B0E);
			if (!on) Glass.stroke(g, x, y, w, 11, 5.5f, Anim.white(o * (hover ? 0.4f : 0.16f)));
			Text.draw(g, Face.SEMIBOLD, 6.5f, Lang.tr(TABS[i]), x + 5, y + 1.6f, on ? Anim.alpha(o) << 24 | 0x0B0B0E : Anim.white(o * (hover ? 1f : 0.7f)), 0);
			x += w + 3;
		}
	}

	private static void tab(int i) {
		tab = i;
		var chat = Minecraft.getInstance().gui.hud.getChat();
		chat.resetChatScroll();
		((ChatAccess) chat).nyx$refresh();
	}

	public static boolean click(int h, double mx, double my, String typed) {
		if (!tabs() || typed.startsWith("/")) return false;
		float x = 2;
		for (int i = 0; i < TABS.length; i++) {
			float w = tabWidth(i);
			if (Ui.inside(mx, my, x, h - 29, w, 11)) {
				tab(i);
				return true;
			}
			x += w + 3;
		}
		return false;
	}

	/** Right click copies the whole message under the mouse. */
	public static boolean copy(int h, double mx, double my) {
		Minecraft mc = Minecraft.getInstance();
		var component = mc.gui.hud.getChat();
		if (!Modules.CHAT.enabled() || !Modules.CHAT_COPY.get() || mx > ChatComponent.getWidth(mc.options.chatWidth().get()) + 8) return false;
		ChatAccess chat = (ChatAccess) component;
		double scale = mc.options.chatScale().get();
		int entry = (int) (9 * (mc.options.chatLineSpacing().get() + 1));
		int i = Mth.floor((Mth.floor((h - 40) / scale) - my / scale) / entry);
		if (i < 0 || i >= component.getLinesPerPage() || i + chat.nyx$scroll() >= chat.nyx$lines().size()) return false;
		mc.keyboardHandler.setClipboard(chat.nyx$lines().get(i + chat.nyx$scroll()).parent().content().getString());
		mc.gui.hud.setOverlayMessage(Component.literal(Lang.tr("Message copied")), false);
		return true;
	}

	/** "=" starts a sum or a coordinate conversion; null when it isn't one. */
	public static @Nullable String answer(String typed) {
		if (!Modules.CHAT.enabled() || !Modules.CHAT_CALC.get() || !typed.startsWith("=")) return null;
		String q = typed.substring(1).strip();
		var p = Minecraft.getInstance().player;
		String[] w = q.split("[ ,]+");
		boolean toNether = w[0].equalsIgnoreCase("nether"), toOver = w[0].equalsIgnoreCase("overworld");
		if (toNether || toOver) {
			try {
				double x = w.length > 2 ? Double.parseDouble(w[1]) : p == null ? 0 : CoordSpoof.x(p.getBlockX());
				double z = w.length > 2 ? Double.parseDouble(w[w.length - 1]) : p == null ? 0 : CoordSpoof.z(p.getBlockZ());
				double f = toNether ? 1 / 8.0 : 8;
				return Lang.tr(toNether ? "Nether" : "Overworld") + "  " + Mth.floor(x * f) + "  " + Mth.floor(z * f);
			} catch (NumberFormatException e) {
				return null;
			}
		}
		String v = Calc.eval(q);
		return v == null ? null : q + " = " + v;
	}

	/** True when the line was a question for Nyx, so it must not be sent. */
	public static boolean submitted(String msg) {
		String a = answer(msg);
		if (a == null) return false;
		Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal(a));
		return true;
	}

	private static void checkGg(String raw) {
		long now = System.currentTimeMillis();
		if (!Modules.AUTO_GG.enabled() || now - ggLast < 15000) return;
		String low = raw.toLowerCase(Locale.ROOT);
		for (String w : Modules.GG_WORDS.list()) {
			if (!low.contains(w)) continue;
			ggLast = now;
			ggAt = now + Math.round(Modules.GG_DELAY.get() * 1000);
			return;
		}
	}

	public static void tick() {
		// Without tabs nothing may stay hidden.
		if (tab != 0 && !tabs()) tab(0);
		if (ggAt == 0 || System.currentTimeMillis() < ggAt) return;
		ggAt = 0;
		say(Modules.GG_TEXT.get());
	}

	/** Sends a chat message, or a command when it starts with a slash. */
	public static void say(String text) {
		var p = Minecraft.getInstance().player;
		String t = StringUtil.trimChatMessage(text.strip());
		if (p == null || t.isEmpty()) return;
		if (t.startsWith("/")) p.connection.sendCommand(t.substring(1));
		else p.connection.sendChat(t);
	}
}
