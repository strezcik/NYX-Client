package dev.nyxclient;

import dev.nyxclient.ui.Lang;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Local play stats for the profile card. Kept in config/nyxclient/stats.json; never leaves this PC. */
public final class Stats {
	private static final Logger LOG = LogUtils.getLogger();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nyxclient").resolve("stats.json");
	private static final SystemToast.SystemToastId BADGE_TOAST = new SystemToast.SystemToastId(6000L);

	/** Where a place is and how it went: a server address or a world folder, plus details for the card. */
	public static final class Place {
		public long ticks, lastJoined;
		public String address = "";
		public int bestPing = -1;
		public @Nullable String icon;
	}

	/** "s:" + server name or "w:" + world name. */
	private static final Map<String, Place> PLACES = new LinkedHashMap<>();
	/** "yyyy-MM-dd" to ticks played that day. */
	private static final Map<String, Long> DAYS = new LinkedHashMap<>();
	private static final Map<String, Long> MODES = new LinkedHashMap<>();
	private static final Map<String, Long> ACCOUNTS = new LinkedHashMap<>();
	private static final Map<String, Long> COUNTS = new LinkedHashMap<>();
	private static final Set<String> BADGES = new LinkedHashSet<>();
	private static long totalTicks, sessionTicks, longestSession, firstSeen;
	private static int launches;
	private static String last = "";
	private static boolean dirty;

	// Live tracking.
	private static double lastX = Double.NaN, lastY, lastZ;
	private static boolean wasDead;
	private static @Nullable LivingEntity target;
	private static long targetUntil;
	private static @Nullable String place;

	/** A badge: unlocked once its test passes, with a toast. */
	public record Badge(String id, char icon, String title, String about, java.util.function.BooleanSupplier test) {
	}

	public static final List<Badge> ALL_BADGES = List.of(
		new Badge("hours_1", '', "Warmed up", "Play for 1 hour", () -> totalTicks >= 20 * 3600),
		new Badge("hours_10", '', "Regular", "Play for 10 hours", () -> totalTicks >= 20 * 36000),
		new Badge("hours_100", '', "Dedicated", "Play for 100 hours", () -> totalTicks >= 20 * 360000),
		new Badge("launch_10", '', "Back again", "Launch Nyx 10 times", () -> launches >= 10),
		new Badge("launch_100", '', "Loyal", "Launch Nyx 100 times", () -> launches >= 100),
		new Badge("nether", '', "Feeling the heat", "Enter the Nether", () -> count("nether") > 0),
		new Badge("end", '', "The far side", "Enter the End", () -> count("end") > 0),
		new Badge("mine_1000", '', "Miner", "Break 1,000 blocks", () -> count("broken") >= 1000),
		new Badge("build_1000", '', "Builder", "Place 1,000 blocks", () -> count("placed") >= 1000),
		new Badge("kills_100", '', "Hunter", "Defeat 100 mobs or players", () -> count("kills") >= 100),
		new Badge("walk_10k", '', "Explorer", "Walk 10 km", () -> count("walked") >= 1_000_000),
		new Badge("fly_10k", '', "Frequent flyer", "Fly 10 km", () -> count("flown") >= 1_000_000),
		new Badge("streak_7", '', "Week streak", "Play 7 days in a row", () -> bestStreak() >= 7),
		new Badge("servers_5", '', "Server hopper", "Play on 5 servers", () -> PLACES.keySet().stream().filter(k -> k.startsWith("s:")).count() >= 5),
		new Badge("worlds_5", '', "World builder", "Play in 5 worlds", () -> PLACES.keySet().stream().filter(k -> k.startsWith("w:")).count() >= 5),
		new Badge("session_3h", '', "Marathon", "Play 3 hours in one go", () -> longestSession >= 20 * 3 * 3600)
	);

	private Stats() {
	}

	public static void load() {
		if (Files.isRegularFile(FILE)) {
			try (Reader in = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
				JsonObject o = JsonParser.parseReader(in).getAsJsonObject();
				totalTicks = num(o, "ticks");
				launches = (int) num(o, "launches");
				firstSeen = num(o, "firstSeen");
				longestSession = num(o, "longestSession");
				last = o.has("last") ? o.get("last").getAsString() : "";
				if (o.has("places")) {
					for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("places").entrySet()) {
						Place p = new Place();
						// Older files kept only the time.
						if (e.getValue().isJsonPrimitive()) p.ticks = e.getValue().getAsLong();
						else {
							JsonObject po = e.getValue().getAsJsonObject();
							p.ticks = num(po, "ticks");
							p.lastJoined = num(po, "lastJoined");
							p.bestPing = po.has("bestPing") ? po.get("bestPing").getAsInt() : -1;
							p.address = po.has("address") ? po.get("address").getAsString() : "";
							p.icon = po.has("icon") ? po.get("icon").getAsString() : null;
						}
						PLACES.put(e.getKey(), p);
					}
				}
				longs(o, "days", DAYS);
				longs(o, "modes", MODES);
				longs(o, "accounts", ACCOUNTS);
				longs(o, "counts", COUNTS);
				if (o.has("badges")) o.getAsJsonArray("badges").forEach(b -> BADGES.add(b.getAsString()));
			} catch (Exception e) {
				LOG.error("Nyx stats are unreadable, starting fresh", e);
			}
		}
		launches++;
		if (firstSeen == 0) firstSeen = System.currentTimeMillis();
		dirty = true;
	}

	private static long num(JsonObject o, String key) {
		return o.has(key) ? o.get(key).getAsLong() : 0;
	}

	private static void longs(JsonObject o, String key, Map<String, Long> into) {
		if (o.has(key)) o.getAsJsonObject(key).entrySet().forEach(e -> into.put(e.getKey(), e.getValue().getAsLong()));
	}

	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (mc.level == null || player == null) {
			// Left a world: keep what was played even if the game is closed hard later.
			place = null;
			lastX = Double.NaN;
			if (dirty) save();
			return;
		}
		if (place == null) joined(mc);
		if (mc.isPaused()) return;
		dirty = true;
		totalTicks++;
		sessionTicks++;
		longestSession = Math.max(longestSession, sessionTicks);
		DAYS.merge(LocalDate.now().toString(), 1L, Long::sum);
		ACCOUNTS.merge(mc.getUser().getName(), 1L, Long::sum);
		if (mc.gameMode != null) MODES.merge(mc.gameMode.getPlayerMode().getName(), 1L, Long::sum);
		if (place != null) {
			Place p = PLACES.computeIfAbsent(place, k -> new Place());
			p.ticks++;
			if (place.startsWith("s:") && mc.getConnection() != null) {
				PlayerInfo info = mc.getConnection().getPlayerInfo(player.getUUID());
				if (info != null && info.getLatency() > 0 && (p.bestPing < 0 || info.getLatency() < p.bestPing)) p.bestPing = info.getLatency();
			}
		}

		// Distance in centimetres, split by how they moved; big jumps are teleports.
		if (!Double.isNaN(lastX)) {
			double d = Math.sqrt(Math.pow(player.getX() - lastX, 2) + Math.pow(player.getY() - lastY, 2) + Math.pow(player.getZ() - lastZ, 2));
			if (d > 0 && d < 10 && player.getVehicle() == null) {
				count(player.getAbilities().flying || player.isFallFlying() ? "flown" : "walked", Math.round(d * 100));
			}
		}
		lastX = player.getX();
		lastY = player.getY();
		lastZ = player.getZ();

		boolean dead = player.isDeadOrDying();
		if (dead && !wasDead) count("deaths", 1);
		wasDead = dead;
		if (target != null) {
			if (target.isDeadOrDying()) {
				count("kills", 1);
				target = null;
			} else if (System.currentTimeMillis() > targetUntil) {
				target = null;
			}
		}
		if (player.level().dimension() == Level.NETHER && count("nether") == 0) count("nether", 1);
		if (player.level().dimension() == Level.END && count("end") == 0) count("end", 1);

		if (sessionTicks % 20 == 0) checkBadges(mc);
		if (sessionTicks % 1200 == 0) save();
	}

	private static void joined(Minecraft mc) {
		ServerData server = mc.getCurrentServer();
		Place p;
		// A friend's world has another address every time.
		if (server != null && dev.nyxclient.host.TunnelGuest.is(server.ip)) return;
		if (server != null) {
			place = "s:" + server.name;
			p = PLACES.computeIfAbsent(place, k -> new Place());
			p.address = server.ip;
			if (server.getIconBytes() != null) p.icon = Base64.getEncoder().encodeToString(server.getIconBytes());
		} else if (mc.getSingleplayerServer() != null) {
			var s = mc.getSingleplayerServer();
			place = "w:" + s.getWorldData().getLevelName();
			p = PLACES.computeIfAbsent(place, k -> new Place());
			Path folder = s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
			if (folder != null) p.address = folder.toString();
		} else {
			return;
		}
		p.lastJoined = System.currentTimeMillis();
		last = place;
	}

	/** Remembers what the player just hit, so its death a moment later counts as a kill. */
	public static void attacked(net.minecraft.world.entity.Entity e) {
		if (e instanceof LivingEntity living) {
			target = living;
			targetUntil = System.currentTimeMillis() + 3000;
		}
	}

	public static void count(String key, long by) {
		COUNTS.merge(key, by, Long::sum);
		dirty = true;
	}

	public static long count(String key) {
		return COUNTS.getOrDefault(key, 0L);
	}

	private static void checkBadges(Minecraft mc) {
		for (Badge b : ALL_BADGES) {
			if (BADGES.contains(b.id) || !b.test.getAsBoolean()) continue;
			BADGES.add(b.id);
			SystemToast.add(mc.gui.toastManager(), BADGE_TOAST, Component.literal(Lang.tr("Badge unlocked: %s", Lang.tr(b.title))), Component.literal(Lang.tr(b.about)));
		}
	}

	public static void save() {
		dirty = false;
		Saver.later(FILE, json());
	}

	/** The game is closing: there is no later. */
	public static void saveNow() {
		dirty = false;
		Saver.now(FILE, json());
	}

	private static String json() {
		JsonObject o = new JsonObject();
		o.addProperty("ticks", totalTicks);
		o.addProperty("launches", launches);
		o.addProperty("firstSeen", firstSeen);
		o.addProperty("longestSession", longestSession);
		o.addProperty("last", last);
		JsonObject places = new JsonObject();
		PLACES.forEach((k, p) -> {
			JsonObject po = new JsonObject();
			po.addProperty("ticks", p.ticks);
			po.addProperty("lastJoined", p.lastJoined);
			po.addProperty("bestPing", p.bestPing);
			po.addProperty("address", p.address);
			if (p.icon != null) po.addProperty("icon", p.icon);
			places.add(k, po);
		});
		o.add("places", places);
		o.add("days", obj(DAYS));
		o.add("modes", obj(MODES));
		o.add("accounts", obj(ACCOUNTS));
		o.add("counts", obj(COUNTS));
		JsonArray badges = new JsonArray();
		BADGES.forEach(badges::add);
		o.add("badges", badges);
		return GSON.toJson(o);
	}

	private static JsonObject obj(Map<String, Long> map) {
		JsonObject o = new JsonObject();
		map.forEach(o::addProperty);
		return o;
	}

	// ---- reads for the card ----

	public static long totalTicks() {
		return totalTicks;
	}

	public static long sessionTicks() {
		return sessionTicks;
	}

	public static long longestSession() {
		return longestSession;
	}

	public static int launches() {
		return launches;
	}

	public static long firstSeen() {
		return firstSeen;
	}

	public static String last() {
		return last;
	}

	public static boolean unlocked(String badge) {
		return BADGES.contains(badge);
	}

	public static Map<String, Long> modes() {
		return MODES;
	}

	public static Map<String, Long> accounts() {
		return ACCOUNTS;
	}

	public static long day(LocalDate d) {
		return DAYS.getOrDefault(d.toString(), 0L);
	}

	/** Days in a row up to today (or up to yesterday, if not played yet today). */
	public static int streak() {
		LocalDate d = LocalDate.now();
		if (day(d) == 0) d = d.minusDays(1);
		int n = 0;
		while (day(d) > 0) {
			n++;
			d = d.minusDays(1);
		}
		return n;
	}

	public static int bestStreak() {
		int best = 0, run = 0;
		LocalDate prev = null;
		for (String k : DAYS.keySet().stream().sorted().toList()) {
			LocalDate d = LocalDate.parse(k);
			run = prev != null && prev.plusDays(1).equals(d) ? run + 1 : 1;
			best = Math.max(best, run);
			prev = d;
		}
		return best;
	}

	/** Places played the longest, longest first. */
	public static List<Map.Entry<String, Place>> top(int n) {
		List<Map.Entry<String, Place>> list = new ArrayList<>(PLACES.entrySet());
		list.sort((a, b) -> Long.compare(b.getValue().ticks, a.getValue().ticks));
		return list.subList(0, Math.min(n, list.size()));
	}

	/** 20 ticks a second: "3h 12m", "12m", "40s". */
	public static String time(long ticks) {
		long s = ticks / 20, h = s / 3600, m = s / 60 % 60;
		if (h > 0) return h + "h " + m + "m";
		if (m > 0) return m + "m";
		return s + "s";
	}

	/** Centimetres as "1.2 km" or "340 m". */
	public static String distance(long cm) {
		return cm >= 100_000 ? String.format("%.1f km", cm / 100_000.0) : cm / 100 + " m";
	}

	/** "just now", "5m ago", "3h ago", "2d ago". */
	public static String ago(long millis) {
		long s = (System.currentTimeMillis() - millis) / 1000;
		if (s < 60) return "just now";
		if (s < 3600) return s / 60 + "m ago";
		if (s < 86400) return s / 3600 + "h ago";
		return s / 86400 + "d ago";
	}
}
