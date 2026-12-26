package dev.nyxclient.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.nyxclient.module.Modules;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Base64;
import java.util.List;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Reads what is playing from Windows' own media controls. One small helper runs while the Spotify element
 * or the lyrics are on, writes a line whenever something changed and takes button presses on its input.
 */
public final class Player {
	public record Track(String title, String artist, long position, long length, boolean playing, boolean spotify, byte @Nullable [] cover, long at) {
		public long elapsed() {
			long p = position + (playing ? (System.nanoTime() - at) / 1_000_000 : 0);
			return length > 0 ? Math.min(length, p) : p;
		}
	}

	private static volatile @Nullable Track track;
	private static volatile @Nullable Process helper;
	private static long retry;
	/** Whose songs the helper reads: "spotify", "apps" or "all". */
	private static volatile String from = "";

	private Player() {
	}

	public static @Nullable Track track() {
		return track;
	}

	/** Called every tick; does something only when no helper is running or it should listen to something else. */
	public static void start() {
		String now = !Modules.LYRICS.enabled() ? "spotify" : Modules.LYRICS.from.index() == 0 ? "apps" : "all";
		if (!now.equals(from)) {
			from = now;
			send("from " + now);
		}
		if (Util.getPlatform() != Util.OS.WINDOWS || helper != null && helper.isAlive() || System.currentTimeMillis() < retry) return;
		retry = System.currentTimeMillis() + 30_000;
		Thread t = new Thread(Player::read, "Nyx Music");
		t.setDaemon(true);
		t.start();
	}

	/** The Spotify element and the lyrics share the helper: the last one off stops it. */
	public static void stop() {
		if (Modules.SPOTIFY.enabled() || Modules.LYRICS.enabled()) return;
		Process p = helper;
		helper = null;
		track = null;
		retry = 0;
		if (p != null) p.destroy();
	}

	public static void send(String what) {
		Process p = helper;
		if (p == null) return;
		Util.ioPool().execute(() -> {
			try {
				OutputStream out = p.getOutputStream();
				out.write((what + "\n").getBytes(StandardCharsets.US_ASCII));
				out.flush();
			} catch (IOException e) {
				// The helper is gone; the next tick starts another.
			}
		});
	}

	private static void read() {
		Path script = null;
		Process p = null;
		try (var in = Player.class.getResourceAsStream("/assets/nyxclient/media.ps1")) {
			script = Files.createTempFile("nyx-media", ".ps1");
			Files.copy(in, script, StandardCopyOption.REPLACE_EXISTING);
			p = new ProcessBuilder(List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", script.toString(), String.valueOf(ProcessHandle.current().pid()), from))
				.redirectError(ProcessBuilder.Redirect.DISCARD).start();
			helper = p;
			var lines = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
			for (String line; (line = lines.readLine()) != null && helper == p; ) track = parse(line);
		} catch (Exception e) {
			LogUtils.getLogger().warn("Can't read the current song: {}", e.toString());
		} finally {
			if (p != null) p.destroy();
			if (helper == p) {
				helper = null;
				track = null;
			}
			try {
				if (script != null) Files.deleteIfExists(script);
			} catch (IOException e) {
				script.toFile().deleteOnExit();
			}
		}
	}

	static @Nullable Track parse(String line) {
		try {
			JsonObject o = JsonParser.parseString(line).getAsJsonObject();
			if (!o.has("title") || o.get("title").getAsString().isBlank()) return null;
			Track old = track;
			// The cover comes once per song.
			byte[] cover = o.has("cover") ? Base64.getDecoder().decode(o.get("cover").getAsString()) : old != null && old.title.equals(o.get("title").getAsString()) ? old.cover : null;
			return new Track(o.get("title").getAsString(), o.get("artist").getAsString(), o.get("position").getAsLong(), o.get("length").getAsLong(), o.get("playing").getAsBoolean(), o.get("spotify").getAsBoolean(),
				cover == null || cover.length == 0 ? null : cover, System.nanoTime());
		} catch (RuntimeException e) {
			return null;
		}
	}
}
