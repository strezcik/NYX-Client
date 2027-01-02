package dev.nyxclient.plus;

import static dev.nyxclient.plus.Fight.mc;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.CoordSpoof;
import dev.nyxclient.ui.Lang;
import dev.nyxclient.ui.Palette;
import dev.nyxclient.ui.WorldLabels;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.waypoints.TrackedWaypoint;
import org.jspecify.annotations.Nullable;

/** Finds people and bases from what a server sends besides blocks and entities, so also where it hides those. */
public final class Find {
	public static final Locator LOCATOR = new Locator();
	public static final Noises NOISES = new Noises();
	public static final Hidden HIDDEN = new Hidden();
	public static final Entities ENTITIES = new Entities();

	private Find() {
	}

	private static void say(String text) {
		mc().gui.hud.getChat().addClientSystemMessage(Component.literal(text));
	}

	static void draw() {
		if (NOISES.enabled()) NOISES.draw();
		if (HIDDEN.enabled()) HIDDEN.draw();
		if (ENTITIES.enabled()) ENTITIES.draw();
	}

	private static boolean fits(Setting.Text names, Identifier id) {
		return names.list().stream().anyMatch(n -> id.getPath().endsWith(n.replace("minecraft:", "").replace(' ', '_')));
	}

	private static String name(Identifier id) {
		Block b = BuiltInRegistries.BLOCK.getValue(id);
		return b == Blocks.AIR ? id.getPath().replace("mob_", "").replace('_', ' ') : b.getName().getString();
	}

	/** One sign for all of a kind that stand close together. */
	private static List<WorldLabels.Label> grouped(Map<BlockPos, String> names, int color) {
		Map<String, List<BlockPos>> parts = new LinkedHashMap<>();
		names.forEach((p, name) -> parts.computeIfAbsent(SectionPos.asLong(p) + " " + name, k -> new ArrayList<>()).add(p));
		Vec3 me = mc().player.position();
		return parts.entrySet().stream().map(e -> {
			Vec3 at = Vec3.atCenterOf(e.getValue().getFirst());
			int n = e.getValue().size();
			return new WorldLabels.Label(at.add(0, 0.9, 0), e.getKey().substring(e.getKey().indexOf(' ') + 1), (n > 1 ? "x" + n + "   " : "") + far(at.distanceTo(me)), color);
		}).toList();
	}

	private static String far(double blocks) {
		return blocks < 1000 ? Math.round(blocks) + " m" : String.format(java.util.Locale.ROOT, "%.1f km", blocks / 1000);
	}

	/** The locator bar gets a bare direction for everyone far away. Directions from several places cross where they are. */
	public static final class Locator extends Flag {
		/** A direction to someone, in degrees, from where you were. */
		public record Bearing(double x, double z, double yaw) {
			double yawTo(Vec3 p) {
				return Math.toDegrees(Math.atan2(x - p.x, p.z - z));
			}
		}

		private static final class Person {
			final List<Bearing> bearings = new ArrayList<>();
			@Nullable Vec3 at;
			/** Measured and not told by the server; the first direction is older than it looks. */
			boolean about, stale, gone, told;
			double yaw;
		}

		/** A new direction comes with every half degree. */
		private static final double OFF = 0.7, SPREAD = 2;
		private static final int FEWEST = 4, MOST = 60, LABELS = 40;
		final Setting.Choice color = choice("color", "Color", Palette.NAMES);
		final Setting.Toggle all = toggle("all", "Also show who is not measured yet", true);
		final Setting.Toggle keep = toggle("keep", "Keep where someone was last", true);
		final Setting.Toggle tell = toggle("tell", "Tell me in chat", false);
		private final Map<String, Person> people = new LinkedHashMap<>();
		private @Nullable Object level;

		Locator() {
			super("player_locator", Category.RENDER, "Player Locator", "Works out where players are from the locator bar, however far away: move sideways to measure", false);
			WorldLabels.add(this::labels);
		}

		@Override
		protected void onEnable() {
			level = mc().level;
			if (mc().player == null) return;
			mc().player.connection.getWaypointManager().forEachWaypoint(mc().player, w -> {
				heard(w);
				Person p = people.get(key(w));
				if (p != null) p.stale = true;
			});
		}

		@Override
		protected void onDisable() {
			people.clear();
		}

		private static String key(TrackedWaypoint w) {
			return w.id().map(UUID::toString, s -> s);
		}

		public void heard(TrackedWaypoint w) {
			if (!enabled() || mc().player == null) return;
			if (level != mc().level) people.clear();
			level = mc().level;
			Vec3 me = mc().player.position();
			double yaw = w.yawAngleToCamera(mc().level, new TrackedWaypoint.Camera() {
				@Override
				public float yaw() {
					return 0;
				}

				@Override
				public Vec3 position() {
					return me;
				}
			}, e -> 1);
			if (Double.isNaN(yaw)) {
				if (!keep.get()) people.remove(key(w));
				else if (people.get(key(w)) instanceof Person p) p.gone = true;
				return;
			}
			Person p = people.computeIfAbsent(key(w), k -> new Person());
			p.gone = false;
			p.yaw = yaw;
			if (Double.isInfinite(w.distanceSquared(mc().player))) {
				if (p.stale) p.bearings.clear();
				p.stale = false;
				p.bearings.add(new Bearing(me.x, me.z, yaw));
				if (p.bearings.size() > MOST) p.bearings.removeFirst();
				Vec3 at = cross(p.bearings);
				if (at == null) return;
				p.at = new Vec3(at.x, me.y, at.z);
				p.about = true;
			} else {
				// Nearer ones come as x and z of the chunk, or x, y and z of the block.
				var buf = new FriendlyByteBuf(Unpooled.buffer());
				w.writeContents(buf);
				int a = buf.readVarInt(), b = buf.readVarInt();
				p.about = !buf.isReadable();
				p.at = p.about ? new Vec3((a << 4) + 8, me.y, (b << 4) + 8) : new Vec3(a + 0.5, b, buf.readVarInt() + 0.5);
				p.bearings.clear();
			}
			if (p.told || !tell.get()) return;
			p.told = true;
			say(Lang.tr("%s is at %s", name(key(w)), where(p)));
		}

		/** Where all directions meet; forgets the old ones when they no longer do, as after someone moved. Null if it can't be told. */
		public static @Nullable Vec3 cross(List<Bearing> from) {
			for (; from.size() >= FEWEST; from.removeFirst()) {
				double xx = 0, xz = 0, zz = 0, x = 0, z = 0, spread = 0;
				for (Bearing b : from) {
					double c = Math.cos(Math.toRadians(b.yaw)), s = Math.sin(Math.toRadians(b.yaw)), d = c * b.x + s * b.z;
					xx += c * c;
					xz += c * s;
					zz += s * s;
					x += c * d;
					z += s * d;
					spread = Math.max(spread, Math.abs(Mth.wrapDegrees(b.yaw - from.getLast().yaw)));
				}
				if (spread < SPREAD) return null;
				double det = xx * zz - xz * xz;
				Vec3 at = new Vec3((zz * x - xz * z) / det, 0, (xx * z - xz * x) / det);
				if (from.stream().allMatch(b -> Math.abs(Mth.wrapDegrees(b.yaw - b.yawTo(at))) < OFF)) return at;
			}
			return null;
		}

		/** For the test. */
		public @Nullable Vec3 at(UUID who) {
			Person p = people.get(who.toString());
			return p == null ? null : p.at;
		}

		private static String name(String key) {
			try {
				var info = mc().getConnection().getPlayerInfo(UUID.fromString(key));
				return info == null ? "?" : dev.nyxclient.ui.NameHide.text(info.getProfile().name());
			} catch (IllegalArgumentException e) {
				return key;
			}
		}

		private static String where(Person p) {
			return (p.about ? "~" : "") + CoordSpoof.x(Mth.floor(p.at.x)) + ", " + CoordSpoof.z(Mth.floor(p.at.z));
		}

		private List<WorldLabels.Label> labels() {
			if (!enabled() || people.isEmpty() || level != mc().level) return List.of();
			Vec3 me = mc().player.position(), eye = mc().gameRenderer.mainCamera().position();
			return people.entrySet().stream().filter(e -> e.getValue().at != null || all.get() && !e.getValue().gone)
				.sorted(Comparator.comparingDouble(e -> e.getValue().at == null ? 1e18 : e.getValue().at.distanceToSqr(me))).limit(LABELS).map(e -> {
					Person p = e.getValue();
					if (p.at == null) return new WorldLabels.Label(eye.add(Vec3.directionFromRotation(0, (float) p.yaw).scale(30000)), name(e.getKey()), "", Palette.argb(color, 0.6f));
					return new WorldLabels.Label(p.about ? new Vec3(p.at.x, eye.y, p.at.z) : p.at.add(0, 2, 0), name(e.getKey()), where(p) + "   " + far(Math.hypot(p.at.x - me.x, p.at.z - me.z)), Palette.argb(color, p.gone ? 0.5f : 1));
				}).toList();
		}
	}

	/** Chests, pistons, pickaxes and people are heard up to 64 blocks away, whether the server shows them or not. */
	public static final class Noises extends Flag {
		private enum Kind { OPENED, MACHINES, MINING, PEOPLE }

		private record Noise(Kind kind, String text, int times, long at) {
		}

		private static final int MOST = 300;
		private static final Pattern OPENED = Pattern.compile("block\\.(.*(chest|barrel|shulker_box|door|fence_gate))\\.(open|close)"),
			MACHINES = Pattern.compile("block\\.(piston|dispenser|crafter|comparator|.*button|lever|.*pressure_plate|tripwire|note_block|anvil|grindstone|smithing_table|brewing_stand|enchantment_table|beacon|respawn_anchor|composter)\\..*|ui\\..*"),
			MINING = Pattern.compile("block\\..*\\.(break|place)|item\\.(shovel|hoe|axe|bucket|bone_meal|flintandsteel)\\..*"),
			PEOPLE = Pattern.compile("entity\\.(player|generic\\.(eat|drink)|ender_pearl|experience_bottle|fishing_bobber|firework_rocket)\\b.*|item\\.(armor|crossbow|trident|shield|totem|spyglass|goat_horn|mace|elytra)\\b.*");

		final Setting.Choice color = choice("color", "Color", Palette.NAMES);
		final Setting.Slider near = slider("near", "Not closer than", 8, 0, 32, 1, " blocks"), keep = slider("keep", "Keep for", 5, 1, 60, 1, " min");
		private final Map<Kind, Setting.Toggle> wanted = new EnumMap<>(Map.of(Kind.OPENED, toggle("opened", "Chests and doors", true), Kind.MACHINES, toggle("machines", "Redstone and workstations", true),
			Kind.MINING, toggle("mining", "Mining and building", true), Kind.PEOPLE, toggle("people", "Players", true)));
		private final Map<BlockPos, Noise> heard = new LinkedHashMap<>();
		private @Nullable Object level;

		Noises() {
			super("noise_finder", Category.RENDER, "Noise Finder", "Marks where chests open, pistons move and people mine, also where you see nothing", false);
			WorldLabels.add(this::labels);
		}

		@Override
		protected void onDisable() {
			heard.clear();
		}

		private void add(BlockPos pos, Kind kind, String text) {
			if (!enabled() || !wanted.get(kind).get() || mc().player == null || pos.closerToCenterThan(mc().player.position(), near.get())) return;
			if (level != mc().level) heard.clear();
			level = mc().level;
			// Put at the end again: the oldest go first.
			Noise old = heard.remove(pos);
			heard.put(pos.immutable(), new Noise(kind, text, old == null ? 1 : old.times + 1, System.currentTimeMillis()));
			if (heard.size() > MOST) heard.remove(heard.keySet().iterator().next());
		}

		public void sound(Identifier id, double x, double y, double z) {
			if (!enabled()) return;
			String s = id.getPath();
			Kind kind = OPENED.matcher(s).matches() ? Kind.OPENED : MACHINES.matcher(s).matches() ? Kind.MACHINES : MINING.matcher(s).matches() ? Kind.MINING : PEOPLE.matcher(s).matches() ? Kind.PEOPLE : null;
			if (kind == null) return;
			var known = mc().getSoundManager().getSoundEvent(id);
			Component subtitle = known == null ? null : known.getSubtitle();
			add(BlockPos.containing(x, y, z), kind, subtitle != null ? subtitle.getString() : s.substring(s.indexOf('.') + 1).replaceAll("[._]", " "));
		}

		/** A chest's lid, a piston's arm and the like. */
		public void moved(BlockPos pos, Block block) {
			add(pos, block instanceof BaseEntityBlock ? Kind.OPENED : Kind.MACHINES, block.getName().getString());
		}

		public void mined(BlockPos pos) {
			add(pos, Kind.MINING, Lang.tr("Mining"));
		}

		public void event(int type, BlockPos pos, int data) {
			if (type == LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK) {
				Block broken = Block.stateById(data).getBlock();
				// Sheep eat grass, and plants fall off by themselves.
				if (broken != Blocks.GRASS_BLOCK && broken.defaultDestroyTime() > 0.2f) add(pos, Kind.MINING, broken.getName().getString());
				return;
			}
			Block from = switch (type) {
				case LevelEvent.SOUND_DISPENSER_DISPENSE, LevelEvent.SOUND_DISPENSER_FAIL, LevelEvent.SOUND_DISPENSER_PROJECTILE_LAUNCH -> Blocks.DISPENSER;
				case LevelEvent.SOUND_CRAFTER_CRAFT, LevelEvent.SOUND_CRAFTER_FAIL -> Blocks.CRAFTER;
				case LevelEvent.SOUND_ANVIL_BROKEN, LevelEvent.SOUND_ANVIL_USED, LevelEvent.SOUND_ANVIL_LAND -> Blocks.ANVIL;
				case LevelEvent.SOUND_PLAY_JUKEBOX_SONG -> Blocks.JUKEBOX;
				case LevelEvent.SOUND_BREWING_STAND_BREW -> Blocks.BREWING_STAND;
				case LevelEvent.SOUND_GRINDSTONE_USED -> Blocks.GRINDSTONE;
				case LevelEvent.SOUND_SMITHING_TABLE_USED -> Blocks.SMITHING_TABLE;
				case LevelEvent.COMPOSTER_FILL -> Blocks.COMPOSTER;
				default -> null;
			};
			if (from != null) add(pos, Kind.MACHINES, from.getName().getString());
			else if (type == LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH) add(pos, Kind.MINING, Items.BONE_MEAL.getDefaultInstance().getHoverName().getString());
		}

		@Override
		public void tick() {
			long oldest = System.currentTimeMillis() - (long) (keep.get() * 60_000);
			heard.values().removeIf(n -> n.at < oldest);
		}

		/** For the test: what was heard there, null if nothing. */
		public @Nullable String at(BlockPos pos) {
			Noise n = heard.get(pos);
			return n == null ? null : n.text;
		}

		public List<String> all() {
			return heard.values().stream().map(n -> n.text + " x" + n.times).toList();
		}

		void draw() {
			if (level != mc().level) return;
			GizmoStyle style = GizmoStyle.strokeAndFill(Palette.argb(color, 0.9f), 1.5f, Palette.argb(color, 0.15f));
			for (BlockPos p : heard.keySet()) Gizmos.cuboid(new AABB(p), style).setAlwaysOnTop();
		}

		/** One for each part of a base, with the last thing heard there. */
		private List<WorldLabels.Label> labels() {
			if (!enabled() || heard.isEmpty() || level != mc().level) return List.of();
			Map<Long, WorldLabels.Label> out = new HashMap<>();
			Map<Long, Integer> times = new HashMap<>();
			Vec3 me = mc().player.position();
			heard.forEach((p, n) -> {
				long part = SectionPos.asLong(p);
				Vec3 at = Vec3.atCenterOf(p);
				int all = times.merge(part, n.times, Integer::sum);
				out.put(part, new WorldLabels.Label(at.add(0, 0.9, 0), n.text, (all > 1 ? "x" + all + "   " : "") + far(at.distanceTo(me)), Palette.argb(color, 1)));
			});
			return List.copyOf(out.values());
		}
	}

	/** What a server shows as plain rock or air but still gives away: what the block there holds, and that it changes. */
	public static final class Hidden extends Flag {
		private static final int MOST = 3000, NEAR = 8, RESENT = 16, SETTLED = 5000;
		final Setting.Text what = text("what", "Blocks", "chest, barrel, shulker_box, hopper, furnace, smoker, spawner, dispenser, dropper, crafter, brewing_stand, beacon, enchanting_table, sign, bed, banner", "Names, with commas", 300);
		final Setting.Choice color = choice("color", "Color", Palette.NAMES);
		final Setting.Toggle changes = toggle("changes", "Also hidden changes", true);
		final Setting.Slider keep = slider("keep", "Keep changes for", 5, 1, 60, 1, " min");
		/** Filled while off too, or only chunks that come later would count; empty wherever nothing is hidden. */
		private final Map<BlockPos, Identifier> blocks = new LinkedHashMap<>();
		private final Map<BlockPos, Long> changed = new LinkedHashMap<>();
		private final Map<Long, List<BlockPos>> now = new HashMap<>();
		/** When each chunk came: for a moment the server repeats what it has just sent. */
		private final Map<ChunkPos, Long> came = new HashMap<>();
		private @Nullable Object level;

		Hidden() {
			super("hidden_blocks", Category.RENDER, "Hidden Blocks", "Marks chests and other blocks a server hides but still gives away", false);
			WorldLabels.add(this::labels);
		}

		private void check() {
			if (level == mc().level) return;
			level = mc().level;
			blocks.clear();
			changed.clear();
			now.clear();
			came.clear();
		}

		public void chunk(ClientboundLevelChunkWithLightPacket packet) {
			check();
			blocks.keySet().removeIf(p -> p.getX() >> 4 == packet.x() && p.getZ() >> 4 == packet.z());
			came.put(new ChunkPos(packet.x(), packet.z()), System.currentTimeMillis());
			packet.chunkData().forEachBlockEntityTag(packet.x(), packet.z(), (pos, type, tag) -> given(pos, type));
		}

		/** The server tells what the block there holds; it is hidden if the block shown can't hold that. */
		public void given(BlockPos pos, BlockEntityType<?> type) {
			check();
			if (!mc().level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return;
			ENTITIES.given(pos, type);
			if (type.isValid(mc().level.getBlockState(pos))) return;
			blocks.put(pos.immutable(), BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type));
			if (blocks.size() > MOST) blocks.remove(blocks.keySet().iterator().next());
		}

		/** A change after which everything looks the same: the real one is behind it. */
		void changing(BlockPos pos, BlockState to) {
			if (!enabled() || !changes.get() || mc().player == null || !to.isAir() && !to.isSolidRender() || mc().level.getBlockState(pos) != to || pos.closerToCenterThan(mc().player.position(), NEAR)
				|| System.currentTimeMillis() - came.getOrDefault(ChunkPos.containing(pos), 0L) < SETTLED) return;
			now.computeIfAbsent(SectionPos.asLong(pos), k -> new ArrayList<>()).add(pos.immutable());
		}

		@Override
		public void tick() {
			check();
			long time = System.currentTimeMillis();
			// Many at once is the server sending a place again.
			now.values().stream().filter(l -> l.size() <= RESENT).flatMap(List::stream).forEach(p -> {
				changed.remove(p);
				changed.put(p, time);
				if (changed.size() > MOST) changed.remove(changed.keySet().iterator().next());
			});
			now.clear();
			changed.values().removeIf(at -> time - at > keep.get() * 60_000);
			came.values().removeIf(at -> time - at > SETTLED);
			if (level != null) blocks.keySet().removeIf(p -> mc().level.getBlockState(p).hasBlockEntity());
		}

		@Override
		protected void onDisable() {
			changed.clear();
			now.clear();
		}

		/** For the test. */
		public Set<BlockPos> blocks() {
			return Set.copyOf(blocks.keySet());
		}

		public Set<BlockPos> changed() {
			return Set.copyOf(changed.keySet());
		}

		void draw() {
			if (level != mc().level) return;
			GizmoStyle style = GizmoStyle.strokeAndFill(Palette.argb(color, 0.9f), 1.5f, Palette.argb(color, 0.15f)), faint = GizmoStyle.stroke(Palette.argb(color, 0.6f), 1.5f);
			blocks.forEach((p, id) -> {
				if (fits(what, id)) Gizmos.cuboid(new AABB(p), style).setAlwaysOnTop();
			});
			for (BlockPos p : changed.keySet()) Gizmos.cuboid(new AABB(p), faint).setAlwaysOnTop();
		}

		private List<WorldLabels.Label> labels() {
			if (!enabled() || level != mc().level || blocks.isEmpty() && changed.isEmpty()) return List.of();
			Map<BlockPos, String> names = new LinkedHashMap<>();
			blocks.forEach((p, id) -> {
				if (fits(what, id)) names.put(p, name(id));
			});
			for (BlockPos p : changed.keySet()) names.putIfAbsent(p, Lang.tr("Hidden change"));
			return grouped(names, Palette.argb(color, 1));
		}
	}

	/** Everything the server ever said a block holds, by chunk, by itself or by showing the block; hiding it again changes nothing here. */
	public static final class Entities extends Flag {
		private static final int MOST = 10_000, DRAWN = 3000, NEAR = 8;
		final Setting.Text what = text("what", "Blocks", "", "Names, with commas; empty for all", 300);
		final Setting.Choice color = choice("color", "Color", Palette.NAMES);
		final Setting.Toggle only = toggle("only", "Only what is hidden now", false);
		private final Map<BlockPos, Identifier> saved = new LinkedHashMap<>();
		private List<BlockPos> shown = List.of(), hidden = List.of();
		private List<WorldLabels.Label> labels = List.of();
		private @Nullable Object level;
		private int ticks;

		Entities() {
			super("block_entity_debug", Category.RENDER, "Block Entity Debug", "Keeps every chest, spawner and the like the server has sent, until you rejoin or go out of range", false);
			WorldLabels.add(() -> enabled() && level == mc().level ? labels : List.of());
		}

		private void check() {
			if (level == mc().level) return;
			level = mc().level;
			saved.clear();
			shown = hidden = List.of();
			labels = List.of();
		}

		/** Also while off, so that what came before is there when it is switched on. */
		private void save(BlockPos pos, Identifier id) {
			check();
			saved.put(pos.immutable(), id);
			if (saved.size() > MOST) saved.remove(saved.keySet().iterator().next());
		}

		public void given(BlockPos pos, BlockEntityType<?> type) {
			BlockState s = mc().level.getBlockState(pos);
			save(pos, type.isValid(s) ? BuiltInRegistries.BLOCK.getKey(s.getBlock()) : BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type));
		}

		void changing(BlockPos pos, BlockState to) {
			if (to.hasBlockEntity()) save(pos, BuiltInRegistries.BLOCK.getKey(to.getBlock()));
		}

		/** Right in front of you and not there: taken away, not hidden. */
		private static boolean gone(BlockPos pos) {
			if (!pos.closerToCenterThan(mc().player.position(), NEAR) || mc().level.getBlockState(pos).hasBlockEntity()) return false;
			var hit = mc().level.clip(new ClipContext(mc().player.getEyePosition(), Vec3.atCenterOf(pos), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc().player));
			return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
		}

		@Override
		public void tick() {
			check();
			if (ticks++ % 10 != 0 || mc().player == null || level == null) return;
			ChunkPos here = mc().player.chunkPosition();
			int range = mc().options.getEffectiveRenderDistance();
			saved.keySet().removeIf(p -> Math.max(Math.abs((p.getX() >> 4) - here.x()), Math.abs((p.getZ() >> 4) - here.z())) > range || gone(p));
			List<BlockPos> see = new ArrayList<>(), not = new ArrayList<>();
			Map<BlockPos, String> names = new LinkedHashMap<>();
			saved.forEach((p, id) -> {
				boolean now = mc().level.getBlockState(p).hasBlockEntity();
				if (now && only.get() || !what.list().isEmpty() && !fits(what, id)) return;
				(now ? see : not).add(p);
				names.put(p, now ? name(id) : Lang.tr("%s, hidden", name(id)));
			});
			shown = see;
			hidden = not;
			labels = grouped(names, Palette.argb(color, 1));
		}

		/** For the test. */
		public Set<BlockPos> saved() {
			return Set.copyOf(saved.keySet());
		}

		/** Filled where it is hidden now. */
		void draw() {
			if (level != mc().level) return;
			GizmoStyle full = GizmoStyle.strokeAndFill(Palette.argb(color, 0.9f), 1.5f, Palette.argb(color, 0.2f)), faint = GizmoStyle.stroke(Palette.argb(color, 0.5f), 1.5f);
			hidden.stream().limit(DRAWN).forEach(p -> Gizmos.cuboid(new AABB(p), full).setAlwaysOnTop());
			shown.stream().limit(DRAWN).forEach(p -> Gizmos.cuboid(new AABB(p), faint).setAlwaysOnTop());
		}
	}
}
