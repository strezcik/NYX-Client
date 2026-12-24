package dev.nyxclient.screen.menu;

import dev.nyxclient.ui.Lang;
import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Text;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Singleplayer: the saved worlds as cards, newest first until you put them in an order of your own. */
public final class NyxWorldScreen extends NyxListScreen<LevelSummary> {
	private static final Logger LOGGER = LogUtils.getLogger();

	/** The order by hand, as folder names; missing while there is none. */
	private static final Path ORDER = FabricLoader.getInstance().getConfigDir().resolve("nyxclient").resolve("worlds.json");
	private static final char ICON_NEWEST = '\ue600';

	private List<String> order = List.of();
	private @Nullable CompletableFuture<List<LevelSummary>> loading;
	private @Nullable List<LevelSummary> worlds;
	private final Map<String, FaviconTexture> icons = new HashMap<>();

	public NyxWorldScreen(Screen parent) {
		super(Component.translatable("selectWorld.title"), parent, "Search worlds");
	}

	@Override
	protected void init() {
		super.init();
		reload();
	}

	private void reload() {
		worlds = null;
		selected = null;
		try {
			LevelStorageSource source = minecraft.getLevelSource();
			loading = source.loadLevelSummaries(source.findLevelCandidates()).exceptionally(e -> {
				LOGGER.error("Couldn't load level list", e);
				return List.of();
			});
		} catch (Exception e) {
			LOGGER.error("Couldn't load level list", e);
			loading = CompletableFuture.completedFuture(List.of());
		}
	}

	@Override
	protected @Nullable List<LevelSummary> entries() {
		if (worlds == null && loading != null && loading.isDone()) {
			List<LevelSummary> list = new ArrayList<>(loading.join());
			order = loadOrder();
			sort(list);
			worlds = list;
			list.forEach(this::loadIcon);
		}
		return worlds;
	}

	/** New worlds, which are in no order yet, come first. */
	private void sort(List<LevelSummary> list) {
		list.sort(Comparator.comparingInt((LevelSummary s) -> order.indexOf(s.getLevelId())).thenComparing(Comparator.comparingLong(LevelSummary::getLastPlayed).reversed()));
	}

	private static List<String> loadOrder() {
		if (!Files.isRegularFile(ORDER)) return List.of();
		try {
			String[] read = new Gson().fromJson(Files.readString(ORDER), String[].class);
			return read == null ? List.of() : Arrays.asList(read);
		} catch (Exception e) {
			LOGGER.warn("Couldn't read {}", ORDER, e);
			return List.of();
		}
	}

	@Override
	protected void move(LevelSummary s, int to) {
		worlds.remove(s);
		worlds.add(to, s);
	}

	@Override
	protected void saveOrder() {
		order = worlds.stream().map(LevelSummary::getLevelId).toList();
		try {
			Files.createDirectories(ORDER.getParent());
			Files.writeString(ORDER, new Gson().toJson(order));
		} catch (IOException e) {
			LOGGER.warn("Couldn't save {}", ORDER, e);
		}
	}

	private void newestFirst() {
		try {
			Files.deleteIfExists(ORDER);
		} catch (IOException e) {
			LOGGER.warn("Couldn't delete {}", ORDER, e);
		}
		order = List.of();
		sort(worlds);
	}

	private void loadIcon(LevelSummary s) {
		var path = s.getIcon();
		if (path == null || !Files.isRegularFile(path)) return;
		FaviconTexture icon = icons.computeIfAbsent(s.getLevelId(), id -> FaviconTexture.forWorld(minecraft.getTextureManager(), id));
		try (InputStream in = Files.newInputStream(path)) {
			icon.upload(NativeImage.read(in));
		} catch (Throwable t) {
			LOGGER.warn("Invalid icon for world {}", s.getLevelId(), t);
			icons.remove(s.getLevelId()).close();
		}
	}

	@Override
	public void removed() {
		super.removed();
		icons.values().forEach(FaviconTexture::close);
		icons.clear();
	}

	@Override
	protected String heading() {
		return "Singleplayer";
	}

	@Override
	protected String subheading() {
		if (worlds == null) return "Loading worlds…";
		return worlds.size() == 1 ? "1 world" : worlds.size() + " worlds";
	}

	@Override
	protected boolean matches(LevelSummary e, String q) {
		return e.getLevelName().toLowerCase(Locale.ROOT).contains(q) || e.getLevelId().toLowerCase(Locale.ROOT).contains(q);
	}

	@Override
	protected void card(GuiGraphicsExtractor g, LevelSummary s, float x, float y, float w, float h, float a, float hover, boolean sel) {
		float is = 40;
		FaviconTexture icon = icons.get(s.getLevelId());
		if (icon != null) {
			Glass.image(g, icon.textureLocation(), x + 10, y + 10, is, is, 10, Anim.white(a));
		} else {
			Glass.fill(g, x + 10, y + 10, is, is, 10, Anim.white(a * 0.08f));
			Text.icon(g, '', 18, x + 10 + is / 2f, y + 10 + is / 2f, Anim.white(a * 0.6f));
		}
		Glass.stroke(g, x + 10, y + 10, is, is, 10, Anim.white(a * 0.14f));
		// Hover reveals a play glyph over the icon.
		if (hover > 0.01f && s.primaryActionActive()) {
			Glass.fill(g, x + 10, y + 10, is, is, 10, Anim.alpha(a * 0.55f * hover) << 24);
			// Only the icon under the cursor plays; the rest of the card just selects.
			boolean onIcon = Ui.inside(mx, my, x + 10, y + 10, is, is);
			float pv = anim(List.of("play", s), onIcon);
			Text.icon(g, ICON_PLAY, 16 + 2 * pv, x + 10 + is / 2f + 1, y + 10 + is / 2f, Anim.white(a * hover * (0.75f + 0.25f * pv)));
		}

		float tx = x + 62;
		float right = x + w - 16;
		List<String> tags = new ArrayList<>();
		if (s.isHardcore()) tags.add("Hardcore");
		if (s.hasCommands()) tags.add("Cheats");
		if (s.isExperimental()) tags.add("Experimental");
		float tagX = right;
		for (int i = tags.size() - 1; i >= 0; i--) {
			Component tc = Type.small(tags.get(i));
			float tw = Ui.textWidth(tc) + 14;
			tagX -= tw;
			Glass.fill(g, tagX, y + 12, tw, 15, 7.5f, Anim.white(a * 0.07f));
			Glass.stroke(g, tagX, y + 12, tw, 15, 7.5f, Anim.white(a * 0.14f));
			Ui.text(g, tc, tagX + 7, y + 15, Anim.white(a * 0.75f));
			tagX -= 5;
		}
		Component ver = Type.SMALL.raw(s.getWorldVersionName().getString());
		Ui.text(g, ver, right - Ui.textWidth(ver), y + 36, Anim.white(a * 0.4f));

		float room = Math.min(tagX, right - Ui.textWidth(ver)) - tx - 12;
		Ui.textClipped(g, Type.BODY.raw(s.getLevelName()), tx, y + 13, room, Anim.white(a));
		String mode = capitalise(s.getGameMode().getName());
		String info = s.isLocked() || !s.primaryActionActive()
			? s.getInfo().getString()
			: mode + "  ·  " + played(s.getLastPlayed());
		Ui.textClipped(g, Type.small(info), tx, y + 29, room, Anim.white(a * 0.62f));
		Ui.textClipped(g, Type.SMALL.raw(s.getLevelId()), tx, y + 41, room, Anim.white(a * 0.32f));
	}

	private static String capitalise(String s) {
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	/** "Played just now", "Played 3 h ago", "Played yesterday", or a date. */
	private static String played(long millis) {
		if (millis <= 0) return "Never played";
		long ago = System.currentTimeMillis() - millis;
		long min = ago / 60_000;
		if (min < 1) return "Played just now";
		if (min < 60) return "Played " + min + " min ago";
		if (min < 60 * 24) return "Played " + (min / 60) + " h ago";
		LocalDate day = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate();
		if (day.equals(LocalDate.now().minusDays(1))) return "Played yesterday";
		return Lang.tr("Played %s", day.format(DateTimeFormatter.ofPattern("d MMM yyyy", Lang.locale())));
	}

	@Override
	protected List<Action> actions() {
		LevelSummary s = selected;
		boolean confirm = confirming();
		List<Action> all = new ArrayList<>(List.of(
			new Action(ICON_PLAY, "Play", s != null && s.primaryActionActive(), true, () -> activate(s)),
			new Action(ICON_PLUS, "Create", true, false, this::create),
			new Action(ICON_PENCIL, "Edit", s != null && s.canEdit(), false, () -> edit(s)),
			new Action(confirm ? ICON_CHECK : ICON_TRASH, confirm ? "Delete forever?" : "Delete", s != null && s.canDelete(), false, () -> delete(s))
		));
		if (worlds != null && !order.isEmpty()) all.add(new Action(ICON_NEWEST, "Newest first", true, false, this::newestFirst));
		return all;
	}

	@Override
	protected void activate(LevelSummary s) {
		if (s == null || !s.primaryActionActive()) return;
		String id = s.getLevelId();
		goThen(() -> minecraft.createWorldOpenFlows().openWorld(id, () -> minecraft.gui.setScreen(this)));
	}

	private void create() {
		goThen(() -> CreateWorldScreen.openFresh(minecraft, () -> minecraft.gui.setScreen(this)));
	}

	private void edit(LevelSummary s) {
		if (s == null) return;
		String id = s.getLevelId();
		LevelStorageSource.LevelStorageAccess access;
		try {
			access = minecraft.getLevelSource().validateAndCreateAccess(id);
		} catch (Exception e) {
			SystemToast.onWorldAccessFailure(minecraft, id);
			LOGGER.error("Failed to access level {}", id, e);
			reload();
			return;
		}
		try {
			EditWorldScreen screen = EditWorldScreen.create(minecraft, access, changed -> {
				access.safeClose();
				minecraft.gui.setScreen(this);
			});
			go(() -> screen);
		} catch (Exception e) {
			access.safeClose();
			SystemToast.onWorldAccessFailure(minecraft, id);
			LOGGER.error("Failed to load world data {}", id, e);
			reload();
		}
	}

	private void delete(LevelSummary s) {
		if (s == null) return;
		if (!confirming()) {
			confirmAt = System.currentTimeMillis();
			return;
		}
		confirmAt = 0;
		String id = s.getLevelId();
		try (LevelStorageSource.LevelStorageAccess access = minecraft.getLevelSource().createAccess(id)) {
			access.deleteLevel();
		} catch (Exception e) {
			SystemToast.onWorldDeleteFailure(minecraft, id);
			LOGGER.error("Failed to delete world {}", id, e);
		}
		FaviconTexture icon = icons.remove(id);
		if (icon != null) icon.close();
		reload();
	}

	@Override
	protected void empty(GuiGraphicsExtractor g, float cx, float cy, float t) {
		emptyState(g, cx, cy, '', "No worlds yet", "Create one and it will show up here.", t);
		float bw = 150;
		button(g, "empty:create", cx - bw / 2f, cy + 64, bw, 32, ICON_PLUS, "Create world", true, t, this::create);
	}
}
