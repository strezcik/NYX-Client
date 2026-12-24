package dev.nyxclient.ui;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.nyxclient.module.Modules;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Nyx's own texts in other languages, looked up by the English one. What is saved stays English.
 * "#" in a translation file stands for any number, so "12 modules" needs only one entry.
 */
public final class Lang {
	/** As in the "Language" setting, after its first option. */
	private static final String[] NAMES = {"English", "Deutsch", "Türkçe", "Italiano", "Español"}, CODES = {"en", "de", "tr", "it", "es"}, MINECRAFT = {"en_us", "de_de", "tr_tr", "it_it", "es_es"};
	private static volatile Map<String, String> words = Map.of();
	/** Answers already worked out; texts with numbers in them come in endless versions, so it is emptied now and then. */
	private static final Map<String, String> KNOWN = new ConcurrentHashMap<>();
	private static final Pattern NUMBER = Pattern.compile("\\d+(?:[.,:]\\d+)*"), BETWEEN = Pattern.compile(" {2,3}[\u00b7|] {2,3}| \u00b7 |: {2}| {3}");
	private static volatile int now;
	private static int chosen = -1;

	private Lang() {
	}

	/** The language in use, in its own words. */
	public static String current() {
		return NAMES[now];
	}

	public static void tick(Minecraft mc) {
		int choice = Modules.INTERFACE.language.index(), want = choice - 1;
		// Only at the moment of choosing: whoever changes it in Minecraft's own menu later keeps that.
		if (chosen >= 0 && choice != chosen && choice > 0 && Modules.INTERFACE.everywhere.get() && !mc.options.languageCode.startsWith(CODES[want] + "_")) {
			mc.options.languageCode = MINECRAFT[want];
			mc.getLanguageManager().setSelected(MINECRAFT[want]);
			mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
			mc.options.save();
		}
		chosen = choice;
		if (want < 0) {
			want = 0;
			String code = mc.options.languageCode;
			for (int i = 1; i < CODES.length; i++) if (code.startsWith(CODES[i] + "_")) want = i;
		}
		if (want == now) return;
		words = load(CODES[want]);
		now = want;
		KNOWN.clear();
	}

	private static Map<String, String> load(String code) {
		if (code.equals("en")) return Map.of();
		Map<String, String> out = new HashMap<>();
		// Nyx+ brings a second file for what only it has.
		for (String file : new String[] {code, code + "_plus"}) {
			try (var in = Lang.class.getResourceAsStream("/assets/nyxclient/translations/" + file + ".json")) {
				if (in != null) JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().asMap().forEach((k, v) -> out.put(k, v.getAsString()));
			} catch (Exception e) {
				LogUtils.getLogger().error("Couldn't read the translation {}", file, e);
			}
		}
		return out;
	}

	/** For dates: Nyx's language, or the computer's when Nyx speaks English. */
	public static Locale locale() {
		return now == 0 ? Locale.getDefault() : Locale.forLanguageTag(CODES[now]);
	}

	/** The text itself when there is no translation. */
	public static String tr(String english) {
		if (now == 0 || english.isEmpty()) return english;
		String t = KNOWN.get(english);
		if (t != null) return t;
		if (KNOWN.size() > 4000) KNOWN.clear();
		t = find(english);
		if (t == null) t = english;
		KNOWN.put(english, t);
		return t;
	}

	/** Whether there is a translation, also if it is the same word. */
	public static boolean has(String english) {
		return find(english) != null;
	}

	private static @Nullable String find(String s) {
		String t = words.get(s);
		if (t != null) return t;
		var m = BETWEEN.matcher(s);
		if (m.find()) {
			StringBuilder out = new StringBuilder();
			int from = 0;
			do {
				out.append(tr(s.substring(from, m.start()))).append(m.group());
				from = m.end();
			} while (m.find());
			return out.append(tr(s.substring(from))).toString();
		}
		var n = NUMBER.matcher(s);
		t = words.get(n.replaceAll("#"));
		if (t == null) return null;
		StringBuilder out = new StringBuilder();
		n.reset();
		for (char c : t.toCharArray()) {
			if (c == '#' && n.find()) out.append(n.group());
			else out.append(c);
		}
		return out.toString();
	}

	/** %s in the text is replaced, in order. */
	public static String tr(String english, Object... with) {
		return String.format(Locale.ROOT, tr(english), with);
	}

	public static Component tr(Component text) {
		if (now == 0) return text;
		String s = text.getString(), t = tr(s);
		return t.equals(s) ? text : Component.literal(t);
	}
}
