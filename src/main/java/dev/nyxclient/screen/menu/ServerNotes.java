package dev.nyxclient.screen.menu;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

/** config/nyxclient/servers.json: which servers are favourites, and their last pings. */
final class ServerNotes {
	private static final Logger LOG = LogUtils.getLogger();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nyxclient").resolve("servers.json");
	static final int KEEP = 24;

	static final class Note {
		boolean favorite;
		List<Integer> pings = new ArrayList<>();
	}

	private static final Map<String, Note> NOTES = load();

	private ServerNotes() {
	}

	static Note of(String address) {
		return NOTES.computeIfAbsent(address, k -> new Note());
	}

	static void ping(String address, int ms) {
		List<Integer> pings = of(address).pings;
		pings.add(ms);
		if (pings.size() > KEEP) pings.removeFirst();
	}

	private static Map<String, Note> load() {
		Map<String, Note> out = new HashMap<>();
		if (!Files.isRegularFile(FILE)) return out;
		try {
			Map<String, Note> read = new Gson().fromJson(Files.readString(FILE), new TypeToken<Map<String, Note>>() {
			}.getType());
			if (read != null) {
				read.forEach((k, v) -> {
					if (v != null && v.pings != null && !v.pings.contains(null)) out.put(k, v);
				});
			}
		} catch (Exception e) {
			LOG.warn("Couldn't read {}", FILE, e);
		}
		return out;
	}

	static void save() {
		try {
			Files.createDirectories(FILE.getParent());
			Files.writeString(FILE, new Gson().toJson(NOTES));
		} catch (IOException e) {
			LOG.warn("Couldn't save {}", FILE, e);
		}
	}
}
