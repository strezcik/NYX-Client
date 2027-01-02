package dev.nyxclient.plus;

import net.minecraft.core.Direction;
import static dev.nyxclient.plus.Fight.mc;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Palette;
import dev.nyxclient.ui.Trails;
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
import net.minecraft.world.item.Item;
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
	private static final Tracer ESP_LINES = new Tracer(ESP);


	public static final Flag CHAMS = flag("chams", "Chams", "Fills in what is hidden behind walls");
	static final Setting.Choice CHAMS_COLOR = CHAMS.choice("color", "Color", Palette.NAMES);
	static final Targets CHAMS_FOR = new Targets(CHAMS, true, false, false);
	private static final Tracer CHAMS_LINES = new Tracer(CHAMS);

	static final Flag VALUABLES = flag("item_esp", "Item ESP", "Shows valuable items on the ground through walls");
	static final Setting.Text VALUABLES_WHAT = VALUABLES.text("what", "Items", "diamond, netherite, ancient_debris, emerald, elytra, totem, golden_apple, shulker_box, beacon, nether_star, trident, mace", "Names, with commas", 300);
	static final Setting.Choice VALUABLES_COLOR = VALUABLES.choice("color", "Color", Palette.NAMES);
	static final Setting.Toggle VALUABLES_NAMES = VALUABLES.toggle("names", "Name and amount", true);
	private static final Tracer VALUABLES_LINES = new Tracer(VALUABLES);

	static final Flag STORAGE = flag("storage_esp", "Storage ESP", "Shows chests and other storage through walls");
	static final Setting.Text STORAGE_WHAT = STORAGE.text("what", "Blocks", "chest, barrel, shulker_box, hopper, spawner", "Names, with commas", 300);
	static final Setting.Choice STORAGE_COLOR = STORAGE.choice("color", "Color", Palette.NAMES);
	static final Setting.Slider STORAGE_FILL = STORAGE.slider("fill", "Fill", 15, 0, 60, 5, "%");
	private static final Tracer STORAGE_LINES = new Tracer(STORAGE);

	static final Flag SEARCH = flag("search", "Search", "Marks blocks you look for, through walls");
	static final Setting.Text SEARCH_WHAT = SEARCH.text("what", "Blocks", "ancient_debris, diamond_ore", "Names, with commas", 300);
	static final Setting.Slider SEARCH_RANGE = SEARCH.slider("range", "Range", 4, 1, 12, 1, " chunks");
	static final Setting.Choice SEARCH_COLOR = SEARCH.choice("color", "Color", Palette.NAMES);
	private static final Tracer SEARCH_LINES = new Tracer(SEARCH);

	static final Flag LIGHT = new Flag("light_esp", Category.RENDER, "Light ESP", "Shows the space lit by torches and lamps as glowing blocks", false) {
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
	private static final Tracer NAMES_LINES = new Tracer(NAMES);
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
	static final Setting.Slider CRUMBS_WIDTH = CRUMBS.slider("width", "Thickness", 0.12f, 0.04f, 0.5f, 0.02f, " blocks");
	static final Setting.Toggle CRUMBS_WALLS = CRUMBS.toggle("walls", "Through walls", false);
	static final Setting.Toggle CRUMBS_FADE = CRUMBS.toggle("fade", "Older parts are fainter", true);
	static final Flag LOGOUTS = flag("logout_spots", "Logout Spots", "Marks where players left the game");
	private static final Tracer LOGOUT_LINES = new Tracer(LOGOUTS);
	static final Flag NEW_CHUNKS = flag("new_chunks", "New Chunks", "Marks chunks nobody has been to: water and lava still settle there");
	static final Setting.Slider NEW_CHUNKS_Y = NEW_CHUNKS.slider("y", "Height", 64, -64, 320, 8, "");

	/** Lines from your crosshair to whatever a module shows, switched on in that module. */
	private static final class Tracer {
		final Setting.Toggle on;
		final Setting.Slider width;

		Tracer(Flag module) {
			on = module.toggle("tracers", "Tracers", false);
			width = module.slider("tracers_width", "Tracer thickness", 1.5f, 0.5f, 5, 0.5f, "");
		}

		void line(Vec3 to, int color) {
			if (!on.get()) return;
			var camera = mc().gameRenderer.mainCamera();
			Gizmos.line(camera.position().add(new Vec3(camera.forwardVector()).scale(0.5)), to, color, width.get()).setAlwaysOnTop();
		}

		void line(Entity e, float partial, int color) {
			line(e.getPosition(partial).add(0, e.getBbHeight() / 2, 0), color);
		}
	}

	private record Seen(AABB box, String name, int health, long tick) {
	}

	/** Blocks between two points of the way you came. */
	private static final double STEP = 0.5;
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
	private static final Map<Item, Boolean> VALUABLE = new HashMap<>();
	private static String valued = "";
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

	/** "diamond" fits everything made of it, "totem" the totem of undying. */
	static boolean valuable(Item i) {
		if (!valued.equals(VALUABLES_WHAT.get())) {
			valued = VALUABLES_WHAT.get();
			VALUABLE.clear();
		}
		return VALUABLE.computeIfAbsent(i, k -> {
			String id = "_" + BuiltInRegistries.ITEM.getKey(k).getPath() + "_";
			return VALUABLES_WHAT.list().stream().anyMatch(n -> id.contains("_" + n.replace("minecraft:", "").replace(' ', '_') + "_"));
		});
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

		if (CRUMBS.enabled() && (TRAIL.isEmpty() || TRAIL.peekLast().distanceToSqr(p.position()) > STEP * STEP)) {
			TRAIL.add(p.position());
			while (TRAIL.size() > CRUMBS_MOST.get() / STEP) TRAIL.poll();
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
			int[] shell = shell(cells(at, from));
			if (shell.length == 0) LIT.remove(at.asLong());
			else LIT.put(at.asLong(), shell);
		}
	}

	/** Lamp light where it beats the sky, 18 blocks each way: the section and what touches it. */
	private static byte[] cells(SectionPos at, int from) {
		var engine = mc().level.getLightEngine();
		var sky = engine.getLayerListener(LightLayer.SKY);
		byte[] out = new byte[18 * 18 * 18];
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = -1; i < 6; i++) {
			Direction d = i < 0 ? null : Direction.values()[i];
			int dx = d == null ? 0 : d.getStepX(), dy = d == null ? 0 : d.getStepY(), dz = d == null ? 0 : d.getStepZ();
			SectionPos next = at.offset(dx, dy, dz);
			DataLayer lit = engine.getLayerListener(LightLayer.BLOCK).getDataLayerData(next), day = sky.getDataLayerData(next);
			if (lit == null || lit.isEmpty()) continue;
			// Of a neighbor only the layer that touches this section.
			int x0 = dx < 0 ? 15 : 0, x1 = dx > 0 ? 0 : 15, y0 = dy < 0 ? 15 : 0, y1 = dy > 0 ? 0 : 15, z0 = dz < 0 ? 15 : 0, z1 = dz > 0 ? 0 : 15;
			for (int y = y0; y <= y1; y++) {
				for (int z = z0; z <= z1; z++) {
					for (int x = x0; x <= x1; x++) {
						int v = lit.get(x, y, z);
						if (v < from || (day != null ? day.get(x, y, z) : sky.getLightValue(pos.set(next.minBlockX() + x, next.minBlockY() + y, next.minBlockZ() + z))) >= v) continue;
						out[x + 16 * dx + 1 + (z + 16 * dz + 1) * 18 + (y + 16 * dy + 1) * 324] = (byte) v;
					}
				}
			}
		}
		return out;
	}

	/** The outside of the lit space as rectangles of one light level: axis it faces along, x, y, z, its two sizes, level. */
	public static int[] shell(byte[] lit) {
		int[] out = new int[70], step = {1, 324, 18}, at = new int[3];
		int size = 0;
		byte[] face = new byte[256];
		for (int axis = 0; axis < 3; axis++) {
			int u = axis == 0 ? 1 : 0, v = axis == 2 ? 1 : 2;
			for (int side = -1; side <= 1; side += 2) {
				for (int d = 0; d < 16; d++) {
					boolean any = false;
					for (int i = 0; i < 256; i++) {
						int cell = 343 + d * step[axis] + (i & 15) * step[u] + (i >> 4) * step[v];
						face[i] = lit[cell + side * step[axis]] == 0 ? lit[cell] : 0;
						any |= face[i] != 0;
					}
					for (int i = 0; any && i < 256; i++) {
						byte level = face[i];
						if (level == 0) continue;
						int a = i & 15, b = i >> 4, wide = 1, high = 1;
						while (a + wide < 16 && face[i + wide] == level) wide++;
						grow:
						for (; b + high < 16; high++) {
							for (int k = 0; k < wide; k++) if (face[i + high * 16 + k] != level) break grow;
						}
						for (int h = 0; h < high; h++) java.util.Arrays.fill(face, i + h * 16, i + h * 16 + wide, (byte) 0);
						at[axis] = side > 0 ? d + 1 : d;
						at[u] = a;
						at[v] = b;
						if (size + 7 > out.length) out = java.util.Arrays.copyOf(out, out.length * 2);
						out[size++] = axis;
						for (int k = 0; k < 3; k++) out[size++] = at[k];
						out[size++] = wide;
						out[size++] = high;
						out[size++] = level;
					}
				}
			}
		}
		return java.util.Arrays.copyOf(out, size);
	}

	// ---- each frame ----

	public static void submit(SubmitNodeStorage nodes, Vec3 camera) {
		if (CRUMBS.enabled() && !TRAIL.isEmpty() && mc().player != null) crumbs(nodes, camera);
		if (!LIGHT.enabled() || LIT.isEmpty()) return;
		WorldFx.add(nodes, LIGHT_WALLS.get() ? WorldFx.BLOCKS_THROUGH : WorldFx.BLOCKS, v -> {
			int left = 20000, rgb = Palette.argb(LIGHT_COLOR, 1) & 0xFFFFFF;
			float fill = LIGHT_FILL.get() / 100;
			for (var e : LIT.entrySet()) {
				int[] f = e.getValue();
				double sx = SectionPos.x(e.getKey()) * 16 - camera.x, sy = SectionPos.y(e.getKey()) * 16 - camera.y, sz = SectionPos.z(e.getKey()) * 16 - camera.z;
				for (int i = 0; i < f.length && left-- > 0; i += 7) {
					float x = (float) (sx + f[i + 1]), y = (float) (sy + f[i + 2]), z = (float) (sz + f[i + 3]), l = f[i + 6] / 15f;
					// Brighter towards the lamp.
					int color = Anim.alpha(fill * l * l) << 24 | net.minecraft.util.ARGB.srgbLerp(l * l * 0.6f, 0xFF000000 | rgb, -1) & 0xFFFFFF;
					for (int c = 0; c < 4; c++) {
						int a = c > 1 ? f[i + 4] : 0, b = c == 1 || c == 2 ? f[i + 5] : 0;
						v.addVertex(x + (f[i] == 0 ? 0 : a), y + (f[i] == 0 ? a : f[i] == 2 ? b : 0), z + (f[i] == 2 ? 0 : b)).setColor(color).setUv(a, b).setUv3(f[i + 4], f[i + 5]).setLineWidth(0);
					}
				}
			}
		});
	}

	private static void crumbs(SubmitNodeStorage nodes, Vec3 camera) {
		Vec3 lift = new Vec3(0, 0.06, 0).subtract(camera), here = mc().player.getPosition(mc().getDeltaTracker().getGameTimeDeltaPartialTick(true));
		List<List<Vec3>> ways = new ArrayList<>();
		List<Vec3> way = new ArrayList<>();
		Vec3 last = null;
		for (Vec3 v : TRAIL) {
			// Teleports start a new line.
			if (last != null && last.distanceToSqr(v) > 100) {
				ways.add(way);
				way = new ArrayList<>();
			}
			way.add(v.add(lift));
			last = v;
		}
		if (last.distanceToSqr(here) < 100) way.add(here.add(lift));
		ways.add(way);
		int rgb = Palette.argb(CRUMBS_COLOR, 1) & 0xFFFFFF;
		float all = TRAIL.size() + 1;
		WorldFx.add(nodes, CRUMBS_WALLS.get() ? WorldFx.TRAIL_THROUGH : WorldFx.TRAIL, v -> {
			int n = 0;
			for (List<Vec3> w : ways) {
				float[] age = new float[w.size()];
				for (int i = 0; i < age.length; i++, n++) age[i] = CRUMBS_FADE.get() ? 0.7f * (1 - n / all) : 0;
				Trails.ribbon(v, w, age, CRUMBS_WIDTH.get() / 2, 0.95f, rgb);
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
		Find.draw();
		if (ESP.enabled() && !ESP_STYLE.get().equals("Glow")) {
			GizmoStyle style = style(ESP_COLOR, ESP_STYLE.get().equals("Box") ? 0 : 0.2f);
			for (Entity e : mc().level.entitiesForRendering()) {
				if (esp(e)) Gizmos.cuboid(e.getBoundingBox().move(e.getPosition(partial).subtract(e.position())), style).setAlwaysOnTop();
			}
		}
		boolean esp = ESP.enabled() && ESP_LINES.on.get(), chams = CHAMS.enabled() && CHAMS_LINES.on.get(), names = NAMES.enabled() && NAMES_LINES.on.get();
		if (esp || chams || names) {
			for (Entity e : mc().level.entitiesForRendering()) {
				if (esp && esp(e)) ESP_LINES.line(e, partial, Palette.argb(ESP_COLOR, 0.8f));
				else if (chams && CHAMS_FOR.is(e)) CHAMS_LINES.line(e, partial, Palette.argb(CHAMS_COLOR, 0.8f));
				else if (names && farName(e)) NAMES_LINES.line(e, partial, Anim.white(0.8f));
			}
		}
		if (VALUABLES.enabled()) {
			GizmoStyle style = style(VALUABLES_COLOR, 0.2f);
			int color = Palette.argb(VALUABLES_COLOR, 0.8f), left = 300;
			Vec3 eye = mc().gameRenderer.mainCamera().position();
			for (Entity e : mc().level.entitiesForRendering()) {
				if (!(e instanceof ItemEntity i) || !valuable(i.getItem().getItem())) continue;
				if (left-- <= 0) break;
				Vec3 at = e.getPosition(partial);
				Gizmos.cuboid(e.getBoundingBox().move(at.subtract(e.position())).inflate(0.06), style).setAlwaysOnTop();
				VALUABLES_LINES.line(e, partial, color);
				if (!VALUABLES_NAMES.get()) continue;
				int n = i.getItem().getCount();
				// Grows with the distance, so it stays readable.
				float size = (float) Math.max(0.32, eye.distanceTo(at) * 0.035);
				Gizmos.billboardText(i.getItem().getHoverName().getString() + (n > 1 ? " x" + n : ""), at.add(0, 0.45 + size * 0.6, 0), TextGizmo.Style.whiteAndCentered().withScale(size)).setAlwaysOnTop();
			}
		}
		if (STORAGE.enabled()) {
			GizmoStyle style = style(STORAGE_COLOR, STORAGE_FILL.get() / 100);
			int color = Palette.argb(STORAGE_COLOR, 0.8f);
			for (AABB b : storage) {
				Gizmos.cuboid(b, style).setAlwaysOnTop();
				STORAGE_LINES.line(b.getCenter(), color);
			}
		}
		if (SEARCH.enabled()) {
			GizmoStyle style = style(SEARCH_COLOR, 0.15f);
			int left = 3000, color = Palette.argb(SEARCH_COLOR, 0.8f);
			for (List<AABB> l : FOUND.values()) {
				for (AABB b : l) {
					if (left-- <= 0) break;
					Gizmos.cuboid(b, style).setAlwaysOnTop();
					SEARCH_LINES.line(b.getCenter(), color);
				}
			}
		}
		if (LOGOUTS.enabled()) {
			for (Seen s : LEFT.values()) {
				LOGOUT_LINES.line(s.box.getCenter(), Anim.white(0.8f));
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
