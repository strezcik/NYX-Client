package dev.nyxclient.plus;

import static dev.nyxclient.plus.Fight.mc;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Palette;
import dev.nyxclient.ui.WorldFx;
import dev.nyxclient.ui.WorldTags;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Render modules. */
public final class See {
	static final Flag ESP = flag("esp", "ESP", "See players and mobs through walls");
	static final Setting.Choice ESP_STYLE = ESP.choice("style", "Style", "Glow", "Box", "Filled box");
	static final Setting.Choice ESP_COLOR = ESP.choice("color", "Color", Palette.NAMES);
	static final Targets ESP_FOR = new Targets(ESP, true, false, false);
	static final Setting.Toggle ESP_ITEMS = ESP.toggle("items", "Items on the ground", false);

	static final Flag TRACERS = flag("tracers", "Tracers", "Lines from your crosshair to others");
	static final Setting.Choice TRACERS_COLOR = TRACERS.choice("color", "Color", Palette.NAMES);
	static final Setting.Slider TRACERS_WIDTH = TRACERS.slider("width", "Thickness", 1.5f, 0.5f, 5, 0.5f, "");
	static final Targets TRACERS_FOR = new Targets(TRACERS, true, false, false);

	public static final Flag CHAMS = flag("chams", "Chams", "Fills in what is hidden behind walls");
	static final Setting.Choice CHAMS_COLOR = CHAMS.choice("color", "Color", Palette.NAMES);
	static final Targets CHAMS_FOR = new Targets(CHAMS, true, false, false);

	static final Flag STORAGE = flag("storage_esp", "Storage ESP", "Shows chests and other storage through walls");
	static final Setting.Text STORAGE_WHAT = STORAGE.text("what", "Blocks", "chest, barrel, shulker_box, hopper, spawner", "Names, with commas", 300);
	static final Setting.Choice STORAGE_COLOR = STORAGE.choice("color", "Color", Palette.NAMES);
	static final Setting.Slider STORAGE_FILL = STORAGE.slider("fill", "Fill", 15, 0, 60, 5, "%");

	static final Flag SEARCH = flag("search", "Search", "Marks blocks you look for, through walls");
	static final Setting.Text SEARCH_WHAT = SEARCH.text("what", "Blocks", "ancient_debris, diamond_ore", "Names, with commas", 300);
	static final Setting.Slider SEARCH_RANGE = SEARCH.slider("range", "Range", 4, 1, 12, 1, " chunks");
	static final Setting.Choice SEARCH_COLOR = SEARCH.choice("color", "Color", Palette.NAMES);

	static final Flag LIGHT = new Flag("light_esp", Category.RENDER, "Light ESP", "Shows through walls where the ground is lit by torches and lamps", false) {
		@Override
		protected void onDisable() {
			LIT.clear();
		}
	};
	static final Setting.Choice LIGHT_COLOR = LIGHT.choice("color", "Color", Palette.NAMES);
	static final Setting.Slider LIGHT_FROM = LIGHT.slider("from", "Light level from", 8, 1, 15, 1, "");
	static final Setting.Slider LIGHT_RANGE = LIGHT.slider("range", "Range", 6, 1, 12, 1, " chunks");
	static final Setting.Slider LIGHT_FILL = LIGHT.slider("fill", "Strength", 45, 10, 100, 5, "%");
	static final Setting.Toggle LIGHT_WALLS = LIGHT.toggle("walls", "Through walls", true);

	public static final Flag XRAY = flag("xray", "X-Ray", "Only shows the blocks you look for");
	static final Setting.Text XRAY_WHAT = XRAY.text("what", "Blocks", "ore, ancient_debris, chest, spawner, lava", "Names, with commas; ore means all ores", 300);

	public static final Flag NAMES = flag("far_names", "Far Nametags", "Names from any distance, also of sneaking players");
	public static final Freecam FREECAM = new Freecam();

	public static final Flag NO_RENDER = flag("no_render", "No Render", "Leaves things out, for a clear view or more FPS");
	static final Setting.Toggle NO_ITEMS = NO_RENDER.toggle("items", "Items on the ground", false);
	static final Setting.Toggle NO_XP = NO_RENDER.toggle("xp", "Experience orbs", true);
	static final Setting.Toggle NO_ARROWS = NO_RENDER.toggle("arrows", "Arrows and other projectiles", false);
	static final Setting.Toggle NO_STANDS = NO_RENDER.toggle("stands", "Armor stands", true);
	static final Setting.Toggle NO_FRAMES = NO_RENDER.toggle("frames", "Item frames and paintings", false);
	static final Setting.Toggle NO_SAND = NO_RENDER.toggle("sand", "Falling blocks", true);

	static final Flag CRUMBS = new Flag("breadcrumbs", Category.RENDER, "Breadcrumbs", "Draws the way you came", false) {
		@Override
		protected void onDisable() {
			TRAIL.clear();
		}
	};
	static final Setting.Choice CRUMBS_COLOR = CRUMBS.choice("color", "Color", Palette.NAMES);
	static final Setting.Slider CRUMBS_MOST = CRUMBS.slider("most", "Length", 1000, 100, 5000, 100, " blocks");
	static final Flag LOGOUTS = flag("logout_spots", "Logout Spots", "Marks where players left the game");
	static final Flag NEW_CHUNKS = flag("new_chunks", "New Chunks", "Marks chunks nobody has been to: water and lava still settle there");
	static final Setting.Slider NEW_CHUNKS_Y = NEW_CHUNKS.slider("y", "Height", 64, -64, 320, 8, "");

	private record Found(AABB box) {
	}

	private record Seen(AABB box, String name, int health, long tick) {
	}

	private static final ArrayDeque<Vec3> TRAIL = new ArrayDeque<>();
	private static final Map<UUID, Seen> PLAYERS = new HashMap<>(), LEFT = new HashMap<>();
	private static final Set<Long> FRESH = new HashSet<>();
	private static final Map<Long, List<AABB>> FOUND = new HashMap<>();
	/** By chunk section: x, y, z, length and light of every lit strip of ground. */
	private static final Map<Long, int[]> LIT = new HashMap<>();
	private static List<AABB> storage = List.of();
	private static Object level;
	private static long ticks;
	private static int scan, lightScan;
	private static String searched = "", xray = "";
	private static volatile List<String> xrayFor = List.of();
	private static final Map<Block, Boolean> XRAY_SHOWS = new ConcurrentHashMap<>();

	private See() {
	}

	private static Flag flag(String id, String name, String about) {
		return new Flag(id, Category.RENDER, name, about, false);
	}

	/** "ore" fits every ..._ore, "chest" also ender_chest. */
	static boolean fits(List<String> names, Block b) {
		String id = BuiltInRegistries.BLOCK.getKey(b).getPath();
		for (String n : names) {
			String want = n.replace("minecraft:", "").replace(' ', '_');
			if (id.equals(want) || id.endsWith("_" + want)) return true;
		}
		return false;
	}

	// ---- freecam ----

	public static final class Freecam extends Flag {
		final Setting.Slider speed = slider("speed", "Speed", 12, 2, 60, 1, " blocks/s");
		private Vec3 at = Vec3.ZERO, before = Vec3.ZERO;
		public float yaw, pitch;

		Freecam() {
			super("freecam", Category.RENDER, "Freecam", "Fly around with the camera while you stay where you are", false);
		}

		@Override
		protected void onEnable() {
			if (mc().player == null) return;
			var cam = mc().gameRenderer.mainCamera();
			yaw = cam.yRot();
			pitch = cam.xRot();
			before = at = cam.position();
			if (cam.isDetached()) return;
			// Steps back out of your head, as far as there is room.
			Vec3 out = at.subtract(Vec3.directionFromRotation(Math.max(pitch, 15), yaw).scale(2.6));
			var hit = mc().level.clip(new net.minecraft.world.level.ClipContext(at, out, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, mc().player));
			before = at = at.lerp(hit.getLocation(), 0.85);
		}

		@Override
		public void tick() {
			if (mc().player == null || !mc().player.isAlive()) setEnabled(false);
		}

		void keys(Input in) {
			before = at;
			double a = Math.toRadians(yaw), v = speed.get() / 20 * (in.sprint() ? 2 : 1);
			double side = (in.left() ? 1 : 0) - (in.right() ? 1 : 0), ahead = (in.forward() ? 1 : 0) - (in.backward() ? 1 : 0), up = (in.jump() ? 1 : 0) - (in.shift() ? 1 : 0);
			at = at.add((side * Math.cos(a) - ahead * Math.sin(a)) * v, up * v, (ahead * Math.cos(a) + side * Math.sin(a)) * v);
		}

		public Vec3 eye(float partial) {
			return before.lerp(at, partial);
		}

		/** Mouse units, as Entity.turn takes them. */
		public void turn(double x, double y) {
			yaw += (float) x * 0.15f;
			pitch = Mth.clamp(pitch + (float) y * 0.15f, -90, 90);
		}
	}

	// ---- called from the mixins ----

	public static boolean glows(Entity e) {
		return ESP.enabled() && ESP_STYLE.get().equals("Glow") && esp(e);
	}

	/** Must be drawn even where the game would skip it. */
	public static boolean shows(Entity e) {
		return glows(e) || chams(e) != 0 || farName(e);
	}

	public static boolean farName(Entity e) {
		return NAMES.enabled() && e instanceof Player && e != mc().player;
	}

	public static int glowColor() {
		return Palette.argb(ESP_COLOR, 1) & 0xFFFFFF;
	}

	private static boolean esp(Entity e) {
		return ESP_FOR.is(e) || ESP_ITEMS.get() && e instanceof ItemEntity;
	}

	/** Color for what is behind walls; 0 leaves it alone. */
	public static int chams(Entity e) {
		return CHAMS.enabled() && CHAMS_FOR.is(e) ? Palette.argb(CHAMS_COLOR, 1) : 0;
	}

	public static boolean hides(Entity e) {
		if (!NO_RENDER.enabled()) return false;
		return NO_ITEMS.get() && e instanceof ItemEntity || NO_XP.get() && e instanceof ExperienceOrb || NO_ARROWS.get() && e instanceof Projectile || NO_STANDS.get() && e instanceof ArmorStand
			|| NO_FRAMES.get() && e instanceof HangingEntity || NO_SAND.get() && e instanceof FallingBlockEntity;
	}

	/** From the threads that build chunks too. */
	public static boolean xrayHides(BlockState s) {
		return !xray.isEmpty() && !XRAY_SHOWS.computeIfAbsent(s.getBlock(), b -> fits(xrayFor, b));
	}

	public static boolean xrayOn() {
		return !xray.isEmpty();
	}

	public static void changed(BlockPos pos, BlockState s) {
		if (NEW_CHUNKS.enabled() && !s.getFluidState().isEmpty() && !s.getFluidState().isSource()) FRESH.add(ChunkPos.pack(pos));
	}

	public static void left(List<UUID> ids) {
		if (!LOGOUTS.enabled()) return;
		for (UUID id : ids) {
			Seen s = PLAYERS.get(id);
			if (s != null && ticks - s.tick <= 5) LEFT.put(id, s);
		}
	}

	// ---- each tick ----

	static void tick() {
		ticks++;
		String want = XRAY.enabled() ? XRAY_WHAT.get() : "";
		if (!want.equals(xray)) {
			xrayFor = XRAY_WHAT.list();
			XRAY_SHOWS.clear();
			xray = want;
			mc().levelExtractor.allChanged();
		}
		WorldTags.far = NAMES.enabled();
		LocalPlayer p = mc().player;
		if (p == null || mc().level != level) {
			level = mc().level;
			TRAIL.clear();
			PLAYERS.clear();
			LEFT.clear();
			FRESH.clear();
			FOUND.clear();
			LIT.clear();
			storage = List.of();
			if (p == null) return;
		}
		// From inside a hill the way out would count as covered.
		if (XRAY.enabled() || FREECAM.enabled() || dev.nyxclient.ui.CameraGlide.moving()) mc().smartCull = false;
		else if (!mc().smartCull) mc().smartCull = true;

		if (CRUMBS.enabled() && (TRAIL.isEmpty() || TRAIL.peekLast().distanceToSqr(p.position()) > 1)) {
			TRAIL.add(p.position());
			while (TRAIL.size() > CRUMBS_MOST.get()) TRAIL.poll();
		}
		if (LOGOUTS.enabled()) {
			for (Player o : mc().level.players()) {
				if (o == p) continue;
				PLAYERS.put(o.getUUID(), new Seen(o.getBoundingBox(), o.getScoreboardName(), Math.round(o.getHealth()), ticks));
				LEFT.remove(o.getUUID());
			}
		}
		if (!NEW_CHUNKS.enabled()) FRESH.clear();
		if (STORAGE.enabled() && ticks % 10 == 0) storage();
		if (SEARCH.enabled()) search();
		else FOUND.clear();
		if (LIGHT.enabled()) light();
	}

	private static void storage() {
		List<String> names = STORAGE_WHAT.list();
		List<AABB> out = new ArrayList<>();
		Map<Block, Boolean> known = new HashMap<>();
		ChunkPos c = mc().player.chunkPosition();
		int r = mc().options.getEffectiveRenderDistance();
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				LevelChunk chunk = mc().level.getChunkSource().getChunk(c.x() + x, c.z() + z, false);
				if (chunk == null) continue;
				for (var e : chunk.getBlockEntities().entrySet()) {
					if (known.computeIfAbsent(e.getValue().getBlockState().getBlock(), b -> fits(names, b))) out.add(box(e.getKey(), e.getValue().getBlockState()));
				}
			}
		}
		storage = out;
	}

	private static AABB box(BlockPos pos, BlockState s) {
		var shape = s.getShape(mc().level, pos);
		return shape.isEmpty() ? new AABB(pos) : shape.bounds().move(pos);
	}

	/** Goes round and round, a few chunk sections a tick; most are ruled out without looking at a single block. */
	private static void search() {
		String want = SEARCH_WHAT.get() + SEARCH_RANGE.get();
		if (!want.equals(searched)) {
			searched = want;
			FOUND.clear();
		}
		List<String> names = SEARCH_WHAT.list();
		int r = Math.round(SEARCH_RANGE.get()), side = 2 * r + 1, high = mc().level.getSectionsCount(), all = side * side * high;
		ChunkPos c = mc().player.chunkPosition();
		FOUND.keySet().removeIf(k -> Math.abs(SectionPos.x(k) - c.x()) > r || Math.abs(SectionPos.z(k) - c.z()) > r);
		Map<Block, Boolean> known = new HashMap<>();
		int full = 0;
		for (int n = 0; n < Math.min(all, 600) && full < 10; n++) {
			scan = (scan + 1) % all;
			int x = c.x() - r + scan % side, z = c.z() - r + scan / side % side, i = scan / side / side;
			LevelChunk chunk = mc().level.getChunkSource().getChunk(x, z, false);
			if (chunk == null) continue;
			var section = chunk.getSection(i);
			long key = SectionPos.asLong(x, mc().level.getSectionYFromSectionIndex(i), z);
			if (section.hasOnlyAir() || !section.maybeHas(s -> known.computeIfAbsent(s.getBlock(), b -> fits(names, b)))) {
				FOUND.remove(key);
				continue;
			}
			full++;
			List<AABB> out = new ArrayList<>();
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			int y0 = SectionPos.sectionToBlockCoord(mc().level.getSectionYFromSectionIndex(i));
			for (int b = 0; b < 4096; b++) {
				BlockState s = section.getBlockState(b & 15, b >> 8, b >> 4 & 15);
				if (known.computeIfAbsent(s.getBlock(), k -> fits(names, k))) out.add(box(pos.set((x << 4) + (b & 15), y0 + (b >> 8), (z << 4) + (b >> 4 & 15)), s));
			}
			if (out.isEmpty()) FOUND.remove(key);
			else FOUND.put(key, out);
		}
	}

	/** Round and round like search(); sections without any lamp light cost next to nothing. */
	private static void light() {
		int r = Math.round(LIGHT_RANGE.get()), side = 2 * r + 1, high = mc().level.getSectionsCount(), all = side * side * high, from = Math.round(LIGHT_FROM.get());
		ChunkPos c = mc().player.chunkPosition();
		LIT.keySet().removeIf(k -> Math.abs(SectionPos.x(k) - c.x()) > r || Math.abs(SectionPos.z(k) - c.z()) > r);
		var lamps = mc().level.getLightEngine().getLayerListener(LightLayer.BLOCK);
		var sky = mc().level.getLightEngine().getLayerListener(LightLayer.SKY);
		int full = 0;
		for (int n = 0; n < Math.min(all, 600) && full < 8; n++) {
			lightScan = (lightScan + 1) % all;
			int x = c.x() - r + lightScan % side, z = c.z() - r + lightScan / side % side, i = lightScan / side / side;
			LevelChunk chunk = mc().level.getChunkSource().getChunk(x, z, false);
			if (chunk == null) continue;
			SectionPos at = SectionPos.of(x, mc().level.getSectionYFromSectionIndex(i), z);
			DataLayer lit = lamps.getDataLayerData(at);
			if (lit == null || lit.isEmpty()) {
				LIT.remove(at.asLong());
				continue;
			}
			full++;
			DataLayer day = sky.getDataLayerData(at);
			var section = chunk.getSection(i);
			var below = i > 0 ? chunk.getSection(i - 1) : null;
			int[] out = new int[40];
			int size = 0;
			for (int y = 0; y < 16; y++) {
				for (int bz = 0; bz < 16; bz++) {
					int run = 0, level = 0;
					for (int bx = 0; bx <= 16; bx++) {
						int v = bx == 16 ? 0 : lit.get(bx, y, bz);
						if (v < from || day != null && day.get(bx, y, bz) >= v || section.getBlockState(bx, y, bz).canOcclude()
							|| !(y > 0 ? section.getBlockState(bx, y - 1, bz).canOcclude() : below != null && below.getBlockState(bx, 15, bz).canOcclude())) v = 0;
						if (run > 0 && v != level) {
							if (size + 5 > out.length) out = java.util.Arrays.copyOf(out, out.length * 2);
							out[size++] = at.minBlockX() + bx - run;
							out[size++] = at.minBlockY() + y;
							out[size++] = at.minBlockZ() + bz;
							out[size++] = run;
							out[size++] = level;
							run = 0;
						}
						level = v;
						if (v > 0) run++;
					}
				}
			}
			if (size == 0) LIT.remove(at.asLong());
			else LIT.put(at.asLong(), java.util.Arrays.copyOf(out, size));
		}
	}

	// ---- each frame ----

	public static void submit(SubmitNodeStorage nodes, Vec3 camera) {
		if (!LIGHT.enabled() || LIT.isEmpty()) return;
		WorldFx.add(nodes, LIGHT_WALLS.get() ? WorldFx.PLAIN_THROUGH : WorldFx.PLAIN, v -> {
			int left = 20000;
			int rgb = Palette.argb(LIGHT_COLOR, 1) & 0xFFFFFF;
			float fill = LIGHT_FILL.get() / 100;
			for (int[] lit : LIT.values()) {
				for (int i = 0; i < lit.length && left-- > 0; i += 5) {
					float x = (float) (lit[i] - camera.x), y = (float) (lit[i + 1] - camera.y + 0.01), z = (float) (lit[i + 2] - camera.z), l = lit[i + 4] / 15f;
					int color = Anim.alpha(fill * l * l) << 24 | rgb;
					for (int c = 0; c < 4; c++) v.addVertex(x + (c > 1 ? lit[i + 3] : 0), y, z + (c == 1 || c == 2 ? 1 : 0)).setColor(color).setUv(0, 0).setUv3(0, 0).setLineWidth(0);
				}
			}
		});
	}

	public static void draw() {
		LocalPlayer p = mc().player;
		if (p == null || mc().level == null) return;
		float partial = mc().getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Move.BLINK.draw();
		Help.draw();
		Plus.KILL_AURA.draw(partial);
		Fight.BACKTRACK.draw();
		Build.draw();
		if (ESP.enabled() && !ESP_STYLE.get().equals("Glow")) {
			GizmoStyle style = style(ESP_COLOR, ESP_STYLE.get().equals("Box") ? 0 : 0.2f);
			for (Entity e : mc().level.entitiesForRendering()) {
				if (esp(e)) Gizmos.cuboid(e.getBoundingBox().move(e.getPosition(partial).subtract(e.position())), style).setAlwaysOnTop();
			}
		}
		if (TRACERS.enabled()) {
			var camera = mc().gameRenderer.mainCamera();
			Vec3 from = camera.position().add(new Vec3(camera.forwardVector()).scale(0.5));
			int color = Palette.argb(TRACERS_COLOR, 0.8f);
			for (Entity e : mc().level.entitiesForRendering()) {
				if (TRACERS_FOR.is(e)) Gizmos.line(from, e.getPosition(partial).add(0, e.getBbHeight() / 2, 0), color, TRACERS_WIDTH.get()).setAlwaysOnTop();
			}
		}
		if (STORAGE.enabled()) {
			GizmoStyle style = style(STORAGE_COLOR, STORAGE_FILL.get() / 100);
			for (AABB b : storage) Gizmos.cuboid(b, style).setAlwaysOnTop();
		}
		if (SEARCH.enabled()) {
			GizmoStyle style = style(SEARCH_COLOR, 0.15f);
			int left = 3000;
			for (List<AABB> l : FOUND.values()) {
				for (AABB b : l) {
					if (left-- > 0) Gizmos.cuboid(b, style).setAlwaysOnTop();
				}
			}
		}
		if (CRUMBS.enabled()) {
			int color = Palette.argb(CRUMBS_COLOR, 0.9f);
			Vec3 last = null;
			for (Vec3 v : TRAIL) {
				Vec3 at = v.add(0, 0.05, 0);
				if (last != null && last.distanceToSqr(at) < 100) Gizmos.line(last, at, color, 2);
				last = at;
			}
		}
		if (LOGOUTS.enabled()) {
			for (Seen s : LEFT.values()) {
				Gizmos.cuboid(s.box, GizmoStyle.strokeAndFill(Anim.white(0.8f), 1.5f, Anim.white(0.1f))).setAlwaysOnTop();
				Gizmos.billboardText(s.name + " left, " + s.health + " hp", new Vec3(s.box.getCenter().x, s.box.maxY + 0.4, s.box.getCenter().z), TextGizmo.Style.whiteAndCentered()).setAlwaysOnTop();
			}
		}
		if (NEW_CHUNKS.enabled()) {
			double y = NEW_CHUNKS_Y.get();
			GizmoStyle style = GizmoStyle.strokeAndFill(Anim.white(0.7f), 1.5f, Anim.white(0.06f));
			for (long k : FRESH) {
				double x = ChunkPos.getX(k) << 4, z = ChunkPos.getZ(k) << 4;
				Gizmos.rect(new Vec3(x, y, z), new Vec3(x + 16, y, z), new Vec3(x + 16, y, z + 16), new Vec3(x, y, z + 16), style);
			}
		}
	}

	private static GizmoStyle style(Setting.Choice color, float fill) {
		int line = Palette.argb(color, 0.9f);
		return fill > 0 ? GizmoStyle.strokeAndFill(line, 1.5f, Palette.argb(color, fill)) : GizmoStyle.stroke(line, 1.5f);
	}
}
