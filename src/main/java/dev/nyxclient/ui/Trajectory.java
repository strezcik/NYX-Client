package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Where the thing in your hand would fly, using the same steps the game moves projectiles with. */
final class Trajectory {
	/** arrow: moves first, then slows and falls; thrown items do it the other way round. */
	private record Shot(float power, float gravity, float pitchOffset, boolean arrow) {
	}

	private Trajectory() {
	}

	private static @Nullable Shot shot(Player p, ItemStack s) {
		if (s.getItem() instanceof BowItem) {
			if (!p.isUsingItem() || p.getUseItem() != s) return null;
			float pow = BowItem.getPowerForTime(p.getTicksUsingItem());
			return pow < 0.1f ? null : new Shot(pow * 3f, 0.05f, 0, true);
		}
		if (s.getItem() instanceof CrossbowItem) {
			var loaded = s.get(DataComponents.CHARGED_PROJECTILES);
			return !CrossbowItem.isCharged(s) || loaded != null && loaded.contains(Items.FIREWORK_ROCKET) ? null : new Shot(3.15f, 0.05f, 0, true);
		}
		if (s.is(Items.TRIDENT)) return p.isUsingItem() && p.getUseItem() == s ? new Shot(2.5f, 0.05f, 0, true) : null;
		if (s.is(Items.SNOWBALL) || s.is(Items.ENDER_PEARL) || s.getItem() instanceof EggItem) return new Shot(1.5f, 0.03f, 0, false);
		if (s.is(Items.EXPERIENCE_BOTTLE)) return new Shot(0.7f, 0.07f, -20, false);
		if (s.getItem() instanceof ThrowablePotionItem) return new Shot(0.5f, 0.05f, -20, false);
		return null;
	}

	static void draw(Minecraft mc, float partial) {
		Player p = mc.player;
		Shot shot = shot(p, p.getMainHandItem());
		if (shot == null) shot = shot(p, p.getOffhandItem());
		if (shot == null) return;
		double yaw = Math.toRadians(p.getViewYRot(partial)), pitch = Math.toRadians(p.getViewXRot(partial)), lifted = Math.toRadians(p.getViewXRot(partial) + shot.pitchOffset);
		Vec3 v = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(lifted), Math.cos(yaw) * Math.cos(pitch)).normalize().scale(shot.power);
		Vec3 own = p.getKnownMovement();
		v = v.add(own.x, p.onGround() ? 0 : own.y, own.z);
		Vec3 at = p.getEyePosition(partial).subtract(0, 0.1, 0);
		// The drawn line starts beside your view instead of inside it, and joins the real path after a few steps.
		Vec3 side = new Vec3(-Math.cos(yaw) * 0.25, -0.12, -Math.sin(yaw) * 0.25);
		List<Vec3> path = new ArrayList<>();
		path.add(at.add(side));
		HitResult end = null;
		Entity target = null;
		for (int i = 1; i <= 200 && end == null && target == null; i++) {
			if (!shot.arrow) v = v.add(0, -shot.gravity, 0).scale(0.99);
			Vec3 next = at.add(v);
			BlockHitResult hit = mc.level.clip(new ClipContext(at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (hit.getType() != HitResult.Type.MISS) {
				end = hit;
				next = hit.getLocation();
			}
			double best = Double.MAX_VALUE;
			for (Entity e : mc.level.getEntities(p, new AABB(at, next).inflate(1), x -> x.isPickable() && x.isAlive())) {
				var in = e.getBoundingBox().inflate(0.3).clip(at, next);
				if (in.isPresent() && in.get().distanceToSqr(at) < best) {
					best = in.get().distanceToSqr(at);
					target = e;
					next = in.get();
				}
			}
			at = next;
			path.add(i < 6 ? at.add(side.scale(1 - i / 6.0)) : at);
			if (shot.arrow) v = v.scale(0.99).add(0, -shot.gravity, 0);
			if (at.y < mc.level.getMinY() - 16) break;
		}
		int color = Palette.argb(Modules.TRAJECTORY_COLOR, 0.9f);
		float width = Modules.TRAJECTORY_WIDTH.get();
		for (int i = 1; i < path.size(); i++) Gizmos.line(path.get(i - 1), path.get(i), color, width);
		if (target != null) {
			Vec3 move = target.getPosition(partial).subtract(target.position());
			Gizmos.cuboid(target.getBoundingBox().move(move).inflate(0.05), GizmoStyle.strokeAndFill(color, width, Palette.argb(Modules.TRAJECTORY_COLOR, 0.15f)));
		} else if (end != null) {
			// A flat square lying on whatever face it hits.
			var n = ((BlockHitResult) end).getDirection().getUnitVec3();
			Gizmos.cuboid(AABB.ofSize(at, n.x != 0 ? 0.02 : 0.5, n.y != 0 ? 0.02 : 0.5, n.z != 0 ? 0.02 : 0.5), GizmoStyle.strokeAndFill(color, width, Palette.argb(Modules.TRAJECTORY_COLOR, 0.2f)));
		}
	}
}
