package dev.nyxclient.module;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nyxclient.ui.StreamGuard;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import org.jspecify.annotations.Nullable;

/** A whole setup, or one module's, as a short text to share. It only holds what differs from the defaults. */
public final class Codes {
	/**
	 * Never leaves this computer and never comes in with a code: names, servers and hidden coordinates are private,
	 * and nobody else gets to choose what you say in chat.
	 */
	private static final Set<String> PRIVATE = Set.of("share_config", "profiles", "panic", "quick_texts", "friends", "coordinate_spoofer", "auto_gg.text", "name_hide.as", "sky_lyrics.from", "better_chat.words", "builder.file", "interface.language", "interface.guided", "interface.minecraft_language");
	private static final Pattern CODE = Pattern.compile("NYX1-([A-Za-z0-9_-]+)");
	private static final int LONGEST = 1 << 20;
	/** How every module is before anything was changed. */
	private static JsonObject defaults = new JsonObject();
	private static @Nullable JsonObject before;

	private Codes() {
	}

	static void defaults(JsonObject modules) {
		defaults = modules;
	}

	public static boolean shares(Module m) {
		return !PRIVATE.contains(m.id);
	}

	public static String make(@Nullable Module only) {
		JsonObject now = Config.tree(), out = new JsonObject();
		for (Module m : only == null ? Modules.all() : java.util.List.of(only)) {
			if (!shares(m)) continue;
			JsonObject changed = changed(now.getAsJsonObject(m.id), defaults.getAsJsonObject(m.id));
			if (changed.get("settings") instanceof JsonObject s) s.keySet().removeIf(k -> PRIVATE.contains(m.id + "." + k));
			if (!changed.isEmpty() || only != null) out.add(m.id, changed);
		}
		JsonObject root = new JsonObject();
		root.addProperty("all", only == null);
		root.add("modules", out);
		byte[] text = root.toString().getBytes(StandardCharsets.UTF_8);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		CRC32 sum = new CRC32();
		sum.update(text);
		bytes.writeBytes(ByteBuffer.allocate(4).putInt((int) sum.getValue()).array());
		try (DeflaterOutputStream packed = new DeflaterOutputStream(bytes, new Deflater(9, true))) {
			packed.write(text);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		return "NYX1-" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
	}

	/** Only the parts of a that b doesn't have the same way. */
	private static JsonObject changed(JsonObject a, @Nullable JsonObject b) {
		JsonObject out = new JsonObject();
		for (var e : a.entrySet()) {
			var was = b == null ? null : b.get(e.getKey());
			if (e.getValue() instanceof JsonObject o) {
				JsonObject inner = changed(o, was instanceof JsonObject w ? w : null);
				if (!inner.isEmpty()) out.add(e.getKey(), inner);
			} else if (!e.getValue().equals(was)) out.add(e.getKey(), e.getValue());
		}
		return out;
	}

	/** The code somewhere in a text; null if there is none or it isn't complete. */
	public static @Nullable JsonObject read(@Nullable String text) {
		var found = CODE.matcher(text == null ? "" : text);
		if (!found.find()) return null;
		try {
			byte[] bytes = Base64.getUrlDecoder().decode(found.group(1));
			byte[] json;
			try (InflaterInputStream in = new InflaterInputStream(new ByteArrayInputStream(bytes, 4, bytes.length - 4), new java.util.zip.Inflater(true))) {
				json = in.readNBytes(LONGEST);
			}
			CRC32 sum = new CRC32();
			sum.update(json);
			if ((int) sum.getValue() != ByteBuffer.wrap(Arrays.copyOf(bytes, 4)).getInt()) return null;
			JsonObject root = JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
			return root.get("modules") instanceof JsonObject ? root : null;
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	/** Everything a code doesn't mention goes back to its default, unless the code is for one module only. */
	public static void use(JsonObject code) {
		boolean all = code.has("all") && code.get("all").isJsonPrimitive() && code.get("all").getAsBoolean();
		JsonObject from = code.getAsJsonObject("modules"), to = new JsonObject();
		for (Module m : Modules.all()) {
			if (!shares(m) || !defaults.has(m.id) || !all && !from.has(m.id)) continue;
			JsonObject o = defaults.getAsJsonObject(m.id).deepCopy();
			if (from.get(m.id) instanceof JsonObject changes) {
				for (String k : new String[] {"enabled", "key"}) if (changes.has(k)) o.add(k, changes.get(k));
				if (changes.get("settings") instanceof JsonObject s) {
					for (var e : s.entrySet()) o.getAsJsonObject("settings").add(e.getKey(), e.getValue());
				}
			}
			o.getAsJsonObject("settings").keySet().removeIf(k -> PRIVATE.contains(m.id + "." + k));
			to.add(m.id, o);
		}
		before = Config.tree();
		if (all) StreamGuard.forget();
		Config.apply(to, true);
		Config.markDirty();
	}

	public static boolean canUndo() {
		return before != null;
	}

	/** Another profile is in use now. */
	static void forget() {
		before = null;
	}

	public static void undo() {
		if (before == null) return;
		StreamGuard.forget();
		Config.apply(before, true);
		Config.markDirty();
		before = null;
	}
}
