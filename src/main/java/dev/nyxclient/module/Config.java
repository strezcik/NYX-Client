package dev.nyxclient.module;

import dev.nyxclient.ui.StreamGuard;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

/** config/nyxclient/config.json: which modules are on, their keys and settings. */
public final class Config {
	private static final Logger LOG = LogUtils.getLogger();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nyxclient").resolve("config.json");
	private static boolean dirty;

	private Config() {
	}

	public static void markDirty() {
		dirty = true;
	}

	public static void load() {
		read(FILE, false);
		dirty = false;
	}

	private static Path profile(String name) {
		return FILE.resolveSibling("profiles").resolve(name + ".json");
	}

	/** Keeps the current setup under the old profile and brings up the new one; a new profile starts as a copy. */
	public static void switchProfile(String from, String to) {
		if (write(profile(from))) read(profile(to), true);
		dirty = true;
	}

	/** These belong to the whole client, not to one profile. */
	private static boolean shared(Module m) {
		return m == Modules.PROFILES || m == Modules.PANIC;
	}

	/** live: the game is running, so modules are switched on and off properly and shared ones stay. */
	private static void read(Path file, boolean live) {
		if (!Files.isRegularFile(file)) return;
		JsonObject root;
		try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			root = JsonParser.parseReader(in).getAsJsonObject();
		} catch (Exception e) {
			// Keep the broken file for the user instead of overwriting it with defaults.
			LOG.error("{} is unreadable and was skipped; a copy is kept next to it as .broken", file, e);
			try {
				Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException ignored) {
			}
			return;
		}
		JsonObject modules = root.has("modules") && root.get("modules").isJsonObject() ? root.getAsJsonObject("modules") : new JsonObject();
		if (live) StreamGuard.forget();
		for (Module m : Modules.all()) {
			if (live && shared(m) || !modules.has(m.id) || !modules.get(m.id).isJsonObject()) continue;
			JsonObject o = modules.getAsJsonObject(m.id);
			boolean on = o.has("enabled") && o.get("enabled").isJsonPrimitive() ? o.get("enabled").getAsBoolean() : m.enabled();
			int key = o.has("key") && o.get("key").isJsonPrimitive() ? o.get("key").getAsInt() : m.key();
			if (!live) m.restore(on, key);
			JsonObject settings = o.has("settings") && o.get("settings").isJsonObject() ? o.getAsJsonObject("settings") : new JsonObject();
			for (Setting<?> s : m.settings) {
				JsonElement v = settings.get(s.id);
				if (v != null) s.load(v);
			}
			if (live) {
				m.setKey(key);
				m.setEnabled(on);
			}
		}
	}

	public static void saveIfDirty() {
		if (!dirty) return;
		dirty = !write(FILE);
	}

	private static boolean write(Path file) {
		JsonObject modules = new JsonObject();
		for (Module m : Modules.all()) {
			JsonObject o = new JsonObject();
			o.addProperty("enabled", m.enabled() || StreamGuard.paused(m));
			o.addProperty("key", m.key());
			JsonObject settings = new JsonObject();
			for (Setting<?> s : m.settings) settings.add(s.id, s.save());
			o.add("settings", settings);
			modules.add(m.id, o);
		}
		JsonObject root = new JsonObject();
		root.addProperty("version", 1);
		root.add("modules", modules);
		try {
			Files.createDirectories(file.getParent());
			// Write to a temp file first so a crash mid-write can't leave a half-written config.
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			try (Writer out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				GSON.toJson(root, out);
			}
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			return true;
		} catch (IOException e) {
			LOG.error("Couldn't save {}", file, e);
			return false;
		}
	}
}
