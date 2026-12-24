package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Lines and boxes in the world, collected once a frame by LevelExtractorMixin. */
public final class WorldLayer {
	private static Vec3 outlineAt = Vec3.ZERO;
	private static long outlineFrame;

	private WorldLayer() {
	}

	public static void draw(Minecraft mc, float partial) {
		if (mc.player == null || mc.level == null) return;
		if (Modules.HITBOXES.enabled()) hitboxes(mc, partial);
		if (Modules.CHUNKS.enabled()) chunkBorders(mc);
		if (Modules.TRAJECTORY.enabled()) Trajectory.draw(mc, partial);
		BlockFx.draw(mc);
		Modules.PIE_FINDER.draw();
	}

	/** Replaces vanilla's outline; it glides from block to block instead of jumping. */
	public static void blockOutline(BlockPos pos, VoxelShape shape) {
		long now = System.nanoTime();
		float dt = (now - outlineFrame) / 1e9f;
		outlineFrame = now;
		Vec3 to = Vec3.atLowerCornerOf(pos);
		boolean glide = Modules.OUTLINE_GLIDE.get() && dt < 0.2f && outlineAt.distanceToSqr(to) < 36;
		outlineAt = glide ? outlineAt.add(to.subtract(outlineAt).scale(1 - Math.exp(-28 * dt))) : to;
		if (outlineAt.distanceToSqr(to) < 1e-5) outlineAt = to;
		float a = Modules.OUTLINE_ALPHA.get() / 100f, width = Modules.OUTLINE_WIDTH.get(), fill = Modules.OUTLINE_FILL.get() / 100f;
		int line = Palette.argb(Modules.OUTLINE_COLOR, a), glow = Palette.argb(Modules.OUTLINE_COLOR, a * 0.18f);
		if (shape.isEmpty()) return;
		shape.forAllEdges((x0, y0, z0, x1, y1, z1) -> {
			Vec3 s = outlineAt.add(x0, y0, z0), e = outlineAt.add(x1, y1, z1);
			if (Modules.OUTLINE_GLOW.get()) Gizmos.line(s, e, glow, width * 3.5f);
			Gizmos.line(s, e, line, width);
		});
		if (fill > 0) {
			GizmoStyle style = GizmoStyle.fill(Palette.argb(Modules.OUTLINE_COLOR, fill));
			shape.forAllBoxes((x0, y0, z0, x1, y1, z1) -> Gizmos.cuboid(new AABB(x0, y0, z0, x1, y1, z1).inflate(0.003).move(outlineAt), style));
		}
	}

	private static void hitboxes(Minecraft mc, float partial) {
		int color = Palette.argb(Modules.HITBOX_COLOR, 0.85f);
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e.isInvisible() || Modules.HITBOX_PLAYERS.get() && !(e instanceof Player)) continue;
			if (e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson() || e.distanceToSqr(mc.player) > 64 * 64) continue;
			Vec3 at = e.getPosition(partial);
			Gizmos.cuboid(e.getBoundingBox().move(at.subtract(e.position())), GizmoStyle.stroke(color, Modules.HITBOX_WIDTH.get()));
			if (Modules.HITBOX_LOOK.get()) {
				Vec3 eye = at.add(0, e.getEyeHeight(), 0);
				Gizmos.line(eye, eye.add(e.getViewVector(partial).scale(1.5)), color, Modules.HITBOX_WIDTH.get());
			}
		}
	}

	private static void chunkBorders(Minecraft mc) {
		double x = mc.player.getBlockX() >> 4 << 4, z = mc.player.getBlockZ() >> 4 << 4;
		int mid = mc.player.getBlockY() >> 4 << 4;
		double y0 = Math.max(mc.level.getMinY(), mid - 32), y1 = Math.min(mc.level.getMaxY() + 1, mid + 48);
		int strong = Anim.white(0.85f), weak = Anim.white(0.2f);
		for (int i = 0; i <= 16; i += 4) {
			boolean corner = i % 16 == 0;
			int c = corner ? strong : weak;
			float w = corner ? 2.5f : 1f;
			Gizmos.line(new Vec3(x + i, y0, z), new Vec3(x + i, y1, z), c, w);
			Gizmos.line(new Vec3(x + i, y0, z + 16), new Vec3(x + i, y1, z + 16), c, w);
			if (corner) continue;
			Gizmos.line(new Vec3(x, y0, z + i), new Vec3(x, y1, z + i), c, w);
			Gizmos.line(new Vec3(x + 16, y0, z + i), new Vec3(x + 16, y1, z + i), c, w);
		}
		for (double y = y0; y <= y1; y += 4) {
			boolean section = ((int) y & 15) == 0;
			GizmoStyle s = GizmoStyle.stroke(section ? Anim.white(0.5f) : weak, section ? 1.5f : 1f);
			Gizmos.rect(new Vec3(x, y, z), new Vec3(x + 16, y, z), new Vec3(x + 16, y, z + 16), new Vec3(x, y, z + 16), s);
		}
	}
}
