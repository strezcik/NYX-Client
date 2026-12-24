package dev.nyxclient.host;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.nyxclient.mixin.IntegratedServerAccess;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Lang;
import dev.nyxclient.ui.Notices;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Your single player world, open to friends: only on this computer, with Cloudflare's tunnel in front of it, a code that is needed
 * to get through, and your word on everyone who comes. Closing it, leaving the world or the game ends all of it.
 */
public final class WorldHost {
	private static final Logger LOG = LogUtils.getLogger();
	/** Not a refusal yet: the host is still being asked. */
	public static final Component WAIT = Component.empty();
	/** Minecraft gives up on a login after 30 seconds, without a reason anyone understands. */
	private static final long PATIENCE = 25000;
	private static final int BACKUPS = 3;

	public enum State {
		CLOSED, BACKUP, PROGRAM, ADDRESS, OPEN
	}

	public enum Word {
		ASKED, YES, NO
	}

	/** Someone who came, and what the host said. */
	public static final class Guest {
		public final UUID id;
		public final String name;
		public volatile Word word = Word.ASKED;
		/** When they last knocked, and when the host was asked. */
		private volatile long seen, asked;

		private Guest(GameProfile p) {
			id = p.id();
			name = p.name();
		}

		/** Still standing at the door. */
		public boolean waiting() {
			return word == Word.ASKED && System.currentTimeMillis() - seen < 2000;
		}
	}

	private static volatile State state = State.CLOSED;
	private static volatile String problem = "", name = "", key = "";
	private static volatile @Nullable IntegratedServer server;
	private static final Map<UUID, Guest> guests = new ConcurrentHashMap<>();
	private static @Nullable Map<UUID, String> bans;
	private static @Nullable TunnelHost tunnel;
	private static @Nullable Cloudflared program;
	/** Goes up whenever something new begins, so that what is late no longer counts. */
	private static volatile int turn;
	/** Null while it is being looked at. */
	private static volatile @Nullable Boolean ready;
	/** For the test: no Cloudflare, the code leads straight to {@link #port}. */
	public static boolean local;

	private WorldHost() {
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			if (s == server) stop(false);
		});
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			Cloudflared p = program;
			if (p != null) p.stop();
		}));
	}

	public static State state() {
		return state;
	}

	/** Why it is closed; empty when that is what the host wanted. */
	public static String problem() {
		return problem;
	}

	public static String code() {
		return state == State.OPEN ? name + "." + key : "";
	}

	public static int port() {
		return tunnel == null ? 0 : tunnel.port();
	}

	/** Whether Cloudflare's program is here already; null while looking. */
	public static @Nullable Boolean ready() {
		return ready;
	}

	public static void look() {
		if (ready == null) CompletableFuture.runAsync(() -> ready = local || Cloudflared.installed());
	}

	/** Those who asked or are in, in no order. */
	public static Collection<Guest> guests() {
		return guests.values();
	}

	public static boolean asked() {
		return guests.values().stream().anyMatch(Guest::waiting);
	}

	// ---- open and close ----

	/** With {@code download} the player agreed to get Cloudflare's program. */
	public static synchronized void open(Minecraft mc, boolean download) {
		IntegratedServer s = mc.getSingleplayerServer();
		if (s == null || state != State.CLOSED) return;
		if (s.isPublished()) {
			problem = "Close the world for your network first";
			return;
		}
		problem = "";
		server = s;
		guests.clear();
		key = key();
		int mine = ++turn;
		state = Modules.HOSTING.backup.get() ? State.BACKUP : State.PROGRAM;
		Thread.ofPlatform().daemon().name("Nyx hosting").start(() -> {
			try {
				if (state == State.BACKUP) backup(s);
				if (turn != mine) return;
				state = State.PROGRAM;
				if (!local && !Cloudflared.installed()) {
					if (!download) throw new IOException("Cloudflare's program is missing");
					Cloudflared.download();
				}
				ready = true;
				if (turn != mine) return;
				state = State.ADDRESS;
				Cloudflared p = new Cloudflared();
				TunnelHost t = mc.submit(() -> listen(mc, s, mine)).join();
				if (t == null) return;
				if (local) {
					opened(mc, mine, "test");
					return;
				}
				synchronized (WorldHost.class) {
					if (turn != mine) return;
					program = p;
				}
				p.run(t.port(), address -> Thread.ofPlatform().daemon().name("Nyx address").start(() -> {
					arrive(address, mine);
					opened(mc, mine, address);
				}));
			} catch (Exception e) {
				LOG.warn("Hosting ended", e);
				synchronized (WorldHost.class) {
					if (turn != mine) return;
					stop(true);
					problem = e instanceof IOException && e.getMessage() != null && e.getClass() == IOException.class ? e.getMessage() : "That didn't work. Look into the log for more";
				}
				mc.execute(() -> Notices.show(Notices.WORLD, Lang.tr("Your world is closed"), Lang.tr(problem)));
			}
		});
	}

	/** The world on this computer only, and the tunnel's end in front of it. */
	private static synchronized @Nullable TunnelHost listen(Minecraft mc, IntegratedServer s, int mine) {
		if (turn != mine) return null;
		try {
			int port;
			try (ServerSocket probe = new ServerSocket()) {
				probe.bind(new InetSocketAddress(TunnelHost.HERE, 0));
				port = probe.getLocalPort();
			}
			mc.prepareForMultiplayer();
			if (mc.getConnection() != null) mc.getConnection().prepareKeyPair();
			s.getConnection().startTcpServerListener(TunnelHost.HERE, port);
			((IntegratedServerAccess) s).nyx$port(port);
			((IntegratedServerAccess) s).nyx$scope(MinecraftServer.MultiplayerScope.LAN);
			s.setGuestCommandAccess(Modules.HOSTING.commands.get());
			return tunnel = new TunnelHost(port, Modules.HOSTING.most.get().intValue(), key);
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	/** Cloudflare says that it is ready before the address is known everywhere. A code that doesn't work yet helps nobody. */
	private static void arrive(String address, int mine) {
		try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
			for (int i = 0; i < 20 && turn == mine; i++) {
				Thread.sleep(i == 0 ? 3000 : 1500);
				try {
					if (http.send(HttpRequest.newBuilder(URI.create("https://" + address + ".trycloudflare.com/")).timeout(Duration.ofSeconds(8)).build(), HttpResponse.BodyHandlers.discarding()).headers().firstValue("X-Nyx").isPresent()) return;
				} catch (IOException e) {
					// Not yet.
				}
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static synchronized void opened(Minecraft mc, int mine, String address) {
		if (turn != mine) return;
		name = address;
		state = State.OPEN;
		mc.execute(() -> Notices.show(Notices.WORLD, Lang.tr("Your world is open"), Lang.tr("Send the code to your friends")));
	}

	public static void stop() {
		stop(true);
	}

	private static synchronized void stop(boolean running) {
		turn++;
		problem = "";
		state = State.CLOSED;
		if (program != null) program.stop();
		if (tunnel != null) tunnel.close();
		IntegratedServer s = server;
		// When the world itself ends, Minecraft does this part.
		if (running && tunnel != null && s != null && s.isRunning()) Minecraft.getInstance().execute(s::unpublishServer);
		program = null;
		tunnel = null;
		server = null;
		guests.clear();
	}

	public static void tick(Minecraft mc) {
		// Closed in Minecraft's own menu.
		if (state == State.OPEN && server != null && !server.isPublished()) stop(false);
	}

	public static synchronized void renew() {
		if (state != State.OPEN || tunnel == null) return;
		key = key();
		tunnel.key(key);
	}

	private static String key() {
		byte[] b = new byte[16];
		new SecureRandom().nextBytes(b);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
	}

	// ---- who may come in ----

	public static boolean guards(MinecraftServer s) {
		return s == server;
	}

	private static Component say(String id, String english) {
		return Component.translatableWithFallback("nyxclient.host." + id, english);
	}

	/** Null lets them in. On the world's thread, every tick while someone waits. */
	public static @Nullable Component refusal(GameProfile p) {
		IntegratedServer s = server;
		if (s == null) return say("closed", "This world is no longer open");
		// Single player worlds let everyone in when Mojang can't confirm who they are; and nobody else may be the host.
		if (s.usesAuthentication() && p.id().version() != 4 || p.name().equalsIgnoreCase(Minecraft.getInstance().getUser().getName())) {
			return say("unproven", "Your account couldn't be confirmed. Restart the game and try again");
		}
		if (bans().containsKey(p.id())) return say("banned", "You are banned from this world");
		long now = System.currentTimeMillis();
		Guest g = guests.computeIfAbsent(p.id(), k -> new Guest(p));
		if (g.word == Word.YES) return null;
		if (g.word == Word.NO) return say("refused", "The host said no");
		boolean knocks = !g.waiting();
		// First, or the card thinks they left already.
		g.seen = now;
		if (knocks) {
			g.asked = now;
			Minecraft.getInstance().execute(() -> Notices.show(Notices.WORLD, Lang.tr("%s wants to join", g.name), Lang.tr("Press %s to answer", Modules.HOSTING.keyName()), PATIENCE, () -> !g.waiting()));
		}
		if (now - g.asked < PATIENCE) return WAIT;
		g.seen = 0;
		return say("silent", "The host didn't answer. Try again in a moment");
	}

	public static void answer(Guest g, boolean yes) {
		g.word = yes ? Word.YES : Word.NO;
		if (!yes) remove(g.id, say("removed", "The host removed you from the world"));
	}

	public static void ban(Guest g) {
		bans().put(g.id, g.name);
		saveBans();
		answer(g, false);
		guests.remove(g.id);
	}

	public static void unban(UUID id) {
		bans().remove(id);
		saveBans();
	}

	private static void remove(UUID id, Component why) {
		IntegratedServer s = server;
		if (s == null) return;
		s.execute(() -> {
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p != null) p.connection.disconnect(why);
		});
	}

	private static Path banFile() {
		return FabricLoader.getInstance().getConfigDir().resolve("nyxclient/world-bans.json");
	}

	public static synchronized Map<UUID, String> bans() {
		if (bans != null) return bans;
		Map<UUID, String> found = new ConcurrentHashMap<>();
		try {
			if (Files.exists(banFile())) JsonParser.parseString(Files.readString(banFile())).getAsJsonObject().asMap().forEach((k, v) -> found.put(UUID.fromString(k), v.getAsString()));
		} catch (IOException | RuntimeException e) {
			LOG.warn("Couldn't read the bans", e);
		}
		return bans = found;
	}

	private static void saveBans() {
		JsonObject o = new JsonObject();
		bans().forEach((k, v) -> o.addProperty(k.toString(), v));
		try {
			Files.createDirectories(banFile().getParent());
			Files.writeString(banFile(), o.toString());
		} catch (IOException e) {
			LOG.warn("Couldn't save the bans", e);
		}
	}

	// ---- backup ----

	public static Path backups() {
		return FabricLoader.getInstance().getGameDir().resolve("backups/nyx-hosting");
	}

	/** Saves the world, holds back further saving while it is copied, and keeps the last few. */
	private static void backup(IntegratedServer s) throws IOException {
		Path world = s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
		Path dir = Files.createDirectories(backups().resolve(world.getFileName().toString()));
		List<ServerLevel> held = s.submit(() -> {
			s.saveEverything(true, true, true);
			List<ServerLevel> l = new java.util.ArrayList<>();
			for (ServerLevel level : s.getAllLevels()) {
				if (level.noSave) continue;
				level.noSave = true;
				l.add(level);
			}
			return l;
		}).join();
		Path to = dir.resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".zip"), half = dir.resolve("unfinished.tmp");
		try {
			List<Path> files;
			try (Stream<Path> walk = Files.walk(world)) {
				files = walk.filter(Files::isRegularFile).filter(f -> !f.endsWith("session.lock")).toList();
			}
			long size = 0;
			for (Path f : files) size += Files.size(f);
			if (Files.getFileStore(dir).getUsableSpace() < size + (1L << 30)) throw new IOException("Not enough space on the disk for a backup");
			try (ZipOutputStream zip = new ZipOutputStream(new java.io.BufferedOutputStream(Files.newOutputStream(half), 1 << 16))) {
				// The world's files are packed already.
				zip.setLevel(1);
				for (Path f : files) {
					zip.putNextEntry(new ZipEntry(world.getFileName() + "/" + world.relativize(f).toString().replace('\\', '/')));
					Files.copy(f, zip);
					zip.closeEntry();
				}
			}
			Files.move(half, to);
		} finally {
			s.execute(() -> held.forEach(l -> l.noSave = false));
			Files.deleteIfExists(half);
		}
		try (Stream<Path> all = Files.list(dir)) {
			for (Path old : all.filter(f -> f.toString().endsWith(".zip")).sorted(Comparator.reverseOrder()).skip(BACKUPS).toList()) Files.delete(old);
		}
	}
}
