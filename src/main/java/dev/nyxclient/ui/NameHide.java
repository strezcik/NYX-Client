package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** Name Hide: wherever your name would be drawn, something else is. Only what you see changes, never what is sent. */
public final class NameHide {
	private NameHide() {
	}

	public static boolean on() {
		return Modules.NAME_HIDE.enabled();
	}

	private static String real() {
		return Minecraft.getInstance().getUser().getName();
	}

	private static String shown() {
		String s = Modules.NAME_HIDE_AS.get().strip();
		return s.isEmpty() ? "Player" : s;
	}

	public static String text(String text) {
		if (!on()) return text;
		String real = real(), shown = shown();
		int at = find(text, real, shown, 0);
		if (at < 0) return text;
		StringBuilder out = new StringBuilder();
		int from = 0;
		for (; at >= 0; at = find(text, real, shown, from)) {
			out.append(text, from, at).append(shown);
			from = at + real.length();
		}
		return out.append(text, from, text.length()).toString();
	}

	/** The next place where the name stands as a word of its own, and not already inside what replaces it. */
	private static int find(String text, String real, String shown, int from) {
		int n = real.length(), inside = indexOf(shown, real, 0);
		if (n == 0) return -1;
		for (int i = indexOf(text, real, from); i >= 0; i = indexOf(text, real, i + 1)) {
			if (i > 0 && letter(text.charAt(i - 1)) && !(i > 1 && text.charAt(i - 2) == '§') || i + n < text.length() && letter(text.charAt(i + n))) continue;
			if (inside >= 0 && i >= inside && text.startsWith(shown, i - inside)) continue;
			return i;
		}
		return -1;
	}

	private static int indexOf(String text, String word, int from) {
		for (int i = from; i <= text.length() - word.length(); i++) {
			if (text.regionMatches(true, i, word, 0, word.length())) return i;
		}
		return -1;
	}

	private static boolean letter(char c) {
		return c == '_' || c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
	}

	/** The same for text with colors: the new letters take over those of the old ones. */
	public static FormattedCharSequence text(FormattedCharSequence text) {
		if (!on()) return text;
		StringBuilder plain = new StringBuilder();
		text.accept((i, style, cp) -> {
			// One char per letter, so places match.
			plain.append(cp < 0x10000 ? (char) cp : '?');
			return true;
		});
		String s = plain.toString(), real = real(), shown = shown();
		if (find(s, real, shown, 0) < 0) return text;
		List<Style> styles = new ArrayList<>(s.length());
		int[] cps = new int[s.length()];
		text.accept((i, style, cp) -> {
			cps[styles.size()] = cp;
			styles.add(style);
			return true;
		});
		List<Style> outStyles = new ArrayList<>();
		List<Integer> out = new ArrayList<>();
		int[] name = shown.codePoints().toArray();
		int next = find(s, real, shown, 0);
		for (int i = 0; i < cps.length; i++) {
			if (i == next) {
				for (int c = 0; c < name.length; c++) {
					out.add(name[c]);
					outStyles.add(styles.get(i + c * real.length() / name.length));
				}
				i += real.length() - 1;
				next = find(s, real, shown, i + 1);
				continue;
			}
			out.add(cps[i]);
			outStyles.add(styles.get(i));
		}
		return sink -> {
			for (int i = 0; i < out.size(); i++) {
				if (!sink.accept(i, outStyles.get(i), out.get(i))) return false;
			}
			return true;
		};
	}
}
