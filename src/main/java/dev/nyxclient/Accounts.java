package dev.nyxclient;

import dev.nyxclient.ui.Lang;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.Blaze3D;
import com.mojang.authlib.exceptions.AuthenticationException;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.services.FriendsService;
import com.mojang.authlib.services.MinecraftServicesDiscoveryService;
import com.mojang.logging.LogUtils;
import com.mojang.util.UndashedUuid;
import dev.nyxclient.mixin.AccountAccess;
import dev.nyxclient.mixin.RealmsAvailabilityAccess;
import dev.nyxclient.mixin.RealmsClientAccess;
import dev.nyxclient.mixin.UserAccess;
import dev.nyxclient.ui.ProfileCard;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.RemoteFriendListUpdateHandler;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.telemetry.ClientTelemetryManager;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Changes the account without a restart. The logins are the Nyx Launcher's: it says where they are when it starts the game,
 * and nothing is read without that. Tokens only ever go to Microsoft, Xbox and Minecraft, and never into the log.
 */
public final class Accounts {
	private static final Logger LOG = LogUtils.getLogger();
	private static final String MICROSOFT = "https://login.microsoftonline.com/consumers/oauth2/v2.0/", SCOPE = "XboxLive.signin offline_access";
	/** The test puts its own server here. */
	public static UnaryOperator<String> route = url -> url;

	/** One saved login, in the launcher's own format. */
	public record Login(String name, UUID uuid, JsonObject json) {
	}

	private static Map<UUID, Login> logins = Map.of();
	private static String client = "";
	private static volatile String status = "", code = "", page = "";
	private static volatile boolean busy;
	private static volatile int turn;

	private Accounts() {
	}

	private static @Nullable Path folder() {
		String dir = System.getProperty("nyx.launcher");
		return dir == null || dir.isBlank() ? null : Path.of(dir);
	}

	/** Without the launcher there is nothing to switch to. */
	public static boolean available() {
		return folder() != null;
	}

	public static Collection<Login> all() {
		return logins.values();
	}

	public static String status() {
		return status;
	}

	/** What to type on Microsoft's page; empty when no sign-in is going on. */
	public static String code() {
		return code;
	}

	public static boolean busy() {
		return busy;
	}

	public static void load() {
		Path dir = folder();
		if (dir == null) return;
		Map<UUID, Login> found = new LinkedHashMap<>();
		try {
			JsonObject o = JsonParser.parseString(Files.readString(dir.resolve("settings.json"))).getAsJsonObject();
			client = text(o, "client_id");
			if (o.has("accounts")) put(found, o.getAsJsonArray("accounts"));
			put(found, added());
		} catch (IOException | RuntimeException e) {
			// Not the message: it can quote the file.
			LOG.warn("Couldn't read the launcher's accounts ({})", e.getClass().getSimpleName());
		}
		logins = found;
	}

	private static void put(Map<UUID, Login> into, JsonArray list) {
		for (JsonElement e : list) {
			JsonObject o = e.getAsJsonObject();
			UUID id = UndashedUuid.fromStringLenient(text(o, "uuid"));
			Login old = into.get(id);
			if (old == null || number(old.json, "expires_at") <= number(o, "expires_at")) into.put(id, new Login(text(o, "name"), id, o));
		}
	}

	/** New and renewed logins wait in a file of their own until the launcher takes them over; it may be open and would overwrite its own. */
	private static JsonArray added() throws IOException {
		Path f = folder().resolve("game-accounts.json");
		return Files.exists(f) ? JsonParser.parseString(Files.readString(f)).getAsJsonArray() : new JsonArray();
	}

	private static synchronized void save(JsonObject login) throws IOException {
		JsonArray out = new JsonArray();
		for (JsonElement e : added()) if (!text(e.getAsJsonObject(), "uuid").equals(text(login, "uuid"))) out.add(e);
		out.add(login);
		Path f = folder().resolve("game-accounts.json"), tmp = folder().resolve("game-accounts.json.tmp");
		Files.writeString(tmp, out.toString());
		Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
	}

	private static String text(JsonObject o, String key) {
		return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : "";
	}

	private static long number(JsonObject o, String key) {
		String s = text(o, key);
		return s.isEmpty() ? 0 : Long.parseLong(s);
	}

	// ---- what the card does ----

	public static void use(Login login) {
		Minecraft mc = Minecraft.getInstance();
		if (busy || login.uuid.equals(mc.getUser().getProfileId())) return;
		if (mc.level != null) {
			status = "Leave the world first";
			return;
		}
		run(Lang.tr("Signing in as %s", login.name), () -> {
			JsonObject o = login.json;
			if (number(o, "expires_at") < System.currentTimeMillis() / 1000 + 60) {
				JsonObject t = form(MICROSOFT + "token", "client_id", client, "grant_type", "refresh_token", "refresh_token", text(o, "refresh_token"), "scope", SCOPE);
				if (text(t, "access_token").isEmpty()) throw new Problem("This login has run out. Add the account again");
				o = minecraft(t, text(o, "refresh_token"));
				save(o);
			}
			enter(o);
		});
	}

	public static void add() {
		if (busy) {
			cancel();
			return;
		}
		if (client.isEmpty()) {
			status = "The launcher has no app ID set";
			return;
		}
		int mine = ++turn;
		run("Asking Microsoft for a code", () -> {
			JsonObject d = form(MICROSOFT + "devicecode", "client_id", client, "scope", SCOPE);
			if (text(d, "device_code").isEmpty()) throw new Problem("Microsoft refused the sign-in");
			page = text(d, "verification_uri");
			code = text(d, "user_code");
			status = "Type this code on Microsoft's page";
			open();
			long wait = Math.max(1, number(d, "interval")), end = System.currentTimeMillis() + Math.max(60, number(d, "expires_in")) * 1000;
			while (true) {
				Thread.sleep(wait * 1000);
				if (mine != turn) return;
				if (System.currentTimeMillis() > end) throw new Problem("The code has run out. Try again");
				JsonObject t = form(MICROSOFT + "token", "grant_type", "urn:ietf:params:oauth:grant-type:device_code", "client_id", client, "device_code", text(d, "device_code"));
				String error = text(t, "error");
				if (error.equals("slow_down")) wait += 5;
				if (error.equals("slow_down") || error.equals("authorization_pending")) continue;
				if (!error.isEmpty() || text(t, "access_token").isEmpty()) throw new Problem("The sign-in was declined or has run out");
				code = "";
				status = "Signing in to Minecraft";
				JsonObject login = minecraft(t, "");
				if (mine != turn) return;
				save(login);
				enter(login);
				return;
			}
		});
	}

	/** Opens Microsoft's page and leaves the code ready to paste. */
	public static void open() {
		Minecraft.getInstance().execute(() -> {
			Minecraft.getInstance().keyboardHandler.setClipboard(code);
			URI uri = URI.create(page);
			if ("https".equals(uri.getScheme())) Blaze3D.openUri(uri);
		});
	}

	public static void cancel() {
		turn++;
		busy = false;
		code = status = "";
	}

	private interface Work {
		void run() throws Exception;
	}

	/** Something the player should read. */
	private static final class Problem extends Exception {
		Problem(String message) {
			super(message);
		}
	}

	private static void run(String what, Work work) {
		busy = true;
		status = what;
		int mine = turn;
		Thread.ofVirtual().name("Nyx account").start(() -> {
			String end = "";
			try {
				work.run();
			} catch (Problem e) {
				end = e.getMessage();
			} catch (IOException e) {
				end = "No connection. Try again";
			} catch (Exception e) {
				LOG.warn("Couldn't change the account ({})", e.getClass().getName());
				end = "That did not work. Try again";
			}
			if (mine != turn) return;
			busy = false;
			code = "";
			status = end;
		});
	}

	// ---- Microsoft, Xbox, Minecraft ----

	private static JsonObject send(HttpRequest.Builder b) throws IOException, InterruptedException {
		try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()) {
			HttpResponse<String> r = http.send(b.header("Accept", "application/json").timeout(Duration.ofSeconds(30)).build(), HttpResponse.BodyHandlers.ofString());
			JsonObject o;
			try {
				o = JsonParser.parseString(r.body()).getAsJsonObject();
			} catch (RuntimeException e) {
				o = new JsonObject();
			}
			o.addProperty("http", r.statusCode());
			return o;
		}
	}

	private static JsonObject form(String url, String... fields) throws IOException, InterruptedException {
		StringBuilder body = new StringBuilder();
		for (int i = 0; i < fields.length; i += 2) body.append(i == 0 ? "" : "&").append(fields[i]).append('=').append(URLEncoder.encode(fields[i + 1], StandardCharsets.UTF_8));
		return send(HttpRequest.newBuilder(URI.create(route.apply(url))).header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(body.toString())));
	}

	private static JsonObject post(String url, String json) throws IOException, InterruptedException {
		return send(HttpRequest.newBuilder(URI.create(route.apply(url))).header("Content-Type", "application/json").header("x-xbl-contract-version", "1").POST(HttpRequest.BodyPublishers.ofString(json)));
	}

	private static JsonObject xbox(JsonObject properties, String party) {
		JsonObject o = new JsonObject();
		o.add("Properties", properties);
		o.addProperty("RelyingParty", party);
		o.addProperty("TokenType", "JWT");
		return o;
	}

	/** Microsoft's token to a Minecraft login: Xbox Live, its security service, Minecraft, then the profile. */
	private static JsonObject minecraft(JsonObject token, String oldRefresh) throws IOException, InterruptedException, Problem {
		JsonObject p = new JsonObject();
		p.addProperty("AuthMethod", "RPS");
		p.addProperty("SiteName", "user.auth.xboxlive.com");
		p.addProperty("RpsTicket", "d=" + text(token, "access_token"));
		JsonObject live = post("https://user.auth.xboxlive.com/user/authenticate", xbox(p, "http://auth.xboxlive.com").toString());
		if (text(live, "Token").isEmpty()) throw new Problem("Xbox Live refused the sign-in");
		p = new JsonObject();
		p.addProperty("SandboxId", "RETAIL");
		JsonArray tokens = new JsonArray();
		tokens.add(text(live, "Token"));
		p.add("UserTokens", tokens);
		JsonObject safe = post("https://xsts.auth.xboxlive.com/xsts/authorize", xbox(p, "rp://api.minecraftservices.com/").toString());
		if (text(safe, "Token").isEmpty()) {
			throw new Problem(switch (text(safe, "XErr")) {
				case "2148916233" -> "This account has no Xbox profile yet";
				case "2148916238" -> "A child account needs a Microsoft family first";
				default -> "Xbox refused the sign-in";
			});
		}
		JsonObject who = safe.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject();
		JsonObject id = new JsonObject();
		id.addProperty("identityToken", "XBL3.0 x=" + text(who, "uhs") + ";" + text(safe, "Token"));
		JsonObject game = post("https://api.minecraftservices.com/authentication/login_with_xbox", id.toString());
		String access = text(game, "access_token");
		if (access.isEmpty()) throw new Problem("Minecraft refused the sign-in");
		JsonObject profile = send(HttpRequest.newBuilder(URI.create(route.apply("https://api.minecraftservices.com/minecraft/profile"))).header("Authorization", "Bearer " + access));
		if (text(profile, "id").isEmpty()) throw new Problem("This account does not own Minecraft");
		String refresh = text(token, "refresh_token"), xuid = text(who, "xid");
		JsonObject out = new JsonObject();
		out.addProperty("uuid", text(profile, "id"));
		out.addProperty("name", text(profile, "name"));
		out.addProperty("access_token", access);
		out.addProperty("refresh_token", refresh.isEmpty() ? oldRefresh : refresh);
		out.addProperty("xuid", xuid.isEmpty() ? "0" : xuid);
		out.addProperty("expires_at", System.currentTimeMillis() / 1000 + Math.max(0, number(game, "expires_in") - 120));
		return out;
	}

	// ---- the game ----

	private static void enter(JsonObject login) throws Problem {
		Minecraft mc = Minecraft.getInstance();
		// It looks up the addresses of Mojang's services, so not on the game's thread.
		var found = MinecraftServicesDiscoveryService.create(mc.getProxy(), true);
		String token = text(login, "access_token");
		UserApiService api = found.createUserApiService(token);
		FriendsService friends = found.createFriendsService(token);
		boolean[] done = {false};
		mc.submit(() -> {
			if (mc.level != null || mc.getConnection() != null) return;
			swap(mc, login, api, friends);
			done[0] = true;
		}).join();
		if (!done[0]) throw new Problem("Leave the world first");
	}

	private static void swap(Minecraft mc, JsonObject login, UserApiService api, FriendsService friends) {
		AccountAccess game = (AccountAccess) mc;
		// Everyone shares this one object, so changing it reaches them all.
		UserAccess user = (UserAccess) mc.getUser();
		UUID id = UndashedUuid.fromStringLenient(text(login, "uuid"));
		user.nyx$name(text(login, "name"));
		user.nyx$uuid(id);
		user.nyx$token(text(login, "access_token"));
		user.nyx$xuid(Optional.of(text(login, "xuid")).filter(x -> !x.isEmpty()));

		game.nyx$api(api);
		game.nyx$profile(CompletableFuture.supplyAsync(() -> mc.services().sessionService().fetchProfile(id, true), Util.nonCriticalIoPool()));
		game.nyx$properties(CompletableFuture.supplyAsync(() -> {
			try {
				return api.fetchProperties();
			} catch (AuthenticationException e) {
				LOG.warn("Couldn't load what this account may do");
				return UserApiService.OFFLINE_PROPERTIES;
			}
		}, Util.nonCriticalIoPool()));
		game.nyx$keys(ProfileKeyPairManager.create(api, mc.getUser(), mc.gameDirectory.toPath()));
		mc.getPlayerSocialManager().getPresenceHandler().sendOfflinePresence();
		game.nyx$friends().close();
		var list = new RemoteFriendListUpdateHandler(friends, mc);
		game.nyx$friends(list);
		var social = new PlayerSocialManager(mc, api, friends, list);
		game.nyx$social(social);
		if (social.isFriendListEnabled()) list.start();
		mc.getTelemetryManager().close();
		game.nyx$telemetry(new ClientTelemetryManager(mc, api, mc.getUser()));
		game.nyx$reports(ReportingContext.create(ReportEnvironment.local(), api));
		RealmsClientAccess.nyx$instance(null);
		RealmsAvailabilityAccess.nyx$future(null);
		ProfileCard.forget();
		load();
	}

	/** Names that have a login, for the card. */
	public static List<Login> others() {
		UUID me = Minecraft.getInstance().getUser().getProfileId();
		return logins.values().stream().filter(l -> !l.uuid.equals(me)).toList();
	}
}
