package dev.nyxclient.module;

import java.util.List;
import dev.nyxclient.Saver;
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
		Codes.defaults(tree());
		read(FILE, false);
		dirty = false;
		if (!Files.exists(FILE)) Modules.INTERFACE.guided.set(false);
	}

	private static Path profile(String name) {
		return FILE.resolveSibling("profiles").resolve(name + ".json");
	}

	/** Keeps the current setup under the old profile and brings up the new one; a new profile starts as a copy. */
	public static void switchProfile(String from, String to) {
		if (Saver.now(profile(from), json())) read(profile(to), true);
		Codes.forget();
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
		if (!root.has("version") || root.get("version").getAsInt() < 2) moved(modules);
		if (live) StreamGuard.forget();
		apply(modules, live);
	}

	/** Modules that aren't mentioned stay as they are. */
	static void apply(JsonObject modules, boolean live) {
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

	/** Version 2 split settings off into modules of their own; what somebody chose goes with them. */
	private static void moved(JsonObject modules) {
		JsonObject look = settings(modules, "interface");
		if (off(look, "title_screen")) {
			for (String id : List.of("menus", "inventory_look", "hotbar_look", "nyx_font")) child(modules, id).addProperty("enabled", false);
			settings(modules, "better_chat").addProperty("look", false);
			settings(modules, "better_chat").addProperty("font", false);
		}
		if (off(look, "pause_menu")) settings(modules, "menus").addProperty("pause", false);
		if (off(look, "font")) {
			settings(modules, "nyx_font").addProperty("hud", false);
			settings(modules, "nyx_font").addProperty("world", false);
		}
		for (String id : List.of("speed", "settle")) if (look.has(id)) settings(modules, "animations").add(id, look.get(id));
		if (off(child(modules, "calculator"), "enabled")) settings(modules, "better_chat").addProperty("calculator", false);
		JsonElement low = settings(modules, "hand").get("shield");
		if (low != null && child(modules, "hand").has("enabled")) {
			for (String id : List.of("low_totem", "low_shield")) {
				child(modules, id).add("enabled", child(modules, "hand").get("enabled"));
				settings(modules, id).addProperty("lower", low.getAsFloat() * 200);
			}
			settings(modules, "low_shield").addProperty("blocking", low.getAsFloat() * 200);
		}
		JsonElement size = settings(modules, "totem_pop").get("size");
		if (size != null && child(modules, "totem_pop").has("enabled")) {
			child(modules, "low_totem_pop").add("enabled", child(modules, "totem_pop").get("enabled"));
			settings(modules, "low_totem_pop").add("size", size);
			settings(modules, "low_totem_pop").addProperty("lower", 0);
		}
	}

	private static boolean off(JsonObject o, String id) {
		return o.has(id) && !o.get(id).getAsBoolean();
	}

	private static JsonObject settings(JsonObject modules, String id) {
		return child(child(modules, id), "settings");
	}

	private static JsonObject child(JsonObject o, String id) {
		if (!(o.get(id) instanceof JsonObject)) o.add(id, new JsonObject());
		return o.getAsJsonObject(id);
	}

	public static void saveIfDirty() {
		if (!dirty) return;
		dirty = false;
		Saver.later(FILE, json());
		Saver.later(FILE.resolveSibling("setup-code.txt"), Codes.make(null));
	}

	/** The launcher shares instances: it reads the code of this setup, and leaves the one that came with a shared instance. */
	public static void started() {
		Path given = FILE.resolveSibling("use-code.txt");
		if (Files.isRegularFile(given)) {
			try {
				JsonObject code = Codes.read(Files.readString(given));
				Files.delete(given);
				if (code != null) Codes.use(code);
			} catch (IOException e) {
				LOG.warn("Couldn't use {}", given, e);
			}
		}
		Saver.later(FILE.resolveSibling("setup-code.txt"), Codes.make(null));
	}

	/** The game is closing: there is no later. */
	public static void saveNow() {
		if (!dirty) return;
		Saver.now(FILE, json());
		Saver.now(FILE.resolveSibling("setup-code.txt"), Codes.make(null));
	}

	/** Every module as it is right now. */
	static JsonObject tree() {
		JsonObject modules = new JsonObject();
		for (Module m : Modules.all()) {
			JsonObject o = new JsonObject();
			o.addProperty("enabled", m.enabled() || StreamGuard.paused(m));
			o.addProperty("key", m.key());
			JsonObject settings = new JsonObject();
			for (Setting<?> s : m.settings) if (!(s instanceof Setting.Action)) settings.add(s.id, s.save());
			o.add("settings", settings);
			modules.add(m.id, o);
		}
		return modules;
	}

	private static String json() {
		JsonObject root = new JsonObject();
		root.addProperty("version", 2);
		root.add("modules", tree());
		return GSON.toJson(root);
	}
}
