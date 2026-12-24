package dev.nyxclient.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nyxclient.module.Modules;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.phys.Vec3;

/** A soft line behind pearls and arrows in flight; it fades out even after they landed. */
public final class Trails {
	private record Spot(Vec3 at, long time) {
	}

	private static final Map<Entity, List<Spot>> TRAILS = new IdentityHashMap<>();

	private Trails() {
	}

	static void tick(Minecraft mc) {
		if (!Modules.TRAILS.enabled() || mc.level == null || mc.player == null) {
			TRAILS.clear();
			return;
		}
		long now = System.nanoTime(), old = now - (long) (Modules.TRAIL_TIME.get() * 1e9);
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!wanted(mc, (Entity) e)) continue;
			List<Spot> t = TRAILS.computeIfAbsent(e, k -> new ArrayList<>(List.of(new Spot(new Vec3(k.xo, k.yo, k.zo).add(0, k.getBbHeight() / 2, 0), now - 50_000_000))));
			Vec3 at = middle(e.position(), e);
			// An arrow that sticks in something isn't flying any more.
			if (t.isEmpty() || t.getLast().at.distanceToSqr(at) > 0.0025) t.add(new Spot(at, now));
		}
		TRAILS.values().removeIf(t -> {
			t.removeIf(s -> s.time < old);
			return t.isEmpty();
		});
	}

	private static boolean wanted(Minecraft mc, Entity e) {
		if (!(e instanceof Projectile p) || e instanceof FishingHook) return false;
		if (Modules.TRAIL_OWN.get() && p.getOwner() != mc.player) return false;
		return e instanceof ThrownEnderpearl ? Modules.TRAIL_PEARLS.get() : e instanceof AbstractArrow ? Modules.TRAIL_ARROWS.get() : Modules.TRAIL_OTHERS.get();
	}

	private static Vec3 middle(Vec3 at, Entity e) {
		return at.add(0, e.getBbHeight() / 2, 0);
	}

	static void submit(Minecraft mc, SubmitNodeStorage nodes, Vec3 camera) {
		if (TRAILS.isEmpty()) return;
		long now = System.nanoTime();
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true), last = Modules.TRAIL_TIME.get(), half = Modules.TRAIL_WIDTH.get() / 2, strength = Modules.TRAIL_ALPHA.get() / 100;
		int rgb = Palette.argb(Modules.TRAIL_COLOR, 1) & 0xFFFFFF;
		WorldFx.add(nodes, WorldFx.TRAIL, v -> {
			for (var e : TRAILS.entrySet()) {
				List<Spot> spots = e.getValue();
				List<Vec3> path = new ArrayList<>(spots.size() + 1);
				float[] age = new float[spots.size() + 1];
				boolean flies = !e.getKey().isRemoved() && now - spots.getLast().time < 80_000_000;
				// While it flies the newest spot is still ahead of what is on screen.
				int n = spots.size() - (flies ? 1 : 0);
				for (int i = 0; i < n; i++) {
					age[i] = Anim.clamp01((now - spots.get(i).time) / 1e9f / last);
					path.add(spots.get(i).at.subtract(camera));
				}
				if (flies) path.add(middle(e.getKey().getPosition(partial), e.getKey()).subtract(camera));
				ribbon(v, path, age, half, strength, rgb);
			}
		});
	}

	/** A line along the path (relative to the camera) that always faces you; age runs from 0, new, to 1, gone. */
	public static void ribbon(VertexConsumer v, List<Vec3> path, float[] age, float half, float strength, int rgb) {
		int n = path.size();
		if (n < 2) return;
		Vec3[] side = new Vec3[n];
		int[] color = new int[n];
		for (int i = 0; i < n; i++) {
			Vec3 at = path.get(i), along = path.get(Math.min(n - 1, i + 1)).subtract(path.get(Math.max(0, i - 1))), out = along.cross(at);
			float fresh = 1 - age[i], near = Anim.clamp01(((float) at.length() - 0.7f) / 2.5f);
			side[i] = out.lengthSqr() < 1e-8 ? new Vec3(0, half * fresh, 0) : out.normalize().scale(half * (0.25 + 0.75 * fresh));
			color[i] = Anim.alpha(strength * fresh * fresh * near) << 24 | rgb;
		}
		for (int i = 1; i < n; i++) {
			point(v, path.get(i - 1).add(side[i - 1]), color[i - 1], 1);
			point(v, path.get(i).add(side[i]), color[i], 1);
			point(v, path.get(i).subtract(side[i]), color[i], -1);
			point(v, path.get(i - 1).subtract(side[i - 1]), color[i - 1], -1);
		}
	}

	private static void point(VertexConsumer v, Vec3 at, int color, float across) {
		v.addVertex((float) at.x, (float) at.y, (float) at.z).setColor(color).setUv(0, across).setUv3(0, 0).setLineWidth(0);
	}
}
