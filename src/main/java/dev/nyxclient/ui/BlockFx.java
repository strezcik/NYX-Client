package dev.nyxclient.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.nyxclient.module.Modules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Blocks that move when they are placed, and a smooth picture of how far you have mined. */
public final class BlockFx {
	/** Longest that a chunk waits for a row of blocks being placed. */
	private static final long PATIENCE = 500_000_000L, OVERLAP = 250_000_000L;

	private static final class Moving {
		final BlockPos pos;
		final BlockState state;
		final long start = System.nanoTime();
		/** When the chunk was told to draw it; 0 while it still moves. */
		long handed;

		Moving(BlockPos pos, BlockState state) {
			this.pos = pos.immutable();
			this.state = state;
		}
	}

	private static final class Mining {
		float want, shown;
		long seen;
	}

	private static final List<Moving> PLACED = new ArrayList<>(), BROKEN = new ArrayList<>();
	private static final Map<BlockPos, Mining> MINING = new HashMap<>();
	private static ClientLevel level;
	private static long frame;
	private static boolean placing;

	private BlockFx() {
	}

	// ---- told by the mixins ----

	/** Everything that changes until the matching false was placed by hand. */
	public static void placing(boolean on) {
		placing = on && Modules.PLACE_FX.enabled();
	}

	/** True when the chunk must not draw this change yet. */
	public static boolean later(BlockPos pos, BlockState old, BlockState now) {
		if (!placing && !PLACED.isEmpty()) {
			// Something else changes here: nothing may be shown late because of an animation.
			PLACED.removeIf(m -> m.pos.equals(pos));
			hand();
		}
		if (!placing || now.getRenderShape() != RenderShape.MODEL || now.getBlock() == old.getBlock()) return false;
		for (Moving m : PLACED) if (m.pos.equals(pos)) return true;
		PLACED.add(new Moving(pos, now));
		return true;
	}

	/** A chunk section that waits for a block to settle; it is redrawn afterwards. */
	public static boolean holds(int x, int y, int z) {
		if (PLACED.isEmpty()) return false;
		for (Moving m : PLACED) {
			if (m.handed == 0 && near(m.pos.getX(), x) && near(m.pos.getY(), y) && near(m.pos.getZ(), z)) return true;
		}
		return false;
	}

	private static boolean near(int block, int section) {
		return block - 1 >> 4 <= section && block + 1 >> 4 >= section;
	}

	public static void broke(BlockPos pos, BlockState was) {
		MINING.remove(pos);
		if (Modules.BREAK_FX.enabled() && Modules.BREAK_SHRINK.get() && was.getRenderShape() == RenderShape.MODEL) BROKEN.add(new Moving(pos, was));
	}

	/** How far the player's own block is, exactly instead of in ten steps. */
	public static void mining(BlockPos pos, float progress) {
		if (Modules.BREAK_FX.enabled() && progress > 0) mined(pos, progress);
	}

	private static void mined(BlockPos pos, float progress) {
		Mining m = MINING.computeIfAbsent(pos.immutable(), p -> new Mining());
		m.want = Math.min(1, progress);
		m.seen = System.nanoTime();
	}

	// ---- each tick ----

	static void tick(Minecraft mc) {
		if (mc.level != level) {
			level = mc.level;
			PLACED.clear();
			BROKEN.clear();
			MINING.clear();
		}
		if (level == null || !Modules.BREAK_FX.enabled() || !Modules.BREAK_OTHERS.get()) return;
		for (var e : level.destructionProgress().long2ObjectEntrySet()) {
			for (var p : e.getValue()) {
				if (p.getId() != mc.player.getId() && p.getPos().closerToCenterThan(mc.player.position(), 40)) mined(p.getPos(), (p.getProgress() + 1) / 10f);
			}
		}
	}

	// ---- each frame ----

	private static float seconds(long from) {
		return (System.nanoTime() - from) / 1e9f;
	}

	/** The chunks take over once nothing moves any more. */
	private static void settle() {
		if (PLACED.isEmpty()) return;
		long now = System.nanoTime();
		float last = Modules.PLACE_TIME.get();
		boolean moving = false, due = false;
		for (Moving m : PLACED) {
			if (m.handed != 0) continue;
			if (seconds(m.start) < last) moving = true;
			else due = true;
			if (now - m.start > PATIENCE + last * 1e9) moving = false;
		}
		if (due && !moving) hand();
		PLACED.removeIf(m -> m.handed != 0 && now - m.handed > OVERLAP);
	}

	private static void hand() {
		var chunks = Minecraft.getInstance().levelExtractor;
		for (Moving m : PLACED) {
			if (m.handed != 0) continue;
			m.handed = System.nanoTime();
			for (int x = m.pos.getX() - 1 >> 4; x <= m.pos.getX() + 1 >> 4; x++) {
				for (int y = m.pos.getY() - 1 >> 4; y <= m.pos.getY() + 1 >> 4; y++) {
					for (int z = m.pos.getZ() - 1 >> 4; z <= m.pos.getZ() + 1 >> 4; z++) HELD.add(SectionPos.asLong(x, y, z));
				}
			}
		}
		for (long s : HELD) chunks.setSectionDirty(SectionPos.x(s), SectionPos.y(s), SectionPos.z(s));
		HELD.clear();
	}

	private static final it.unimi.dsi.fastutil.longs.LongOpenHashSet HELD = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();

	/** Before the picture is put together, so a chunk handed over now is already in it. */
	public static void frame() {
		settle();
		float gone = Modules.BREAK_TIME.get();
		BROKEN.removeIf(m -> seconds(m.start) > gone);
	}

	static void submit(Minecraft mc, SubmitNodeStorage nodes, Vec3 camera) {
		if (PLACED.isEmpty() && BROKEN.isEmpty() || level == null) return;
		PoseStack pose = new PoseStack();
		String style = Modules.PLACE_STYLE.get();
		for (Moving m : PLACED) {
			float t = m.handed != 0 ? 1 : Anim.clamp01(seconds(m.start) / Modules.PLACE_TIME.get()), e = 1 - (float) Math.pow(1 - t, 3), size = 1, up = 0;
			switch (style) {
				case "Drop" -> up = 0.6f * (1 - e);
				case "Rise" -> up = -0.6f * (1 - e);
				// Past its size once, then back.
				case "Pop" -> size = t >= 1 ? 1 : 1 + 2.2f * (float) Math.pow(t - 1, 3) + 1.2f * (float) Math.pow(t - 1, 2);
				default -> size = 0.25f + 0.75f * e;
			}
			// A hair larger than the chunk's own copy while both are there.
			block(nodes, pose, m, camera, Math.max(0.02f, size) * 1.0008f, up);
		}
		for (Moving m : BROKEN) {
			float t = Anim.clamp01(seconds(m.start) / Modules.BREAK_TIME.get());
			// Whatever took its place wins.
			if (level.getBlockState(m.pos) == m.state) continue;
			float left = 1 - t * t * (3 - 2 * t);
			if (left > 0.02f) block(nodes, pose, m, camera, left * 0.999f, 0);
		}
	}

	private static void block(SubmitNodeStorage nodes, PoseStack pose, Moving m, Vec3 camera, float size, float up) {
		MovingBlockRenderState s = new MovingBlockRenderState();
		s.randomSeedPos = m.pos;
		s.blockPos = m.pos;
		s.blockState = m.state;
		s.biome = level.getBiome(m.pos);
		s.cardinalLighting = level.cardinalLighting();
		s.lightEngine = level.getLightEngine();
		AABB box = bounds(m.pos, m.state);
		// Slabs and flowers grow from their own middle, not from the middle of the block.
		double x = (box.minX + box.maxX) / 2, y = (box.minY + box.maxY) / 2, z = (box.minZ + box.maxZ) / 2;
		pose.pushPose();
		pose.translate(m.pos.getX() - camera.x + x, m.pos.getY() - camera.y + y + up, m.pos.getZ() - camera.z + z);
		pose.scale(size, size, size);
		pose.translate(-x, -y, -z);
		nodes.submitMovingBlock(pose, s, 0);
		pose.popPose();
	}

	private static AABB bounds(BlockPos pos, BlockState state) {
		var shape = state.getShape(level, pos);
		return shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();
	}

	/** The mining picture, with the other lines in the world. */
	static void draw(Minecraft mc) {
		long now = System.nanoTime();
		float dt = Math.min((now - frame) / 1e9f, 0.1f);
		frame = now;
		if (!Modules.BREAK_FX.enabled()) MINING.clear();
		if (MINING.isEmpty()) return;
		String style = Modules.BREAK_STYLE.get();
		float fill = Modules.BREAK_FILL.get() / 100;
		for (var it = MINING.entrySet().iterator(); it.hasNext(); ) {
			var e = it.next();
			Mining m = e.getValue();
			BlockState state = level.getBlockState(e.getKey());
			if (now - m.seen > 300_000_000L) m.want = 0;
			m.shown += (m.want - m.shown) * (1 - (float) Math.exp(-18 * dt));
			if (state.isAir() || m.want == 0 && m.shown < 0.01f) {
				it.remove();
				continue;
			}
			AABB b = bounds(e.getKey(), state).move(e.getKey());
			float p = Anim.clamp01(m.shown), show = Anim.clamp01(p * 12);
			GizmoStyle look = Modules.BREAK_LINE.get()
				? GizmoStyle.strokeAndFill(Palette.argb(Modules.BREAK_COLOR, 0.9f * show), 2, Palette.argb(Modules.BREAK_COLOR, fill * show))
				: GizmoStyle.fill(Palette.argb(Modules.BREAK_COLOR, fill * show));
			if (style.equals("Fill up")) {
				Gizmos.cuboid(new AABB(b.minX, b.minY, b.minZ, b.maxX, b.minY + b.getYsize() * p, b.maxZ).inflate(0.004), look);
				continue;
			}
			// Only the two ends of each box stick out of the block: a square on every face.
			double k = (1 - (style.equals("Close in") ? 1 - p : p)) / 2, x = b.getXsize() * k, y = b.getYsize() * k, z = b.getZsize() * k, o = 0.004;
			Gizmos.cuboid(b.inflate(o, -y, -z), look);
			Gizmos.cuboid(b.inflate(-x, o, -z), look);
			Gizmos.cuboid(b.inflate(-x, -y, o), look);
		}
	}

	/** Minecraft's cracks. */
	public static boolean hidesCracks() {
		return Modules.BREAK_FX.enabled() && Modules.BREAK_HIDE.get();
	}

	static float shown(BlockPos pos) {
		Mining m = MINING.get(pos);
		return m == null ? 0 : m.shown;
	}

	static int moving() {
		return PLACED.size() + BROKEN.size();
	}
}
