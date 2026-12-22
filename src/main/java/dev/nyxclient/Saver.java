package dev.nyxclient;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.util.Util;

/** Writes files away from the game's own thread: a slow disk or a virus scanner must not hold up a frame. */
public final class Saver {
	/** The newest text for each file that is not written yet. */
	private static final Map<Path, String> WAITING = new ConcurrentHashMap<>();

	private Saver() {
	}

	public static void later(Path file, String text) {
		WAITING.put(file, text);
		Util.ioPool().execute(() -> flush(file));
	}

	/** Right now, on this thread. */
	public static boolean now(Path file, String text) {
		WAITING.put(file, text);
		return flush(file);
	}

	private static synchronized boolean flush(Path file) {
		String text = WAITING.remove(file);
		if (text == null) return true;
		try {
			Files.createDirectories(file.getParent());
			// Write to a temp file first so a crash mid-write can't leave a half-written one.
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(tmp, text);
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			return true;
		} catch (IOException e) {
			LogUtils.getLogger().error("Couldn't save {}", file, e);
			return false;
		}
	}
}
