package dev.nyxclient.module.impl;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.mixin.PieChartAccess;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.ChunkMarks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.util.profiling.ProfileResults;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Reads which kinds of blocks the F3 pie chart lists, then asks the server for fewer and fewer chunks. A kind that leaves the
 * chart was in one of the chunks that just went away. From two or three places that leaves one chunk.
 * It never looks at blocks or where they are, only at the names in the chart and at which chunks are there at all.
 */
public final class PieFinder extends Flag {
	private static final String PATH = "root\u001etick\u001eblockEntities";
	private static final int NEAREST = 2, REREAD = 100;
	private final Map<String, Setting.Toggle> kinds = new LinkedHashMap<>();
	private final Setting.Toggle marks = toggle("marks", "Mark the chunks", true);
	public final Setting.Toggle walls = toggle("walls", "See through walls", true);
	private ItemStack icon = ItemStack.EMPTY;

	private enum Step { LOOK, STILL, SCAN, WALK }

	private Step step = Step.LOOK;
	private @Nullable ClientLevel level;
	private @Nullable ChunkPos centre, goal;
	/** Extra chunks this server sends around the distance asked for, as measured. */
	private int extra;
	private int wait, distance, start, still, steady, late;
	private double lastX, lastZ;
	private boolean reading, follows;
	private Set<ChunkPos> loaded = Set.of(), before = Set.of();
	private Set<String> listed = Set.of();
	/** Kinds whose known one was still in sight while the chart was read. */
	private final Set<String> old = new HashSet<>();
	/** For each kind: groups of chunks of which at least one has it, where it is known not to be, and where it was found. */
	private final Map<String, List<Set<ChunkPos>>> areas = new HashMap<>();
	private final Map<String, Set<ChunkPos>> empty = new HashMap<>(), found = new HashMap<>();
	private final Set<ChunkPos> scanned = new HashSet<>();
	private Set<ChunkPos> shown = Set.of();

	public PieFinder() {
		super("pie_finder", Category.CAREFUL, "Pie Finder", "Finds bases with the F3 pie chart by lowering your render distance", false);
		kind("ender_chest", "Ender chests", true);
		kind("enchanting_table", "Enchanting tables", true);
		kind("shulker_box", "Shulker boxes", true);
		kind("chest", "Chests", true);
		kind("beacon", "Beacons", true);
		kind("mob_spawner", "Spawners", false);
		ChunkMarks.add(this::marks);
	}

	private void kind(String type, String name, boolean on) {
		kinds.put(type, toggle(type, name, on));
	}

	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	/** The game only fills the chart while something asks for it. */
	public boolean reads() {
		return enabled() && level != null && reading;
	}

	@Override
	protected void onEnable() {
		reset();
	}

	@Override
	protected void onDisable() {
		ask(0);
		reset();
	}

	private void reset() {
		level = null;
		empty.clear();
		found.clear();
		look();
	}

	/** Starts over with what the chart lists, but remembers what is known. */
	private void look() {
		step = Step.LOOK;
		centre = goal = null;
		wait = 40;
		reading = false;
		areas.clear();
		scanned.clear();
		shown = Set.of();
	}

	private static void say(String text) {
		mc().gui.hud.getChat().addClientSystemMessage(Component.literal(Lang.tr(text)));
	}

	/** Names in the chart that count. */
	private Set<String> chart() {
		ProfileResults r = ((PieChartAccess) mc().getDebugOverlay().getProfilerPieChart()).nyx$results();
		if (r == null) return Set.of();
		return r.getTimes(PATH).stream().map(f -> f.name.substring(f.name.indexOf(':') + 1).replace("trapped_", "")).filter(n -> kinds.containsKey(n) && kinds.get(n).get()).collect(Collectors.toCollection(TreeSet::new));
	}

	/** Asks the server for this many chunks; 0 for what you have set. The picture itself is not rebuilt. */
	private void ask(int chunks) {
		LocalPlayer p = mc().player;
		if (p == null) return;
		ClientInformation i = mc().options.buildPlayerInformation();
		p.connection.broadcastClientInformation(chunks == 0 ? i : new ClientInformation(i.language(), chunks, i.chatVisibility(), i.chatColors(), i.modelCustomisation(), i.mainHand(), i.textFilteringEnabled(), i.allowsListing(), i.particleStatus()));
	}

	private static boolean sees(ChunkPos from, int distance, ChunkPos c) {
		return ChunkTrackingView.isWithinDistance(from.x(), from.z(), distance, c.x(), c.z(), true);
	}

	private Set<ChunkPos> loaded(ChunkPos here) {
		Set<ChunkPos> out = new HashSet<>();
		int far = mc().options.getEffectiveRenderDistance() + 4;
		for (int x = here.x() - far; x <= here.x() + far; x++) {
			for (int z = here.z() - far; z <= here.z() + far; z++) if (level.getChunkSource().hasChunk(x, z)) out.add(new ChunkPos(x, z));
		}
		return out;
	}

	private boolean there(ChunkPos c) {
		return level.getChunkSource().hasChunk(c.x(), c.z());
	}

	/** One that was found already is still in sight, so the chart can't tell whether there is another. */
	private boolean known(String kind) {
		return found.getOrDefault(kind, Set.of()).stream().anyMatch(this::there);
	}

	private static Set<ChunkPos> around(ChunkPos from, int distance) {
		Set<ChunkPos> out = new HashSet<>();
		for (int x = -distance - 2; x <= distance + 2; x++) {
			for (int z = -distance - 2; z <= distance + 2; z++) {
				ChunkPos c = new ChunkPos(from.x() + x, from.z() + z);
				if (sees(from, distance, c)) out.add(c);
			}
		}
		return out;
	}

	@Override
	public void tick() {
		LocalPlayer p = mc().player;
		if (p == null || mc().level == null) {
			level = null;
			return;
		}
		if (level != mc().level) {
			reset();
			level = mc().level;
		}
		ChunkPos here = p.chunkPosition();
		still = Math.abs(p.getX() - lastX) + Math.abs(p.getZ() - lastZ) < 0.02 ? still + 1 : 0;
		lastX = p.getX();
		lastZ = p.getZ();
		switch (step) {
			case LOOK -> {
				if (!shown.isEmpty() && shown.stream().noneMatch(this::there)) {
					shown = Set.of();
					goal = null;
				}
				// The chart adds up from when it is first asked for, so it starts afresh each time.
				reading = --wait <= 20;
				if (!reading) old.clear();
				else kinds.keySet().stream().filter(this::known).forEach(old::add);
				if (wait > 0) return;
				Set<String> now = chart();
				reading = false;
				wait = REREAD;
				now.removeAll(old);
				if (now.isEmpty()) return;
				say(Lang.tr("The pie chart lists %s. Stay still", String.join(", ", now).replace('_', ' ')));
				hold();
			}
			case STILL -> {
				if (still < 30) return;
				// Chunks that are still arriving would look like chunks without anything in them.
				Set<ChunkPos> now = loaded(here);
				steady = now.equals(loaded) ? steady + 1 : 0;
				loaded = now;
				if (steady < 20) return;
				step = Step.SCAN;
				centre = here;
				start = distance = Math.max(NEAREST, mc().options.getEffectiveRenderDistance());
				listed = Set.of();
				before = Set.of();
				follows = false;
				wait = 20;
				reading = true;
			}
			case SCAN -> scan(here);
			case WALK -> {
				// Any other place where you stand for a while does as well.
				if (here.equals(goal) || still > 40 && !scanned.contains(here)) hold();
				else if (far(here, goal) > far(centre, goal) && shown.stream().allMatch(c -> far(here, c) > start + 2)) {
					say("You went far away. Looking for new ones");
					look();
				}
			}
		}
	}

	private static double far(ChunkPos a, ChunkPos b) {
		return Math.hypot(a.x() - b.x(), a.z() - b.z());
	}

	private void hold() {
		step = Step.STILL;
		steady = 0;
	}

	private void lower() {
		distance--;
		ask(distance);
		reading = false;
		steady = late = 0;
		before = loaded;
	}

	private void scan(ChunkPos here) {
		if (!here.equals(centre)) {
			ask(0);
			reading = false;
			say("You left the chunk. Stay still and it starts again");
			hold();
			return;
		}
		if (!reading) {
			Set<ChunkPos> now = loaded(here);
			steady = now.equals(loaded) ? steady + 1 : 0;
			loaded = now;
			late++;
			if (steady < 10) return;
			if (now.size() < before.size()) {
				follows = true;
				wait = 20;
				reading = true;
			} else if (late > 60) {
				// Asking for one less changed nothing, the server sends less than that anyway.
				if (distance > NEAREST) lower();
				else if (follows) finish(here);
				else {
					say("This server does not follow your render distance, so Pie Finder can't work here");
					setEnabled(false);
				}
			}
			return;
		}
		if (--wait > 0) return;
		Set<String> now = chart();
		if (follows) {
			extra = 0;
			while (extra < 3 && around(here, distance + extra).size() < loaded.size()) extra++;
		}
		for (String n : kinds.keySet()) {
			if (now.contains(n)) continue;
			empty.computeIfAbsent(n, k -> new HashSet<>()).addAll(loaded);
			if (listed.contains(n)) areas.computeIfAbsent(n, k -> new ArrayList<>()).add(new HashSet<>(before));
		}
		listed = now;
		mc().gui.hud.setOverlayMessage(Component.literal(Lang.tr("%s chunks: %s", distance, now.isEmpty() ? Lang.tr("nothing") : String.join(", ", now).replace('_', ' '))), false);
		if (!now.isEmpty() && distance > NEAREST) lower();
		else finish(here);
	}

	private void finish(ChunkPos here) {
		reading = false;
		ask(0);
		for (String n : listed) areas.computeIfAbsent(n, k -> new ArrayList<>()).add(new HashSet<>(loaded));
		scanned.add(here);
		solve(here);
	}

	private void solve(ChunkPos here) {
		String best = null;
		Set<ChunkPos> least = Set.of();
		boolean sure = false;
		for (String n : new TreeSet<>(areas.keySet())) {
			List<Set<ChunkPos>> groups = areas.get(n);
			Set<ChunkPos> none = empty.getOrDefault(n, Set.of()), had = found.getOrDefault(n, Set.of());
			groups.forEach(g -> g.removeAll(none));
			// A group with one that was found already says nothing about another.
			groups.removeIf(g -> g.isEmpty() || g.stream().anyMatch(had::contains));
			if (groups.isEmpty()) continue;
			groups.sort(Comparator.comparingInt(Set::size));
			// What the groups share is only likely: they may be about two different ones.
			Set<ChunkPos> likely = new HashSet<>(groups.getFirst());
			for (Set<ChunkPos> g : groups) {
				Set<ChunkPos> both = new HashSet<>(likely);
				both.retainAll(g);
				if (!both.isEmpty()) likely = both;
			}
			if (best != null && likely.size() >= least.size()) continue;
			best = n;
			least = likely;
			sure = groups.getFirst().size() == 1;
		}
		if (best == null) {
			if (shown.isEmpty() || !found.values().stream().anyMatch(f -> f.containsAll(shown))) {
				say("It is gone from the chart. Looking again");
				look();
			} else {
				// Just found the last one: it stays marked until you leave.
				Set<ChunkPos> marked = shown;
				ChunkPos at = goal;
				look();
				shown = marked;
				goal = at;
			}
			return;
		}
		shown = least;
		icon = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(best.replace("mob_", ""))));
		String name = best.replace('_', ' ');
		// Whoever stood in the chunk itself and still had it in the chart is there.
		if (least.size() == 1) {
			goal = least.iterator().next();
			sure |= scanned.contains(goal);
		} else {
			goal = next(here, least, start);
			if (goal.equals(here)) goal = least.stream().filter(c -> !scanned.contains(c)).min(Comparator.comparingDouble(c -> far(here, c))).orElse(here);
			sure = goal.equals(here);
		}
		String where = goal.getMiddleBlockX() + ", " + goal.getMiddleBlockZ();
		if (sure) {
			say(least.size() == 1 ? Lang.tr("The %s is in the chunk at %s. Pie Finder keeps looking for more", name, where) : Lang.tr("The %s is in one of the %s marked chunks", name, least.size()));
			found.computeIfAbsent(best, k -> new HashSet<>()).addAll(least);
			solve(here);
			return;
		}
		step = Step.WALK;
		say(least.size() == 1 ? Lang.tr("The %s is most likely in the chunk at %s. Go there to make sure (marked)", name, where) : Lang.tr("%s chunks are left for the %s. Go to %s (marked)", least.size(), name, where));
	}

	/** The chunk from which another scan leaves the fewest, a near one if several do. */
	private ChunkPos next(ChunkPos here, Set<ChunkPos> left, int most) {
		Set<ChunkPos> tries = new HashSet<>(left);
		tries.addAll(around(here, 8));
		ChunkPos best = here;
		double least = left.size();
		int[] count = new int[most + 2];
		for (ChunkPos t : tries) {
			if (t.equals(here) || scanned.contains(t)) continue;
			java.util.Arrays.fill(count, 0);
			for (ChunkPos c : left) {
				int d = NEAREST;
				while (d <= most && !sees(t, d + extra, c)) d++;
				count[d]++;
			}
			double sum = 0;
			for (int n : count) sum += (double) n * n;
			sum = sum / left.size() + Math.hypot(t.x() - here.x(), t.z() - here.z()) * 0.05;
			if (sum >= least) continue;
			least = sum;
			best = t;
		}
		return best;
	}

	/** For the test. */
	public String state() {
		return step + " " + shown + " " + goal;
	}

	/** For the test. */
	public Set<ChunkPos> found() {
		return found.values().stream().flatMap(Set::stream).collect(Collectors.toSet());
	}

	private ChunkMarks.Group marks() {
		LocalPlayer p = mc().player;
		if (!enabled() || !marks.get() || shown.isEmpty() || p == null || level != mc().level) return ChunkMarks.Group.NONE;
		double y = Math.floor(p.getY()) + 0.05;
		// With many left, pictures only on the ones around you.
		ChunkPos here = p.chunkPosition();
		List<ItemStack> why = List.of(icon);
		Set<ChunkPos> near = shown.stream().sorted(Comparator.comparingDouble(c -> far(here, c))).limit(9).collect(Collectors.toSet());
		return new ChunkMarks.Group(shown.stream().map(c -> new ChunkMarks.Mark(c, y, near.contains(c) ? why : List.of())).toList(), 0xFFFFFF, 0.14f, walls.get());
	}

	public void draw() {
		if (!enabled() || !marks.get() || goal == null || step == Step.STILL || step == Step.SCAN || level != mc().level || mc().player == null) return;
		double x = goal.getMiddleBlockX(), z = goal.getMiddleBlockZ();
		var line = Gizmos.cuboid(new AABB(x - 0.15, level.getMinY(), z - 0.15, x + 0.15, level.getMaxY(), z + 0.15), GizmoStyle.fill(Anim.white(0.6f)));
		if (walls.get()) line.setAlwaysOnTop();
	}
}
