package dev.nyxclient.plus;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.ChunkMarks;
import dev.nyxclient.ui.Lang;
import dev.nyxclient.ui.Palette;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/** Marks chunks where someone lives or was, with a picture of what gave them away. Only looks at what the server sent anyway. */
public final class Sus extends Flag {
	public enum Sign {
		PLAYERS("Player activity"), REDSTONE("Redstone"), STORAGE("Storage and workstations"), PLACED("Blocks only players place"), GROWN("Plants that had long to grow"), FARMS("Farms"), LIGHTS("Torches underground"), THINGS("Frames, stands and pets");

		final String text;

		Sign(String text) {
			this.text = text;
		}
	}

	/** Blocks that count, by the end of their name; one point marks a chunk at the normal sensitivity. The first that fits wins. */
	private static final Object[][] BLOCKS = {
		{Sign.REDSTONE, "redstone_wire:0.03, repeater:0.1, comparator:0.12, observer:0.12, sticky_piston:0.07, piston:0.05, hopper:0.07, dispenser:0.05, dropper:0.06, crafter:0.2, redstone_lamp:0.05, redstone_block:0.08"},
		{Sign.STORAGE, "shulker_box:1, ender_chest:0.8, enchanting_table:1, beacon:1.5, anvil:0.6, brewing_stand:0.4, respawn_anchor:1, lodestone:1, conduit:1.5, jukebox:0.5, trapped_chest:0.25, chest:0.12, barrel:0.1, blast_furnace:0.1, smoker:0.1, furnace:0.08, crafting_table:0.1, bed:0.15"},
		{Sign.PLACED, "nether_portal:0.2, scaffolding:0.15, iron_block:0.2, diamond_block:0.5, emerald_block:0.5, netherite_block:1, slime_block:0.15, honey_block:0.15"},
		{Sign.FARMS, "wheat:0.02, carrots:0.02, potatoes:0.02, beetroots:0.02, nether_wart:0.03, composter:0.1, beehive:0.3"},
		{Sign.LIGHTS, "torch:0.08, lantern:0.12, campfire:0.2"}};
	private static final List<String> MACHINES = List.of("redstone_wire", "redstone_torch", "redstone_wall_torch", "repeater", "comparator", "observer", "piston", "moving_piston", "piston_head", "dispenser", "dropper", "crafter", "copper_bulb", "note_block", "powered_rail", "activator_rail", "detector_rail", "redstone_lamp"),
		SWITCHES = List.of("lever", "button", "fence_gate", "trapdoor");

	private enum Special { NONE, SCORE, TURNED, END, COBBLED, KELP, BUD, CLUSTER, COCOA, NEST, VILLAGE, CITY, TRIAL, MINE }

	private record Rule(Special kind, @Nullable Sign sign, float points) {
		static final Rule NONE = new Rule(Special.NONE, null, 0);
	}

	private static final class Spot {
		/** From blocks and things standing there, and from what was seen to happen. */
		final Map<Sign, Float> still = new EnumMap<>(Sign.class), live = new EnumMap<>(Sign.class);
		final Map<Sign, Item> why = new EnumMap<>(Sign.class);
		@Nullable ItemStack head;
		boolean village, told;
		int stayed, top;
		/** Points from chests, beds and the like, which villages have too. */
		float common;
		long scanned = -10000;
	}

	private static final Map<BlockState, Rule> RULES = new HashMap<>();
	private static final int AGAIN = 400, NEAR = 8, BLAST = 5, STAYS = 100;

	private final Setting.Choice mode = choice("mode", "Looks for", "Everything", "Bases", "Activity right now", "Old plants", "Own choice");
	private final Setting.Slider sensitivity = slider("sensitivity", "Sensitivity", 5, 1, 10, 1, ""), range = slider("range", "Range", 16, 2, 32, 1, " chunks");
	private final Setting.Toggle walls = toggle("walls", "See through walls", true);
	private final Setting.Choice height = choice("height", "Height of the marks", "On the ground", "Where you are");
	private final Setting.Choice color = choice("color", "Color", Palette.NAMES);
	private final Setting.Slider fill = slider("fill", "Fill", 15, 0, 60, 5, "%");
	private final Setting.Toggle tell = toggle("tell", "Tell me in chat", false);
	private final Map<Sign, Setting.Toggle> own = new EnumMap<>(Sign.class);

	private final Map<ChunkPos, Spot> spots = new HashMap<>();
	private final Map<ChunkPos, Integer> dug = new HashMap<>();
	private List<ChunkMarks.Mark> marks = List.of();
	private @Nullable Object level;
	private int at;
	private long ticks;

	Sus() {
		super("sus_chunks", Category.RENDER, "Sus Chunk Finder", "Marks chunks where someone lives or was, with a picture of why", false);
		// They count for Own choice only.
		for (Sign s : Sign.values()) own.put(s, toggle("sign_" + s.name().toLowerCase(java.util.Locale.ROOT), s.text, true));
		ChunkMarks.add(() -> !enabled() || marks.isEmpty() || level != mc().level ? ChunkMarks.Group.NONE : new ChunkMarks.Group(marks, Palette.argb(color, 1), fill.get() / 100, walls.get()));
	}

	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	@Override
	protected void onDisable() {
		clear();
	}

	private void clear() {
		spots.clear();
		dug.clear();
		marks = List.of();
	}

	private boolean wants(Sign s) {
		return switch (mode.get()) {
			case "Bases" -> s != Sign.PLAYERS && s != Sign.GROWN;
			case "Activity right now" -> s == Sign.PLAYERS || s == Sign.REDSTONE;
			case "Old plants" -> s == Sign.GROWN;
			case "Own choice" -> own.get(s).get();
			default -> true;
		};
	}

	/** For the test: what a chunk is marked for. */
	public List<Sign> signs(ChunkPos c) {
		Spot s = spots.get(c);
		return s == null ? List.of() : signs(c, s);
	}

	private List<Sign> signs(ChunkPos c, Spot s) {
		float need = 5 / sensitivity.get();
		List<Sign> out = new ArrayList<>();
		for (Sign k : Sign.values()) if (wants(k) && points(c, s, k, need) >= need) out.add(k);
		out.sort(Comparator.comparingDouble((Sign k) -> -points(c, s, k, need)));
		return out;
	}

	private float points(ChunkPos c, Spot s, Sign k, float need) {
		float still = mode.get().equals("Activity right now") ? 0 : s.still.getOrDefault(k, 0f), live = s.live.getOrDefault(k, 0f);
		if (still + live >= need && (k == Sign.FARMS || k == Sign.STORAGE) && village(c)) still -= k == Sign.FARMS ? still * 0.85f : s.common * 0.65f;
		return still + live;
	}

	private boolean village(ChunkPos c) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				Spot s = spots.get(new ChunkPos(c.x() + x, c.z() + z));
				if (s != null && s.village) return true;
			}
		}
		return false;
	}

	// ---- what happens while you are there ----

	/** The server is about to change a block. */
	void changing(BlockPos pos, BlockState now) {
		if (!enabled() || mc().level == null || mc().player == null || level != mc().level) return;
		BlockState old = mc().level.getBlockState(pos);
		// Your own work is no news.
		if (old == now || pos.closerToCenterThan(mc().player.position(), NEAR)) return;
		ChunkPos c = ChunkPos.containing(pos);
		String was = name(old), is = name(now);
		if (ends(MACHINES, was) || ends(MACHINES, is)) live(c, Sign.REDSTONE, 0.125f);
		else if (old.getBlock() == now.getBlock()) {
			if (ends(SWITCHES, is)) live(c, Sign.PLAYERS, 0.5f);
		} else if (now.getFluidState().createLegacyBlock() == now ? made(old) : made(now) && old.canBeReplaced()) dug.merge(c, 1, Integer::sum);
	}

	/** Solid, and nothing that comes or goes by itself. */
	private static boolean made(BlockState s) {
		return s.isSolidRender() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.ICE) && !s.is(BlockTags.ENDERMAN_HOLDABLE) && !(s.getBlock() instanceof FallingBlock)
			&& !List.of("stone", "cobblestone", "obsidian", "basalt", "melon", "pumpkin", "snow_block", "magma_block", "farmland", "dirt_path").contains(name(s)) || name(s).endsWith("torch");
	}

	private void live(ChunkPos c, Sign s, float points) {
		spots.computeIfAbsent(c, k -> new Spot()).live.merge(s, points, Float::sum);
	}

	private static String name(BlockState s) {
		return BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
	}

	private static boolean ends(List<String> names, String id) {
		for (String n : names) if (id.equals(n) || id.endsWith("_" + n)) return true;
		return false;
	}

	// ---- each tick ----

	@Override
	public void tick() {
		if (level != mc().level) {
			clear();
			level = mc().level;
		}
		if (level == null || mc().player == null) return;
		ticks++;
		// A creeper takes many blocks at once, a pickaxe one after the other.
		dug.forEach((c, n) -> {
			if (n <= BLAST) live(c, Sign.PLAYERS, n / 6f);
		});
		dug.clear();
		scan();
		if (ticks % 20 != 0) return;
		things();
		mark();
	}

	/** Goes round and round, for at most a millisecond a tick. */
	private void scan() {
		int r = Math.min(Math.round(range.get()), mc().options.getEffectiveRenderDistance()), side = 2 * r + 1;
		ChunkPos here = mc().player.chunkPosition();
		long start = System.nanoTime();
		for (int n = 0; n < side * side && System.nanoTime() - start < 1_000_000; n++) {
			at = (at + 1) % (side * side);
			LevelChunk chunk = mc().level.getChunkSource().getChunk(here.x() - r + at % side, here.z() - r + at / side, false);
			if (chunk == null) continue;
			Spot s = spots.computeIfAbsent(chunk.getPos(), k -> new Spot());
			if (ticks - s.scanned < AGAIN) continue;
			s.scanned = ticks;
			blocks(chunk, s);
		}
	}

	private static Rule rule(BlockState state) {
		return RULES.computeIfAbsent(state, s -> {
			String id = name(s);
			// Ocean monuments and big ore veins.
			if (id.equals("sea_lantern") || id.startsWith("raw_")) return Rule.NONE;
			if (id.equals("deepslate")) return s.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y ? Rule.NONE : new Rule(Special.TURNED, Sign.PLACED, 0.5f);
			if (id.startsWith("end_stone")) return new Rule(Special.END, Sign.PLACED, 0.3f);
			if (id.startsWith("cobbled_deepslate")) return new Rule(Special.COBBLED, Sign.PLACED, 0.12f);
			Special special = switch (id) {
				case "kelp" -> Special.KELP;
				case "small_amethyst_bud", "medium_amethyst_bud", "large_amethyst_bud" -> Special.BUD;
				case "amethyst_cluster" -> Special.CLUSTER;
				case "cocoa" -> Special.COCOA;
				case "bee_nest" -> Special.NEST;
				case "bell" -> Special.VILLAGE;
				case "sculk" -> Special.CITY;
				case "trial_spawner", "vault", "tuff_bricks" -> Special.TRIAL;
				case "rail", "cobweb" -> Special.MINE;
				default -> null;
			};
			if (special != null) return new Rule(special, null, 0);
			for (Object[] row : BLOCKS) {
				for (String entry : ((String) row[1]).split(", ")) {
					String want = entry.substring(0, entry.indexOf(':'));
					if (id.equals(want) || id.endsWith("_" + want) && !id.startsWith("redstone_")) return new Rule(Special.SCORE, (Sign) row[0], Float.parseFloat(entry.substring(entry.indexOf(':') + 1)));
				}
			}
			return Rule.NONE;
		});
	}

	private void blocks(LevelChunk chunk, Spot spot) {
		boolean end = chunk.getLevel().dimension() == Level.END;
		int[] seen = new int[Special.values().length];
		int kelp = 0, cocoa = 0, honey = 0;
		float common = 0;
		Map<Sign, Map<Item, Float>> sums = new EnumMap<>(Sign.class);
		var pos = new BlockPos.MutableBlockPos();
		for (int i = 0; i < chunk.getSectionsCount(); i++) {
			var section = chunk.getSection(i);
			if (section.hasOnlyAir() || !section.maybeHas(s -> rule(s) != Rule.NONE)) continue;
			int y0 = chunk.getSectionYFromSectionIndex(i) << 4;
			for (int b = 0; b < 4096; b++) {
				BlockState s = section.getBlockState(b & 15, b >> 8, b >> 4 & 15);
				Rule rule = rule(s);
				if (rule == Rule.NONE) continue;
				int y = y0 + (b >> 8);
				seen[rule.kind.ordinal()]++;
				float points = switch (rule.kind) {
					case SCORE -> rule.sign == Sign.LIGHTS && y >= 40 ? 0 : end && rule.sign == Sign.STORAGE && !name(s).endsWith("shulker_box") ? rule.points * 0.3f : rule.points;
					case TURNED -> rule.points;
					case END -> end ? 0 : rule.points;
					case COBBLED -> y > 16 ? rule.points : 0;
					default -> 0;
				};
				if (rule.sign == Sign.STORAGE && rule.points < 0.3f) common += points;
				if (points > 0) sums.computeIfAbsent(rule.sign, k -> new HashMap<>()).merge(s.is(Blocks.NETHER_PORTAL) ? Items.OBSIDIAN : s.getBlock().asItem(), points, Float::sum);
				// Longer than kelp is when the world is made.
				if (rule.kind == Special.KELP && chunk.getBlockState(pos.set(b & 15, y - 11, b >> 4 & 15)).is(Blocks.KELP_PLANT)) kelp++;
				if (rule.kind == Special.COCOA && s.getValue(CocoaBlock.AGE) == 2) cocoa++;
				if (rule.kind == Special.NEST && s.getValue(BeehiveBlock.HONEY_LEVEL) == 5) honey++;
			}
		}
		int clusters = seen[Special.CLUSTER.ordinal()], buds = clusters + seen[Special.BUD.ordinal()], pods = seen[Special.COCOA.ordinal()];
		Map<Item, Float> grown = sums.computeIfAbsent(Sign.GROWN, k -> new HashMap<>());
		grown.put(Items.KELP, kelp / 6f);
		// In a new geode about every fourth bud is a full one.
		grown.put(Items.AMETHYST_CLUSTER, buds >= 10 && clusters > buds * 0.7f ? clusters / 10f : 0);
		grown.put(Items.COCOA_BEANS, pods >= 8 && cocoa > pods * 0.9f ? cocoa / 8f : 0);
		grown.put(Items.HONEYCOMB, honey / 2f);
		// Ancient cities, trial chambers and mineshafts come with all of this by themselves.
		if (seen[Special.CITY.ordinal()] >= 20 || seen[Special.TRIAL.ordinal()] >= 20) sums.keySet().removeAll(List.of(Sign.REDSTONE, Sign.STORAGE, Sign.LIGHTS));
		if (seen[Special.MINE.ordinal()] >= 6) sums.remove(Sign.LIGHTS);
		spot.common = sums.containsKey(Sign.STORAGE) ? common : 0;
		spot.village = seen[Special.VILLAGE.ordinal()] > 0;
		for (Sign k : Sign.values()) {
			if (k == Sign.THINGS) continue;
			Map<Item, Float> by = sums.getOrDefault(k, Map.of());
			spot.still.put(k, by.values().stream().reduce(0f, Float::sum));
			by.entrySet().stream().max(Map.Entry.comparingByValue()).ifPresent(e -> spot.why.put(k, e.getKey()));
		}
		int top = chunk.getMinY();
		for (int i = 0; i < 256; i++) top = Math.max(top, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, i & 15, i >> 4) + 1);
		spot.top = top;
	}

	private void things() {
		Map<ChunkPos, Map<Item, Float>> sums = new HashMap<>();
		for (Entity e : mc().level.entitiesForRendering()) {
			ChunkPos c = e.chunkPosition();
			if (e instanceof Player p) {
				// Characters some servers put up are not in the player list.
				if (p == mc().player || mc().getConnection().getPlayerInfo(p.getUUID()) == null) continue;
				Spot s = spots.computeIfAbsent(c, k -> new Spot());
				if ((s.stayed += 20) < STAYS) continue;
				s.live.merge(Sign.PLAYERS, 5f, Math::max);
				s.head = new ItemStack(Items.PLAYER_HEAD);
				s.head.set(DataComponents.PROFILE, ResolvableProfile.createResolved(p.getGameProfile()));
				continue;
			}
			// Holograms.
			if (e.isInvisible()) continue;
			String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
			float points = switch (id) {
				case "item_frame" -> 0.15f;
				case "glow_item_frame", "armor_stand" -> 0.3f;
				case "painting" -> 0.2f;
				case "hopper_minecart" -> 1;
				default -> id.endsWith("boat") || id.endsWith("raft") ? 0.3f : e instanceof TamableAnimal t && t.isTame() ? 0.5f : e.hasCustomName() ? 0.3f : e instanceof Animal ? 0.05f : 0;
			};
			if (points == 0) continue;
			Item item = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id));
			sums.computeIfAbsent(c, k -> new HashMap<>()).merge(item == Items.AIR ? Items.NAME_TAG : item, points, Float::sum);
		}
		spots.forEach((c, s) -> {
			if (mc().level.getChunkSource().hasChunk(c.x(), c.z())) s.still.remove(Sign.THINGS);
		});
		sums.forEach((c, by) -> {
			Spot s = spots.computeIfAbsent(c, k -> new Spot());
			s.still.put(Sign.THINGS, by.values().stream().reduce(0f, Float::sum));
			s.why.put(Sign.THINGS, by.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey());
		});
	}

	private void mark() {
		List<ChunkMarks.Mark> out = new ArrayList<>();
		ChunkPos here = mc().player.chunkPosition();
		// Nothing there and long gone: a flight across the world would pile them up.
		spots.entrySet().removeIf(e -> !mc().level.getChunkSource().hasChunk(e.getKey().x(), e.getKey().z()) && signs(e.getKey(), e.getValue()).isEmpty());
		boolean ground = height.get().equals("On the ground") && !mc().level.dimensionType().hasCeiling();
		for (var e : spots.entrySet()) {
			ChunkPos c = e.getKey();
			Spot s = e.getValue();
			if (Math.max(Math.abs(c.x() - here.x()), Math.abs(c.z() - here.z())) > range.get()) continue;
			List<Sign> signs = signs(c, s);
			if (signs.isEmpty()) continue;
			if (!s.told) {
				s.told = true;
				if (tell.get()) mc().gui.hud.getChat().addClientSystemMessage(Component.literal(Lang.tr("Sus chunk at %s: %s", c.getMiddleBlockX() + ", " + c.getMiddleBlockZ(), String.join(", ", signs.stream().map(k -> Lang.tr(k.text)).toList()))));
			}
			out.add(new ChunkMarks.Mark(c, (ground && s.scanned >= 0 ? s.top : Math.floor(mc().player.getY())) + 0.05, signs.stream().limit(3).map(k -> icon(k, s)).toList()));
		}
		marks = out;
	}

	private static ItemStack icon(Sign k, Spot s) {
		return switch (k) {
			case PLAYERS -> s.head != null ? s.head : new ItemStack(Items.PLAYER_HEAD);
			case REDSTONE -> new ItemStack(Items.REDSTONE);
			default -> new ItemStack(s.why.getOrDefault(k, Items.CHEST));
		};
	}
}
