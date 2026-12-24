package dev.nyxclient.module.impl;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.mixin.PieChartAccess;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.util.profiling.ProfileResults;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Reads which kinds of blocks the F3 pie chart lists, then asks the server for fewer and fewer chunks. The distance at which
 * a kind leaves the chart is how far away it is. From two or three places that leaves one chunk.
 * It never looks at blocks or where they are, only at the names in the chart.
 */
public final class PieFinder extends Flag {
	private static final String PATH = "root\u001etick\u001eblockEntities";
	private static final int NEAREST = 2, REREAD = 100;
	private final Map<String, Setting.Toggle> kinds = new LinkedHashMap<>();
	private final Setting.Toggle marks = toggle("marks", "Mark the chunks", true);

	private enum Step { LOOK, STILL, SCAN, WALK, DONE }

	private Step step = Step.LOOK;
	private @Nullable ClientLevel level;
	private @Nullable ChunkPos centre, goal;
	private int wait, distance, start, held, late;
	/** Where each kind can still be, and where it is known not to be. */
	private final Map<String, Set<ChunkPos>> spots = new HashMap<>(), empty = new HashMap<>();
	private final Map<String, Integer> last = new HashMap<>();
	private Set<ChunkPos> shown = Set.of();

	public PieFinder() {
		super("pie_finder", Category.CAREFUL, "Pie Finder", "Finds bases with the F3 pie chart by lowering your render distance", false);
		kind("ender_chest", "Ender chests", true);
		kind("enchanting_table", "Enchanting tables", true);
		kind("shulker_box", "Shulker boxes", true);
		kind("chest", "Chests", true);
		kind("beacon", "Beacons", true);
		kind("mob_spawner", "Spawners", false);
	}

	private void kind(String type, String name, boolean on) {
		kinds.put(type, toggle(type, name, on));
	}

	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	/** The game only fills the chart while something asks for it. */
	public boolean reads() {
		return enabled() && level != null && (step == Step.SCAN || step == Step.LOOK) && wait <= 20;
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
		step = Step.LOOK;
		level = null;
		centre = goal = null;
		wait = 20;
		spots.clear();
		empty.clear();
		last.clear();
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
		switch (step) {
			case LOOK -> {
				if (--wait > 0) return;
				wait = REREAD;
				Set<String> found = chart();
				if (found.isEmpty()) return;
				say(Lang.tr("The pie chart lists %s. Stay still", String.join(", ", found).replace('_', ' ')));
				hold(here);
			}
			case STILL -> {
				if (!here.equals(centre)) hold(here);
				if (--held > 0) return;
				step = Step.SCAN;
				start = distance = Math.max(NEAREST, mc().options.getEffectiveRenderDistance());
				last.clear();
				lower();
			}
			case SCAN -> scan(here);
			case WALK -> {
				if (here.equals(goal)) hold(here);
			}
			case DONE -> {
			}
		}
	}

	private void hold(ChunkPos here) {
		step = Step.STILL;
		centre = here;
		held = 30;
	}

	private void lower() {
		ask(distance);
		wait = 30;
		late = 0;
	}

	private void scan(ChunkPos here) {
		if (!here.equals(centre)) {
			ask(0);
			say("You left the chunk. Stay still and it starts again");
			hold(here);
			return;
		}
		// The chart starts afresh once the chunks outside are gone.
		if (wait > 20) {
			boolean gone = true;
			for (int d = 0; d < 4 && gone; d++) {
				int far = distance + 3;
				gone = !level.getChunkSource().hasChunk(here.x() + (d == 0 ? far : d == 1 ? -far : 0), here.z() + (d == 2 ? far : d == 3 ? -far : 0));
			}
			if (gone || wait > 21) wait--;
			if (!gone && ++late > 200) {
				say("This server does not follow your render distance, so Pie Finder can't work here");
				setEnabled(false);
			}
			return;
		}
		if (--wait > 0) return;
		Set<String> now = chart();
		for (String n : now) last.put(n, distance);
		mc().gui.hud.setOverlayMessage(Component.literal(Lang.tr("%s chunks: %s", distance, now.isEmpty() ? Lang.tr("nothing") : String.join(", ", now).replace('_', ' '))), false);
		if (!now.isEmpty() && distance > NEAREST) {
			distance--;
			lower();
			return;
		}
		ask(0);
		solve(here);
	}

	private void solve(ChunkPos here) {
		String best = null;
		Set<String> names = new TreeSet<>(last.keySet());
		names.addAll(spots.keySet());
		for (String n : names) {
			// Not in the chart at all also says something: it is nowhere in sight.
			int d = last.getOrDefault(n, start + 1);
			Set<ChunkPos> none = empty.computeIfAbsent(n, k -> new HashSet<>());
			if (d > NEAREST) none.addAll(around(here, d - 1));
			if (d > start) {
				spots.get(n).removeAll(none);
				if (!spots.get(n).isEmpty() && (best == null || spots.get(n).size() < spots.get(best).size())) best = n;
				continue;
			}
			Set<ChunkPos> ring = around(here, d);
			ring.removeAll(none);
			Set<ChunkPos> both = new HashSet<>(spots.getOrDefault(n, ring));
			both.removeAll(none);
			both.retainAll(ring);
			// Nothing in common: this is another one, closer than the first.
			spots.put(n, both.isEmpty() ? ring : both);
			if (!spots.get(n).isEmpty() && (best == null || spots.get(n).size() < spots.get(best).size())) best = n;
		}
		if (best == null) {
			say("It is gone from the chart. Looking again");
			spots.clear();
			shown = Set.of();
			goal = null;
			wait = 20;
			step = Step.LOOK;
			return;
		}
		shown = spots.get(best);
		String name = best.replace('_', ' ');
		goal = shown.size() == 1 ? shown.iterator().next() : next(here, shown, start);
		String where = goal.getMiddleBlockX() + ", " + goal.getMiddleBlockZ();
		if (shown.size() == 1 || goal.equals(here)) {
			step = Step.DONE;
			say(shown.size() == 1 ? Lang.tr("The %s is in the chunk at %s. Turn Pie Finder off and on to look for more", name, where) : Lang.tr("The %s is in one of the %s marked chunks", name, shown.size()));
			return;
		}
		step = Step.WALK;
		say(Lang.tr("%s chunks are left for the %s. Go to %s (marked)", shown.size(), name, where));
	}

	/** The chunk from which another scan leaves the fewest, a near one if several do. */
	private static ChunkPos next(ChunkPos here, Set<ChunkPos> left, int most) {
		Set<ChunkPos> tries = new HashSet<>(left);
		tries.addAll(around(here, 8));
		ChunkPos best = here;
		double least = left.size();
		int[] count = new int[most + 2];
		for (ChunkPos t : tries) {
			if (t.equals(here)) continue;
			java.util.Arrays.fill(count, 0);
			for (ChunkPos c : left) {
				int d = NEAREST;
				while (d <= most && !sees(t, d, c)) d++;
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

	public void draw() {
		if (!enabled() || !marks.get() || shown.isEmpty() || level != mc().level || mc().player == null) return;
		double y = Math.floor(mc().player.getY()) + 0.05;
		for (ChunkPos c : shown) Gizmos.cuboid(new AABB(c.getMinBlockX() + 0.2, y, c.getMinBlockZ() + 0.2, c.getMaxBlockX() + 0.8, y + 0.02, c.getMaxBlockZ() + 0.8), GizmoStyle.strokeAndFill(Anim.white(0.6f), 1.5f, Anim.white(0.1f)));
		if (goal == null || step == Step.STILL || step == Step.SCAN) return;
		double x = goal.getMiddleBlockX(), z = goal.getMiddleBlockZ();
		Gizmos.cuboid(new AABB(x - 0.15, level.getMinY(), z - 0.15, x + 0.15, level.getMaxY(), z + 0.15), GizmoStyle.fill(Anim.white(0.6f))).setAlwaysOnTop();
	}
}
