package dev.nyxclient.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.nyxclient.Accounts;
import dev.nyxclient.Stats;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The player's card: a 3D skin you can turn by dragging, play stats in five tabs, one-click join for the places
 * played most, badges, and a button that saves the card as an image. Used by the main menu and
 * the Nyx menu. Everything shown is kept locally by {@link Stats}.
 */
public final class ProfileCard {
	private static final Logger LOG = LogUtils.getLogger();
	public static final float W = 360, H = 340;
	private static final float PAD = 16;
	private static final String[] TABS = {"Overview", "Stats", "Places", "Badges", "Accounts"};
	private static final char ICON_CLOCK = '', ICON_ACTIVITY = '', ICON_TROPHY = '', ICON_SERVER = '',
		ICON_WORLD = '', ICON_FLAME = '', ICON_SHARE = '', ICON_PLAY = '', ICON_LOCK = '',
		ICON_TIMER = '', ICON_PICKAXE = '', ICON_HAMMER = '', ICON_SWORDS = '', ICON_SKULL = '',
		ICON_FOOTPRINTS = '', ICON_PLANE = '', ICON_USER = '';
	private static final SystemToast.SystemToastId SHARE_TOAST = new SystemToast.SystemToastId(5000L);

	private static @Nullable ResolvableProfile profile;
	private static Model.@Nullable Simple wide, slim;

	public final Anim shown = new Anim(12f, 0f, Anim.Kind.OPEN);
	public boolean open;
	private int tab, page;
	private final Anim tabX = new Anim(16f, 0f, Anim.Kind.HOVER), tabIn = new Anim(10f, 1f, Anim.Kind.OPEN);
	private final Map<String, Anim> hovers = new HashMap<>();
	private final Map<String, FaviconTexture> icons = new HashMap<>();
	private float x, y, mx = -1e4f, my = -1e4f;
	/** The 3D skin's angle; dragging on it turns it. */
	private float rotX = -5f, rotY = 25f;
	private boolean spinning;
	/** The card's last drawn bounds in window pixels, for saving it as an image. */
	private int px0, py0, px1, py1;
	private final List<Runnable> clicks = new java.util.ArrayList<>();
	private final List<float[]> clickAreas = new java.util.ArrayList<>();

	/** The signed-in player's skin, resolved once (the texture loads in the background). */
	public static ResolvableProfile profile() {
		if (profile == null) profile = ResolvableProfile.createResolved(Minecraft.getInstance().getGameProfile());
		return profile;
	}

	static PlayerSkin skin() {
		return Minecraft.getInstance().playerSkinRenderCache().getOrDefault(profile()).playerSkin();
	}

	/** The skin face in a rounded frame; size in Nyx units. */
	public static void face(GuiGraphicsExtractor g, float x, float y, float size, float alpha) {
		if (alpha < 0.5f) return;
		Glass.fill(g, x - 2, y - 2, size + 4, size + 4, size * 0.22f, Anim.white(alpha * 0.12f));
		PlayerFaceExtractor.extractRenderState(g, profile(), Math.round(x), Math.round(y), Math.round(size));
	}

	public boolean inside(float px, float py) {
		return Ui.inside(px, py, x, y - 10, W, H + 10);
	}

	/** Mouse moved with a button held, in screen pixels: true if it turned the skin. */
	public boolean drag(double dx, double dy) {
		if (!spinning) return false;
		float k = Ui.k();
		rotY += (float) dx / k * 2.5f;
		rotX = Math.clamp(rotX - (float) dy / k * 2.5f, -50f, 50f);
		return true;
	}

	/** Button let go: true if it was turning the skin. */
	public boolean release() {
		boolean was = spinning;
		spinning = false;
		return was;
	}

	/** A click at Nyx units px, py: true if the card took it. */
	public boolean click(float px, float py) {
		if (!open) return false;
		for (int i = clickAreas.size() - 1; i >= 0; i--) {
			float[] r = clickAreas.get(i);
			if (Ui.inside(px, py, r[0], r[1], r[2], r[3])) {
				clicks.get(i).run();
				return true;
			}
		}
		return inside(px, py);
	}

	private void hit(float hx, float hy, float hw, float hh, Runnable run) {
		clickAreas.add(new float[] {hx, hy, hw, hh});
		clicks.add(run);
	}

	private float hover(String key, float hx, float hy, float hw, float hh) {
		boolean on = Ui.inside(mx, my, hx, hy, hw, hh);
		return hovers.computeIfAbsent(key, k -> new Anim(14f, 0f, Anim.Kind.HOVER)).to(on ? 1f : 0f).get();
	}

	/** Draws the card with its top-left at x, y (Nyx units) while open or closing; mouse in the same units. */
	public void draw(GuiGraphicsExtractor g, float cx, float cy, float mouseX, float mouseY) {
		float p = shown.to(open ? 1f : 0f).get();
		clickAreas.clear();
		clicks.clear();
		if (p < 0.01f) return;
		x = cx;
		y = cy - (1f - p) * 10f;
		mx = open ? mouseX : -1e4f;
		my = open ? mouseY : -1e4f;
		Vector2f a = g.pose().transformPosition(x, y, new Vector2f()), b = g.pose().transformPosition(x + W, y + H, new Vector2f());
		double scale = Minecraft.getInstance().getWindow().getGuiScale();
		px0 = (int) Math.ceil(a.x * scale);
		py0 = (int) Math.ceil(a.y * scale);
		px1 = (int) Math.floor(b.x * scale);
		py1 = (int) Math.floor(b.y * scale);

		Glass.glow(g, x, y + 8, W, H, 18, 30, Anim.alpha(p * 0.6f) << 24);
		Glass.fill(g, x, y, W, H, 18, Anim.alpha(p * 0.97f) << 24 | 0x0D0D10);
		Glass.stroke(g, x, y, W, H, 18, Anim.white(p * 0.18f));

		header(g, p);
		tabs(g, p);
		float in = tabIn.get();
		float cy0 = y + 164;
		g.pose().pushMatrix();
		g.pose().translate((1f - in) * 10f, 0);
		float ca = p * in;
		switch (tab) {
			case 0 -> overview(g, cy0, ca);
			case 1 -> stats(g, cy0, ca);
			case 2 -> places(g, cy0, ca);
			case 3 -> badges(g, cy0, ca);
			default -> accounts(g, cy0, ca);
		}
		g.pose().popMatrix();
	}

	// ---- header: 3D skin, name, streak, share ----

	private void header(GuiGraphicsExtractor g, float p) {
		float sx = x + PAD, sy = y + 14, sw = 66, sh = 104;
		Glass.fill(g, sx, sy, sw, sh, 12, Anim.white(p * 0.04f));
		Glass.stroke(g, sx, sy, sw, sh, 12, Anim.white(p * 0.1f));
		if (p > 0.6f) skinModel(g, sx, sy + 4, sw, sh - 8);
		hit(sx, sy, sw, sh, () -> spinning = true);

		String name = Minecraft.getInstance().getUser().getName();
		float tx = sx + sw + 14;
		Ui.text(g, Type.TITLE.raw(name), tx, y + 24, Anim.white(p));
		String last = Stats.last();
		String sub = last.isEmpty()
			? Lang.tr("Nyx since %s", DateTimeFormatter.ofPattern("d MMM yyyy", Lang.locale()).format(Instant.ofEpochMilli(Stats.firstSeen()).atZone(ZoneId.systemDefault())))
			: Lang.tr("Last played %s", last.substring(2));
		Ui.text(g, Type.SMALL.raw(Text.fit(Face.MEDIUM, 7f, sub, W - (tx - x) - PAD - 40)), tx, y + 44, Anim.white(p * 0.5f));

		// Streak pill.
		int streak = Stats.streak(), best = Stats.bestStreak();
		String st = streak + (streak == 1 ? " day" : " days") + " in a row";
		Component sc = Type.small(st);
		float pw = 26 + Ui.textWidth(sc) + 12;
		Glass.fill(g, tx, y + 64, pw, 22, 11, Anim.white(p * (streak > 0 ? 0.09f : 0.04f)));
		Glass.stroke(g, tx, y + 64, pw, 22, 11, Anim.white(p * 0.14f));
		Text.icon(g, ICON_FLAME, 10, tx + 14, y + 75, Anim.white(p * (streak > 0 ? 0.95f : 0.4f)));
		Ui.text(g, sc, tx + 26, y + 70.5f, Anim.white(p * 0.85f));
		Ui.text(g, Type.small("Best " + best + (best == 1 ? " day" : " days") + "   ·   Launched " + Stats.launches() + (Stats.launches() == 1 ? " time" : " times")),
			tx, y + 96, Anim.white(p * 0.42f));

		// Share: saves the card as an image.
		float bs = 28, bx = x + W - PAD - bs, by = y + 14;
		float hv = hover("share", bx, by, bs, bs);
		Glass.fill(g, bx, by, bs, bs, 9, Anim.white(p * (0.05f + 0.08f * hv)));
		Glass.stroke(g, bx, by, bs, bs, 9, Anim.white(p * (0.12f + 0.2f * hv)));
		Text.icon(g, ICON_SHARE, 12, bx + bs / 2f, by + bs / 2f, Anim.white(p * (0.6f + 0.4f * hv)));
		if (hv > 0.01f) {
			Component tip = Type.small("Save as image");
			Ui.text(g, tip, bx + bs - Ui.textWidth(tip), by + bs + 6, Anim.white(p * 0.6f * hv));
		}
		hit(bx, by, bs, bs, this::share);
	}

	/** The player model at the angle the player dragged it to. */
	private void skinModel(GuiGraphicsExtractor g, float sx, float sy, float sw, float sh) {
		if (wide == null) {
			var models = Minecraft.getInstance().getEntityModels();
			wide = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
			slim = new Model.Simple(models.bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
		}
		PlayerSkin skin = skin();
		Vector2f a = g.pose().transformPosition(sx, sy, new Vector2f()), b = g.pose().transformPosition(sx + sw, sy + sh, new Vector2f());
		float scale = 0.97f * (b.y - a.y) / 2.125f;
		g.skin(skin.model() == PlayerModelType.SLIM ? slim : wide, skin.body().texturePath(), scale, rotX, rotY, -1.0625f,
			(int) a.x, (int) a.y, (int) b.x, (int) b.y);
	}

	// ---- tabs ----

	private void tabs(GuiGraphicsExtractor g, float p) {
		float tx = x + PAD, ty = y + 128, tw = (W - PAD * 2) / TABS.length, th = 24;
		Glass.fill(g, tx, ty, W - PAD * 2, th, 12, Anim.white(p * 0.04f));
		float sel = tabX.to(tab).get();
		Glass.fill(g, tx + sel * tw + 2, ty + 2, tw - 4, th - 4, 10, Anim.white(p * 0.13f));
		Glass.stroke(g, tx + sel * tw + 2, ty + 2, tw - 4, th - 4, 10, Anim.white(p * 0.22f));
		for (int i = 0; i < TABS.length; i++) {
			int idx = i;
			float bx = tx + i * tw;
			float hv = hover("tab" + i, bx, ty, tw, th);
			float on = 1f - Math.min(1f, Math.abs(sel - i));
			Component c = Type.small(TABS[i]);
			Ui.text(g, c, bx + tw / 2f - Ui.textWidth(c) / 2f, ty + th / 2f - 4.5f, Anim.white(p * (0.5f + 0.2f * hv + 0.3f * on)));
			hit(bx, ty, tw, th, () -> {
				if (tab != idx) {
					tab = idx;
					tabIn.snap(0f).to(1f);
				}
			});
		}
	}

	// ---- Overview: four numbers and the last 14 days ----

	private void overview(GuiGraphicsExtractor g, float top, float a) {
		String[][] tiles = {
			{"Played", Stats.time(Stats.totalTicks())},
			{"Today", Stats.time(Stats.day(LocalDate.now()))},
			{"Longest", Stats.time(Stats.longestSession())},
			{"Session", Stats.time(Stats.sessionTicks())}
		};
		char[] icons = {ICON_CLOCK, ICON_ACTIVITY, ICON_TROPHY, ICON_TIMER};
		float tw = (W - PAD * 2 - 24) / 4f, th = 50;
		for (int i = 0; i < 4; i++) {
			float tx = x + PAD + i * (tw + 8);
			float st = Anim.clamp01(a * 1.5f - i * 0.12f);
			float sy = top + (1f - st) * 6f;
			Glass.fill(g, tx, sy, tw, th, 11, Anim.white(st * 0.05f));
			Glass.stroke(g, tx, sy, tw, th, 11, Anim.white(st * 0.11f));
			Text.icon(g, icons[i], 9, tx + 14, sy + 14, Anim.white(st * 0.55f));
			Ui.text(g, Type.small(tiles[i][0]), tx + 24, sy + 10, Anim.white(st * 0.5f));
			Text.draw(g, Face.DISPLAY_SEMIBOLD, 13, Text.fit(Face.DISPLAY_SEMIBOLD, 13, tiles[i][1], tw - 16), tx + 9, sy + 24, Anim.white(st), 0);
		}

		// Activity: one bar a day, today brightest; hover a bar for its day.
		float gy = top + 66;
		Ui.text(g, Type.small("LAST 14 DAYS"), x + PAD, gy, Anim.white(a * 0.45f));
		LocalDate today = LocalDate.now();
		long max = 20 * 60;
		for (int i = 0; i < 14; i++) max = Math.max(max, Stats.day(today.minusDays(i)));
		float gw = W - PAD * 2, bw = (gw - 13 * 4) / 14f, bh = 56, by = gy + 16;
		String tip = null;
		for (int i = 0; i < 14; i++) {
			LocalDate d = today.minusDays(13 - i);
			long v = Stats.day(d);
			float bx = x + PAD + i * (bw + 4);
			float grow = Anim.clamp01(a * 1.8f - i * 0.05f);
			float h = v == 0 ? 2 : Math.max(4, bh * v / (float) max) * grow;
			float hv = hover("day" + i, bx - 2, by, bw + 4, bh);
			Glass.fill(g, bx, by, bw, bh, 4, Anim.white(a * 0.035f));
			Glass.fill(g, bx, by + bh - h, bw, h, Math.min(4, h / 2f), Anim.white(a * (i == 13 ? 0.9f : 0.42f + 0.4f * hv)));
			if (hv > 0.5f) tip = d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Lang.locale()) + " " + d.getDayOfMonth() + " "
				+ d.getMonth().getDisplayName(TextStyle.SHORT, Lang.locale()) + "   " + (v == 0 ? "not played" : Stats.time(v));
			if (d.getDayOfWeek() == DayOfWeek.MONDAY || i == 13) {
				Component l = i == 13 ? Type.small("Today") : Type.SMALL.raw(d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Lang.locale()));
				Ui.text(g, l, bx + bw / 2f - Ui.textWidth(l) / 2f, by + bh + 5, Anim.white(a * 0.35f));
			}
		}
		if (tip != null) {
			Component t = Type.small(tip);
			Ui.text(g, t, x + W - PAD - Ui.textWidth(t), gy, Anim.white(a * 0.8f));
		}
	}

	// ---- Stats: six counters and play time by game mode ----

	private void stats(GuiGraphicsExtractor g, float top, float a) {
		long kills = Stats.count("kills"), deaths = Stats.count("deaths");
		Object[][] cells = {
			{ICON_PICKAXE, "Blocks broken", String.format("%,d", Stats.count("broken"))},
			{ICON_HAMMER, "Blocks placed", String.format("%,d", Stats.count("placed"))},
			{ICON_SWORDS, "Kills", String.format("%,d", kills)},
			{ICON_SKULL, "Deaths", String.format("%,d", deaths) + (deaths > 0 ? String.format("   K/D %.2f", kills / (double) deaths) : "")},
			{ICON_FOOTPRINTS, "Walked", Stats.distance(Stats.count("walked"))},
			{ICON_PLANE, "Flown", Stats.distance(Stats.count("flown"))}
		};
		float cw = (W - PAD * 2 - 8) / 2f, ch = 32;
		for (int i = 0; i < cells.length; i++) {
			float cx = x + PAD + (i % 2) * (cw + 8), cy = top + (i / 2) * (ch + 6);
			float st = Anim.clamp01(a * 1.5f - i * 0.08f);
			cy += (1f - st) * 5f;
			Glass.fill(g, cx, cy, cw, ch, 10, Anim.white(st * 0.045f));
			Glass.stroke(g, cx, cy, cw, ch, 10, Anim.white(st * 0.1f));
			Text.icon(g, (Character) cells[i][0], 11, cx + 16, cy + ch / 2f, Anim.white(st * 0.6f));
			Ui.text(g, Type.small((String) cells[i][1]), cx + 30, cy + 6, Anim.white(st * 0.5f));
			Ui.text(g, Type.body((String) cells[i][2]), cx + 30, cy + 16, Anim.white(st));
		}

		// Time by mode: one bar split into parts, with a legend.
		float my0 = top + 3 * (ch + 6) + 6;
		Ui.text(g, Type.small("PLAY TIME BY MODE"), x + PAD, my0, Anim.white(a * 0.45f));
		Map<String, Long> modes = Stats.modes();
		long total = Math.max(1, modes.values().stream().mapToLong(Long::longValue).sum());
		float bx = x + PAD, bw = W - PAD * 2, by = my0 + 14;
		Glass.fill(g, bx, by, bw, 6, 3, Anim.white(a * 0.06f));
		float[] shades = {0.95f, 0.6f, 0.35f, 0.2f};
		int i = 0;
		float lx = bx;
		for (Map.Entry<String, Long> e : modes.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).toList()) {
			float shade = shades[Math.min(i, 3)];
			float part = bw * e.getValue() / total * a;
			Glass.fill(g, bx, by, Math.max(2, part), 6, Math.min(3, part / 2f), Anim.white(a * shade));
			bx += part;
			String label = e.getKey().substring(0, 1).toUpperCase(Locale.ROOT) + e.getKey().substring(1) + " " + Math.round(100f * e.getValue() / total) + "%";
			Component l = Type.small(label);
			Glass.fill(g, lx, by + 16, 6, 6, 3, Anim.white(a * shade));
			Ui.text(g, l, lx + 10, by + 14.5f, Anim.white(a * 0.6f));
			lx += 10 + Ui.textWidth(l) + 16;
			i++;
		}
		if (modes.isEmpty()) Ui.text(g, Type.small("Play a little and it fills in."), x + PAD, by + 14.5f, Anim.white(a * 0.45f));
	}

	// ---- Places: most played, click to join ----

	private void places(GuiGraphicsExtractor g, float top, float a) {
		List<Map.Entry<String, Stats.Place>> list = Stats.top(5);
		Minecraft mc = Minecraft.getInstance();
		boolean canJoin = mc.level == null;
		if (list.isEmpty()) {
			Ui.text(g, Type.small("Play a world or join a server and it shows up here."), x + PAD, top + 6, Anim.white(a * 0.5f));
			return;
		}
		long best = Math.max(1, list.get(0).getValue().ticks);
		float rh = 30;
		for (int i = 0; i < list.size(); i++) {
			Map.Entry<String, Stats.Place> e = list.get(i);
			Stats.Place pl = e.getValue();
			boolean server = e.getKey().startsWith("s:");
			String name = e.getKey().substring(2);
			float st = Anim.clamp01(a * 1.5f - i * 0.1f);
			float ry = top + i * rh + (1f - st) * 5f, rx = x + PAD, rw = W - PAD * 2;
			boolean joinable = canJoin && !pl.address.isEmpty();
			float hv = joinable ? hover("place" + i, rx, ry, rw, rh - 4) : 0f;
			if (hv > 0.01f) Glass.fill(g, rx - 4, ry - 2, rw + 8, rh - 2, 9, Anim.white(st * 0.07f * hv));

			FaviconTexture icon = icon(e.getKey(), pl, server);
			if (icon != null) Glass.image(g, icon.textureLocation(), rx, ry + 1, 22, 22, 6, Anim.white(st));
			else {
				Glass.fill(g, rx, ry + 1, 22, 22, 6, Anim.white(st * 0.06f));
				Text.icon(g, server ? ICON_SERVER : ICON_WORLD, 11, rx + 11, ry + 12, Anim.white(st * 0.7f));
			}
			float nx = rx + 30;
			Ui.text(g, Type.BODY.raw(Text.fit(Face.SEMIBOLD, 8.5f, name, rw - 130)), nx, ry + 2, Anim.white(st));
			String detail = (pl.lastJoined > 0 ? Stats.ago(pl.lastJoined) : "") + (server && pl.bestPing > 0 ? "   ·   best " + pl.bestPing + " ms" : "");
			Ui.text(g, Type.small(detail.isEmpty() ? (server ? "Server" : "World") : detail), nx, ry + 14, Anim.white(st * 0.45f));
			Component time = Type.small(Stats.time(pl.ticks));
			float right = rx + rw - (hv > 0.01f ? 22 * hv : 0);
			Ui.text(g, time, right - Ui.textWidth(time), ry + 3, Anim.white(st * 0.7f));
			float bar = 70 * pl.ticks / (float) best * st;
			Glass.fill(g, right - 70, ry + 16, 70, 3, 1.5f, Anim.white(st * 0.07f));
			Glass.fill(g, right - bar, ry + 16, Math.max(3, bar), 3, 1.5f, Anim.white(st * 0.6f));
			if (hv > 0.01f) Text.icon(g, ICON_PLAY, 10, rx + rw - 6, ry + 12, Anim.white(st * hv));
			if (joinable) hit(rx, ry, rw, rh - 4, () -> join(server, name, pl.address));
		}
		Ui.text(g, Type.small(canJoin ? "Click a row to jump straight in." : "Leave this world to join another from here."),
			x + PAD, top + 5 * rh + 2, Anim.white(a * 0.35f));
	}

	private @Nullable FaviconTexture icon(String key, Stats.Place pl, boolean server) {
		if (icons.containsKey(key)) return icons.get(key);
		FaviconTexture tex = null;
		try {
			byte[] bytes = null;
			Minecraft mc = Minecraft.getInstance();
			if (server && pl.icon != null) bytes = Base64.getDecoder().decode(pl.icon);
			else if (!server && !pl.address.isEmpty()) {
				Path file = mc.getLevelSource().getBaseDir().resolve(pl.address).resolve("icon.png");
				if (Files.isRegularFile(file)) bytes = Files.readAllBytes(file);
			}
			if (bytes != null) {
				tex = server ? FaviconTexture.forServer(mc.getTextureManager(), pl.address) : FaviconTexture.forWorld(mc.getTextureManager(), pl.address);
				tex.upload(NativeImage.read(bytes));
			}
		} catch (Exception e) {
			LOG.warn("Couldn't load the icon for {}", key, e);
			if (tex != null) tex.close();
			tex = null;
		}
		icons.put(key, tex);
		return tex;
	}

	private void join(boolean server, String name, String address) {
		Minecraft mc = Minecraft.getInstance();
		Screen here = mc.gui.screen();
		open = false;
		if (server) {
			ConnectScreen.startConnecting(here, mc, ServerAddress.parseString(address), new ServerData(name, address, ServerData.Type.OTHER), false, null);
		} else {
			mc.createWorldOpenFlows().openWorld(address, () -> mc.gui.setScreen(here));
		}
	}

	// ---- Badges ----

	private void badges(GuiGraphicsExtractor g, float top, float a) {
		List<Stats.Badge> all = Stats.ALL_BADGES;
		float cols = 4, cw = (W - PAD * 2 - 3 * 6) / cols, ch = 34;
		long got = all.stream().filter(b -> Stats.unlocked(b.id())).count();
		String tip = null;
		for (int i = 0; i < all.size(); i++) {
			Stats.Badge b = all.get(i);
			boolean on = Stats.unlocked(b.id());
			float bx = x + PAD + (i % 4) * (cw + 6), by = top + (i / 4) * (ch + 4);
			float st = Anim.clamp01(a * 1.6f - i * 0.03f);
			float hv = hover("badge" + i, bx, by, cw, ch);
			Glass.fill(g, bx, by, cw, ch, 9, Anim.white(st * (on ? 0.1f : 0.03f) + 0.04f * hv * st));
			Glass.stroke(g, bx, by, cw, ch, 9, Anim.white(st * (on ? 0.3f : 0.08f)));
			Text.icon(g, on ? b.icon() : ICON_LOCK, 10, bx + 13, by + ch / 2f, Anim.white(st * (on ? 0.95f : 0.3f)));
			Ui.text(g, Type.small(Text.fit(Face.MEDIUM, 7f, Lang.tr(b.title()), cw - 30)), bx + 24, by + ch / 2f - 4.5f, Anim.white(st * (on ? 0.9f : 0.4f)));
			if (hv > 0.5f) tip = b.title() + ":  " + b.about() + (on ? "   (unlocked)" : "");
		}
		float fy = top + 4 * (ch + 4) + 2;
		Ui.text(g, Type.small(tip != null ? tip : Lang.tr("%s of %s unlocked. Hover a badge to see how to get it.", got, all.size())), x + PAD, fy, Anim.white(a * (tip != null ? 0.75f : 0.4f)));
	}

	// ---- Accounts ----

	/** The rows that can be clicked are logins; the others are only play time. */
	private void accounts(GuiGraphicsExtractor g, float top, float a) {
		String current = Minecraft.getInstance().getUser().getName(), code = Accounts.code();
		if (!code.isEmpty()) {
			signIn(g, top, a, code);
			return;
		}
		Map<String, Long> times = Stats.accounts();
		Map<String, Accounts.Login> logins = new LinkedHashMap<>();
		for (Accounts.Login l : Accounts.others()) logins.put(l.name(), l);
		List<String> names = new java.util.ArrayList<>(List.of(current));
		names.addAll(logins.keySet());
		times.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).map(Map.Entry::getKey).filter(n -> !names.contains(n)).forEach(names::add);
		float rh = 30, foot = top + 4 * rh + 4;
		int pages = (names.size() + 3) / 4;
		page = Math.min(page, pages - 1);
		for (int i = 0; i < 4 && page * 4 + i < names.size(); i++) {
			String name = names.get(page * 4 + i);
			boolean me = name.equals(current);
			Accounts.Login login = logins.get(name);
			float st = Anim.clamp01(a * 1.5f - i * 0.1f);
			float ry = top + i * rh + (1f - st) * 5f, rx = x + PAD;
			float hv = login == null ? 0 : hover("account" + i, rx - 6, ry - 2, W - PAD * 2 + 12, rh - 2);
			if (hv > 0.01f) Glass.fill(g, rx - 6, ry - 2, W - PAD * 2 + 12, rh - 2, 9, Anim.white(st * 0.07f * hv));
			if (me) face(g, rx + 1, ry + 2, 20, st);
			else {
				Glass.fill(g, rx, ry + 1, 22, 22, 6, Anim.white(st * 0.08f));
				Text.icon(g, ICON_USER, 11, rx + 11, ry + 12, Anim.white(st * 0.6f));
			}
			Ui.text(g, Type.BODY.raw(name), rx + 30, ry + 2, Anim.white(st));
			Ui.text(g, Type.small(me ? "Signed in now" : login != null ? "Click to switch" : "Played on this PC"), rx + 30, ry + 14, Anim.white(st * (0.45f + 0.35f * hv)));
			Component time = Type.small(Stats.time(times.getOrDefault(name, 0L)));
			Ui.text(g, time, x + W - PAD - Ui.textWidth(time), ry + 8, Anim.white(st * 0.7f));
			if (login != null) hit(rx - 6, ry - 2, W - PAD * 2 + 12, rh - 2, () -> Accounts.use(login));
		}
		float right = x + W - PAD;
		if (pages > 1) right -= pill(g, "page", (page + 1) + " / " + pages, right, foot, a, () -> page = (page + 1) % pages) + 8;
		if (Accounts.available()) pill(g, "add", Accounts.busy() ? "Cancel" : "Add account", right, foot, a, Accounts::add);
		String say = Accounts.available() ? Accounts.status() : "Start Nyx with the Nyx Launcher to switch accounts here.";
		Ui.text(g, Type.small(say), x + PAD, foot + 7, Anim.white(a * 0.5f));
	}

	private void signIn(GuiGraphicsExtractor g, float top, float a, String code) {
		float w = Text.width(Face.DISPLAY_BOLD, 26, code, 0.12f);
		Text.draw(g, Face.DISPLAY_BOLD, 26, code, x + W / 2f - w / 2f, top + 26, Anim.white(a), 0.12f);
		Component how = Type.small(Accounts.status()), copied = Type.small("The code is copied, so you can paste it there");
		Ui.text(g, how, x + W / 2f - Ui.textWidth(how) / 2f, top + 8, Anim.white(a * 0.6f));
		Ui.text(g, copied, x + W / 2f - Ui.textWidth(copied) / 2f, top + 64, Anim.white(a * 0.45f));
		float foot = top + 4 * 30 + 4, right = x + W - PAD;
		right -= pill(g, "open", "Open the page again", right, foot, a, Accounts::open) + 8;
		pill(g, "cancel", "Cancel", right, foot, a, Accounts::cancel);
	}

	/** A small button that ends at right; returns its width. */
	private float pill(GuiGraphicsExtractor g, String key, String label, float right, float py, float a, Runnable run) {
		Component c = Type.small(label);
		float w = Ui.textWidth(c) + 22, h = 24, px = right - w, hv = hover(key, px, py, w, h);
		Glass.fill(g, px, py, w, h, h / 2f, Anim.white(a * (0.07f + 0.08f * hv)));
		Glass.stroke(g, px, py, w, h, h / 2f, Anim.white(a * (0.14f + 0.2f * hv)));
		Ui.text(g, c, px + 11, py + 7, Anim.white(a * (0.8f + 0.2f * hv)));
		hit(px, py, w, h, run);
		return w;
	}

	/** Another account: its skin has to be looked up again. */
	public static void forget() {
		profile = null;
	}

	// ---- Share ----

	/** Saves what is on screen inside the card's bounds to screenshots/, then opens it. */
	private void share() {
		Minecraft mc = Minecraft.getInstance();
		int x0 = px0, y0 = py0, w = px1 - px0, h = py1 - py0;
		if (w <= 0 || h <= 0) return;
		Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), full -> {
			int cw = Math.min(w, full.getWidth() - x0), chh = Math.min(h, full.getHeight() - y0);
			if (cw <= 0 || chh <= 0) {
				full.close();
				return;
			}
			NativeImage out = new NativeImage(cw, chh, false);
			for (int yy = 0; yy < chh; yy++) {
				for (int xx = 0; xx < cw; xx++) out.setPixel(xx, yy, full.getPixel(x0 + xx, y0 + yy));
			}
			full.close();
			Util.ioPool().execute(() -> {
				try (out) {
					Path dir = mc.gameDirectory.toPath().resolve("screenshots");
					Files.createDirectories(dir);
					Path file = dir.resolve("nyx-profile-" + DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss").format(java.time.LocalDateTime.now()) + ".png");
					out.writeToFile(file);
					mc.execute(() -> SystemToast.add(mc.gui.toastManager(), SHARE_TOAST, Component.literal(Lang.tr("Profile card saved")), Component.literal(file.getFileName().toString())));
					mc.execute(() -> com.mojang.blaze3d.Blaze3D.openPath(file));
				} catch (Exception e) {
					LOG.error("Couldn't save the profile card", e);
				}
			});
		});
	}
}
