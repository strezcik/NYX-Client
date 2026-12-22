package dev.nyxclient.ui;

import net.minecraft.client.renderer.block.BlockModelSet;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import java.util.function.Consumer;
import java.util.Map;
import java.util.IdentityHashMap;
import dev.nyxclient.module.Modules;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Performance: far redstone in batches, and nothing drawn that is behind a wall. */
public final class Savings {
	/** Full speed this close, then one more tick between redraws every 16 blocks. */
	private static final double NEAR = 24;
	/** Chunk sections waiting for a redraw, and the tick it is due. */
	private static final Long2LongOpenHashMap WAITING = new Long2LongOpenHashMap();
	/** What is behind a wall: when it was last looked at, twice, plus one when hidden. */
	private static final Long2LongOpenHashMap SEEN = new Long2LongOpenHashMap();
	/** Finished models of block displays, for as long as the loaded resources stay the same. */
	private static final Map<BlockState, BlockModelRenderState> DISPLAYS = new IdentityHashMap<>();
	private static BlockModelSet displaysFrom;
	private static ClientLevel level;
	private static long now;

	private Savings() {
	}

	public static void tick(Minecraft mc) {
		now++;
		if (mc.level != level) {
			level = mc.level;
			WAITING.clear();
			SEEN.clear();
		}
		if (!WAITING.isEmpty()) {
			for (var it = WAITING.long2LongEntrySet().fastIterator(); it.hasNext(); ) {
				var e = it.next();
				if (e.getLongValue() > now && Modules.PERFORMANCE.enabled()) continue;
				long s = e.getLongKey();
				mc.levelExtractor.setSectionDirty(SectionPos.x(s), SectionPos.y(s), SectionPos.z(s));
				it.remove();
			}
		}
		if (now % 100 == 0) SEEN.values().removeIf(v -> (v >> 1) < now - 100);
	}

	/** The model a block display shows; built only the first time it is seen. */
	public static BlockModelRenderState display(BlockState block, Consumer<BlockModelRenderState> build) {
		BlockModelSet models = Minecraft.getInstance().getModelManager().getBlockModelSet();
		if (models != displaysFrom) {
			displaysFrom = models;
			DISPLAYS.clear();
		}
		BlockModelRenderState known = DISPLAYS.get(block);
		if (known == null) {
			build.accept(known = new BlockModelRenderState());
			DISPLAYS.put(block, known);
		}
		return known;
	}

	/** True when this change is drawn a little later, together with what changes around it. */
	public static boolean later(BlockPos pos, BlockState old, BlockState state) {
		if (!Modules.PERFORMANCE.enabled() || !Modules.PERF_REDSTONE.get() || !redstone(old) && !redstone(state)) return false;
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		double far = Math.sqrt(pos.distToCenterSqr(eye));
		if (far < NEAR) return false;
		long due = now + Math.min(20, 2 + (long) ((far - NEAR) / 16) * 2);
		for (int x = pos.getX() - 1 >> 4; x <= pos.getX() + 1 >> 4; x++) {
			for (int y = pos.getY() - 1 >> 4; y <= pos.getY() + 1 >> 4; y++) {
				for (int z = pos.getZ() - 1 >> 4; z <= pos.getZ() + 1 >> 4; z++) WAITING.putIfAbsent(SectionPos.asLong(x, y, z), due);
			}
		}
		return true;
	}

	private static boolean redstone(BlockState state) {
		Block b = state.getBlock();
		return state.isSignalSource() || b instanceof RedstoneLampBlock || b instanceof PistonBaseBlock || b instanceof PistonHeadBlock || b instanceof MovingPistonBlock
			|| b instanceof DispenserBlock || b instanceof HopperBlock || b instanceof CrafterBlock || b instanceof CopperBulbBlock || b instanceof NoteBlock;
	}

	/** Players, glowing and named ones stay: you may see something of them through a wall. */
	public static boolean hidden(Entity e) {
		if (!on() || e instanceof Player || e.hasCustomName() || Minecraft.getInstance().shouldEntityAppearGlowing(e) || e.isPassenger() || e.isVehicle()) return false;
		return hidden(e.getId(), e.getBoundingBox().inflate(0.4), 8);
	}

	/** The block's own cell is left out, or a chest would hide itself. */
	public static boolean hidden(BlockPos pos) {
		return on() && hidden(pos.asLong() ^ Long.MIN_VALUE, new AABB(pos).inflate(0.1), 8);
	}

	private static boolean on() {
		return Modules.PERFORMANCE.enabled() && Modules.PERF_HIDDEN.get();
	}

	private static boolean hidden(long key, AABB box, double near) {
		long known = SEEN.get(key);
		boolean was = (known & 1) == 1;
		// Something hidden is looked at again sooner: it must not appear late.
		if (known != 0 && now - (known >> 1) < (was ? 2 : 6)) return was;
		boolean hidden = look(box, near);
		SEEN.put(key, now << 1 | (hidden ? 1 : 0));
		return hidden;
	}

	private static boolean look(AABB box, double near) {
		ClientLevel world = Minecraft.getInstance().level;
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		if (world == null || box.distanceToSqr(eye) < near * near || world.getBlockState(BlockPos.containing(eye)).isSolidRender()) return false;
		// Big ones reach past the corners looked at here.
		if (box.getSize() > 4) return false;
		if (free(world, eye, box.getCenter(), box)) return false;
		for (int i = 0; i < 8; i++) {
			if (free(world, eye, new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ), box)) return false;
		}
		return true;
	}

	private static boolean free(ClientLevel world, Vec3 eye, Vec3 to, AABB box) {
		return BlockGetter.traverseBlocks(eye, to, world, (w, p) -> w.getBlockState(p).isSolidRender() && !box.intersects(new AABB(p).deflate(0.2)) ? Boolean.FALSE : null, w -> Boolean.TRUE);
	}
}
