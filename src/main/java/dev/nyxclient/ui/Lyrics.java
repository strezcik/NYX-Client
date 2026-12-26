package dev.nyxclient.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.nyxclient.module.Modules;
import dev.nyxclient.module.impl.SkyLyrics;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Letters;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** Finds the timed words of the current song on lrclib.net and writes them on the sky. */
public final class Lyrics {
	enum State {
		FOUND, NONE, OFFLINE
	}

	/** One song; the rows are worked out once and again when the letters change. */
	private static final class Song {
		final String key, title, artist;
		final List<Lrc.Line> lines;
		final State state;
		final int[] letters;
		final Map<String, Letters> laid = new java.util.HashMap<>();
		@Nullable Face face;
		float wide;
		int warm;

		Song(String key, String title, String artist, List<Lrc.Line> lines, State state) {
			this.key = key;
			this.title = title;
			this.artist = artist;
			this.lines = lines;
			this.state = state;
			StringBuilder b = new StringBuilder(title).append(artist);
			for (Lrc.Line l : lines) b.append(l.text());
			letters = b.codePoints().filter(c -> !Character.isWhitespace(c)).distinct().toArray();
		}

		Letters laid(String text) {
			return laid.computeIfAbsent(text, t -> Letters.of(face, t, wide));
		}
	}

	/** A letter as it is in this frame: moved by ems, 0 to 1 blurred. */
	private record Shown(Letters.One one, float down, float scale, float size, float alpha, float blur) {
	}

	/** How wide a row may get and how large a letter of size 1 is, seen from the player. */
	private static final float WIDE = 2 * (float) Math.tan(Math.toRadians(29)), LETTER = (float) Math.tan(Math.toRadians(4.2));
	private static final long SETTLE = 1200, RETRY = 60_000;
	private static final int KEPT = 40;
	private static final Map<String, Song> KNOWN = new LinkedHashMap<>(16, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Song> e) {
			return size() > KEPT;
		}
	};

	private static @Nullable Song song, drawn;
	private static String wanted = "";
	private static long since, asked;
	private static long frame, begun;
	private static double clock, titleFor;
	private static float show, anchor;
	private static boolean placed, turning;

	private Lyrics() {
	}

	// ---- finding them ----

	public static void tick() {
		Player.start();
		Player.Track t = Player.track();
		String key = t == null ? "" : t.title() + "\n" + t.artist();
		long now = System.currentTimeMillis();
		if (!key.equals(wanted)) {
			wanted = key;
			song = KNOWN.get(key);
			since = now;
			asked = 0;
		}
		if (song != null) {
			for (int i = 0; i < 2 && song.warm < song.letters.length; i++) Letters.warm(Modules.LYRICS.face(), song.letters[song.warm++]);
		}
		// Skipping through songs asks for none of them, and the length comes a moment after the title.
		if (t == null || now - since < SETTLE || song != null && (song.state != State.OFFLINE || now - asked < RETRY) || song == null && asked != 0) return;
		asked = now;
		Thread thread = new Thread(() -> {
			Song found = find(key, t.title(), t.artist(), t.length());
			Letters.prepare(new String(found.letters, 0, found.letters.length));
			Minecraft.getInstance().execute(() -> {
				if (found.state != State.OFFLINE) KNOWN.put(key, found);
				if (key.equals(wanted) && Modules.LYRICS.enabled()) song = found;
			});
		}, "Nyx Lyrics");
		thread.setDaemon(true);
		thread.start();
	}

	public static void clear() {
		song = drawn = null;
		wanted = "";
		show = 0;
		placed = false;
	}

	/** Looks the current song up once more. */
	public static void again() {
		KNOWN.remove(wanted);
		wanted = "";
	}

	public static String state() {
		if (!Modules.LYRICS.enabled() || wanted.isEmpty()) return "Nothing playing";
		return song == null ? "Searching" : switch (song.state) {
			case FOUND -> "Found";
			case NONE -> "No lyrics";
			case OFFLINE -> "No connection";
		};
	}

	/** Only the name of the song and its length leave the PC. */
	static Song find(String key, String title, String artist, long length) {
		String t = Lrc.title(title), a = Lrc.artist(artist);
		// Videos are often called "Artist - Song".
		int dash = t.indexOf(" - ");
		String after = dash < 0 ? "" : t.substring(dash + 3).strip();
		try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build()) {
			String words = search(http, "track_name=" + encode(t) + "&artist_name=" + encode(a), t, length, 4000);
			if (words == null && !after.isEmpty()) words = search(http, "track_name=" + encode(after) + "&artist_name=" + encode(Lrc.artist(t.substring(0, dash))), after, length, 12_000);
			if (words == null) words = search(http, "q=" + encode(dash < 0 ? a + " " + t : t.replace(" - ", " ")), after.isEmpty() ? t : after, length, 4000);
			List<Lrc.Line> lines = words == null ? List.of() : Lrc.parse(words);
			return new Song(key, dash < 0 ? t : after, dash < 0 ? artist : t.substring(0, dash), lines, lines.isEmpty() ? State.NONE : State.FOUND);
		} catch (InterruptedException | IOException | RuntimeException e) {
			LogUtils.getLogger().warn("Can't look lyrics up: {}", e.toString());
			return new Song(key, t, artist, List.of(), State.OFFLINE);
		}
	}

	/** The timed words of the version whose length is closest; null when none is close enough. */
	private static @Nullable String search(HttpClient http, String query, String title, long length, long off) throws IOException, InterruptedException {
		HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create("https://lrclib.net/api/search?" + query)).header("User-Agent", "NyxClient").timeout(Duration.ofSeconds(20)).build(), HttpResponse.BodyHandlers.ofString());
		if (r.statusCode() != 200) throw new IOException("lrclib.net answered " + r.statusCode());
		String best = null;
		double closest = length > 0 ? off : Double.MAX_VALUE;
		for (JsonElement e : JsonParser.parseString(r.body()).getAsJsonArray()) {
			JsonObject o = e.getAsJsonObject();
			if (!o.has("syncedLyrics") || o.get("syncedLyrics").isJsonNull() || o.get("syncedLyrics").getAsString().isBlank() || !Lrc.same(title, o.get("trackName").getAsString())) continue;
			double away = length <= 0 || o.get("duration").isJsonNull() ? 0 : Math.abs(o.get("duration").getAsDouble() * 1000 - length);
			if (away >= closest) continue;
			closest = away;
			best = o.get("syncedLyrics").getAsString();
			if (length <= 0) break;
		}
		return best;
	}

	private static String encode(String s) {
		return URLEncoder.encode(s, StandardCharsets.UTF_8);
	}

	// ---- writing them ----

	static void submit(Minecraft mc, SubmitNodeStorage nodes) {
		SkyLyrics m = Modules.LYRICS;
		if (!m.enabled()) return;
		Player.Track t = Player.track();
		long nano = System.nanoTime();
		float dt = Math.min((nano - frame) / 1e9f, 0.1f);
		frame = nano;
		double at = t == null ? clock : t.elapsed() - m.offset.get() * 1000;
		boolean plays = t != null && t.playing() && song != null && song == drawn;
		show += ((plays ? 1 : 0) - show) * (1 - (float) Math.exp(-(plays ? 6 : 9) * dt));
		if (song != drawn && (show < 0.02f || drawn == null)) {
			drawn = song;
			show = 0;
			clock = at;
			begun = nano;
			titleFor = 0;
			if (drawn != null) {
				double wait = 5000;
				for (Lrc.Line l : drawn.lines) {
					if (l.text().isEmpty() || until(l) < at) continue;
					wait = l.at() - at;
					break;
				}
				if (m.title.get() && wait > 1800) titleFor = Math.min(4500, wait - 700);
			}
		}
		if (drawn == null) return;
		if (plays) {
			// Windows tells the time in small jumps; the letters must not.
			clock += dt * 1000;
			clock = Math.abs(at - clock) > 600 ? at : clock + (at - clock) * Math.min(1, dt * 2);
		}
		if (show < 0.02f) return;

		float unit = LETTER * m.size.get(), wide = WIDE / unit;
		Face face = m.face();
		if (drawn.face != face || drawn.wide != wide) {
			if (drawn.face != face) drawn.warm = 0;
			drawn.face = face;
			drawn.wide = wide;
			drawn.laid.clear();
		}
		List<Shown> out = new ArrayList<>();
		double age = (nano - begun) / 1e6;
		if (age < titleFor + 900) {
			Letters title = drawn.laid(drawn.title);
			letters(out, title, "Fade in", age, 0, age - titleFor, 1, 1, 0);
			if (!drawn.artist.isBlank()) letters(out, Letters.of(face, drawn.artist, wide * 2), "Fade in", age - 250, 0, age - titleFor, 0.5f, 0.65f, title.rows() / 2f * Letters.ROW + 0.3f);
		}
		int first = first(drawn.lines);
		// Somebody jumped ahead in the song: the title makes room.
		if (age < titleFor && first < drawn.lines.size() && drawn.lines.get(first).at() <= clock && !drawn.lines.get(first).text().isEmpty()) titleFor = age;
		for (int i = first; i < drawn.lines.size(); i++) {
			Lrc.Line l = drawn.lines.get(i);
			if (l.at() > clock) {
				// The one that comes next, small below; gone just before it is written.
				if (m.next.get() && !l.text().isEmpty() && i > 0 && l.at() - clock < 8000) {
					Lrc.Line now = drawn.lines.get(i - 1);
					int rows = now.text().isEmpty() ? 1 : drawn.laid(now.text()).rows();
					letters(out, drawn.laid(l.text()), "Fade in", Math.min(clock - now.at() - 300, 8000 - (l.at() - clock)), 0, clock - l.at() + 450, 0.55f, 0.4f, rows / 2f * Letters.ROW + 0.75f);
				}
				break;
			}
			if (l.text().isEmpty()) continue;
			Letters letters = drawn.laid(l.text());
			double sung = Math.clamp((l.end() - l.at()) * 0.75, 200, letters.all().size() * 105 + 250);
			letters(out, letters, m.style.get(), clock - l.at(), sung, clock - until(l), 1, 1, 0);
		}
		if (out.isEmpty()) return;
		place(mc, m, dt);
		draw(mc, nodes, m, out, unit);
	}

	/** Until when a line stays: the next one, or a while after it was sung when nothing follows. */
	private static double until(Lrc.Line l) {
		return Math.min(l.end(), l.at() + 5000 + l.text().length() * 110.0);
	}

	/** The first line that can still be seen. */
	private static int first(List<Lrc.Line> lines) {
		int i = 0;
		while (i < lines.size() && until(lines.get(i)) + 1000 < clock) i++;
		return i;
	}

	/** In, sung and gone in milliseconds: since it began, how long it takes, and since it is over (negative before). */
	private static void letters(List<Shown> out, Letters l, String style, double in, double sung, double gone, float scale, float alpha, float down) {
		if (in <= 0) return;
		int n = l.all().size();
		float middle = (l.rows() - 1) * Letters.ROW / 2 - 0.36f;
		if (down != 0) middle = -0.36f;
		for (int i = 0; i < n; i++) {
			float part = i / (float) n;
			float come = switch (style) {
				case "Fade in" -> smooth((in - part * 200) / 500);
				default -> smooth((in - sung * part) / 340);
			};
			float leave = gone <= 0 ? 0 : smooth((gone - part * 220) / 600), a = come;
			if (style.equals("Light up")) a = 0.3f * smooth(in / 260) + 0.7f * come;
			a *= (1 - leave) * (1 - leave) * alpha;
			if (a < 0.01f) continue;
			float unsharp = style.equals("Light up") ? 1 - smooth(in / 260) : 1 - come;
			out.add(new Shown(l.all().get(i), down - middle * scale + unsharp * 0.22f - leave * 0.8f, scale, 1 + unsharp * 0.14f, a, Math.max(unsharp, leave)));
		}
	}

	private static float smooth(double t) {
		float x = Anim.clamp01((float) t);
		return x * x * (3 - 2 * x);
	}

	/** Stays where it is until you look away, then comes after you. */
	private static void place(Minecraft mc, SkyLyrics m, float dt) {
		int side = m.place.index();
		float yaw = mc.gameRenderer.mainCamera().yRot();
		if (side > 0) anchor = (side + 1) * 90;
		else if (!placed) anchor = yaw;
		else {
			float away = Mth.wrapDegrees(yaw - anchor);
			if (Math.abs(away) > 32) turning = true;
			if (Math.abs(away) < 3) turning = false;
			if (turning) anchor += away * (1 - (float) Math.exp(-2.6f * dt));
		}
		placed = side == 0;
	}

	private static void draw(Minecraft mc, SubmitNodeStorage nodes, SkyLyrics m, List<Shown> out, float unit) {
		double yaw = Math.toRadians(anchor), up = Math.toRadians(m.height.get());
		// Behind the last chunk, still in front of where Minecraft stops drawing.
		float far = mc.options.getEffectiveRenderDistance() * 16 * 1.6f + 64;
		float ax = (float) -Math.sin(yaw), az = (float) Math.cos(yaw), cos = (float) Math.cos(up), sin = (float) Math.sin(up);
		float mx = ax * cos * far, my = sin * far, mz = az * cos * far;
		// Upright as long as it is low, or letters at the sides lean; turned towards you high up.
		double tilt = Math.max(0, up - Math.toRadians(30)) * 75 / 45;
		float lean = (float) Math.sin(tilt) * unit * far, dy = (float) -Math.cos(tilt) * unit * far;
		float rx = -az * unit * far, rz = ax * unit * far, dx = ax * lean, dz = az * lean;
		float strength = m.alpha.get() / 100 * show, glow = m.glow.get() / 100;
		int rgb = Palette.argb(m.color, 1) & 0xFFFFFF;
		boolean through = m.through.get();
		if (glow > 0) WorldFx.add(nodes, through ? WorldFx.HAZE_THROUGH : WorldFx.HAZE, v -> {
			for (Shown s : out) {
				int color = Anim.alpha(s.alpha * strength * glow * 0.11f) << 24 | rgb;
				float x = (s.one.x() + s.one.width() / 2) * s.scale, y = (s.one.y() - 0.36f) * s.scale + s.down, r = 1.5f * s.scale;
				for (int c = 0; c < 4; c++) {
					float u = c > 1 ? 1 : -1, w = c == 1 || c == 2 ? 1 : -1, px = x + u * r, py = y + w * r;
					v.addVertex(mx + rx * px + dx * py, my + dy * py, mz + rz * px + dz * py).setColor(color).setUv(u, w).setUv3(0, 0).setLineWidth(0);
				}
			}
		});
		WorldFx.add(nodes, through ? WorldFx.LETTERS_THROUGH : WorldFx.LETTERS, v -> {
			for (Shown s : out) {
				int color = Anim.alpha(s.alpha * strength) << 24 | rgb;
				float cx = s.one.x() + s.one.width() / 2, cy = s.one.y() - 0.36f;
				s.one.corners((x, y, tu, tv) -> {
					float px = (cx + (x - cx) * s.size) * s.scale, py = (cy + (y - cy) * s.size) * s.scale + s.down;
					v.addVertex(mx + rx * px + dx * py, my + dy * py, mz + rz * px + dz * py).setColor(color).setUv(tu, tv).setUv3(s.blur, glow).setLineWidth(0);
				});
			}
		});
	}
}
