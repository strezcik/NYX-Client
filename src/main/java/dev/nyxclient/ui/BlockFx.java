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
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Blocks that move when they are placed, and a smooth picture of how far you have mined. */
public final class BlockFx {
	/** From the copy a chunk is drawn from until it is on the screen, and the longest to wait for one. */
	private static final long OVERLAP = 100_000_000L, PATIENCE = 2_000_000_000L;

	private static final class Moving {
		final BlockPos pos;
		/** What was there before; the chunk keeps showing it. */
		final BlockState old;
		BlockState state;
		final long start = System.nanoTime();
		/** When the chunk was told to draw it, and when it began to; 0 before. */
		long handed, drawn;

		Moving(BlockPos pos, BlockState old, BlockState state) {
			this.pos = pos.immutable();
			this.old = old;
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
		for (Moving m : PLACED) {
			if (!m.pos.equals(pos)) continue;
			// A fence that connects while it moves is still the same fence.
			if (now.getBlock() == m.state.getBlock()) {
				m.state = now;
				return m.handed == 0;
			}
			PLACED.remove(m);
			break;
		}
		if (!placing || now.getRenderShape() != RenderShape.MODEL || now.getBlock() == old.getBlock()) return false;
		PLACED.add(new Moving(pos, old, now));
		return true;
	}

	/** A chunk is about to be drawn from this copy: what still moves isn't in its place yet. */
	public static void copied(@Nullable PalettedContainer<BlockState> copy, int x, int y, int z) {
		for (Moving m : PLACED) {
			BlockPos p = m.pos;
			if (p.getX() >> 4 != x || p.getY() >> 4 != y || p.getZ() >> 4 != z) continue;
			if (m.handed != 0) m.drawn = System.nanoTime();
			else if (copy != null) copy.set(p.getX() & 15, p.getY() & 15, p.getZ() & 15, m.old);
		}
	}

	public static void broke(BlockPos pos, BlockState was) {
		MINING.remove(pos);
		if (Modules.BREAK_FX.enabled() && Modules.BREAK_SHRINK.get() && was.getRenderShape() == RenderShape.MODEL) BROKEN.add(new Moving(pos, was, was));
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

	/** The chunk takes over each block that has arrived; the moving one stays until the chunk is ready. */
	private static void settle() {
		long now = System.nanoTime();
		for (Moving m : PLACED) {
			if (m.handed != 0 || seconds(m.start) < Modules.PLACE_TIME.get()) continue;
			m.handed = now;
			Minecraft.getInstance().levelExtractor.blockChanged(m.pos, Block.UPDATE_IMMEDIATE);
		}
		PLACED.removeIf(m -> m.handed != 0 && (m.drawn != 0 && now - m.drawn > OVERLAP || now - m.handed > PATIENCE));
	}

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
		// Chests, shulker boxes, signs: their block model is empty, this is what you see of them.
		BlockEntity entity = m.state.hasBlockEntity() ? level.getBlockEntity(m.pos) : null;
		if (entity != null) entity(nodes, pose, entity, camera);
		pose.popPose();
	}

	private static <T extends BlockEntity> void entity(SubmitNodeStorage nodes, PoseStack pose, T entity, Vec3 camera) {
		Minecraft mc = Minecraft.getInstance();
		BlockEntityRenderer<T, BlockEntityRenderState> renderer = mc.getBlockEntityRenderDispatcher().getRenderer(entity);
		if (renderer == null) return;
		BlockEntityRenderState s = renderer.createRenderState();
		renderer.extractRenderState(entity, s, mc.getDeltaTracker().getGameTimeDeltaPartialTick(false), camera, null);
		CameraRenderState eye = new CameraRenderState();
		eye.pos = camera;
		renderer.submit(s, pose, nodes, eye);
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
