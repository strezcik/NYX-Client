package dev.nyxclient.plus;

import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Setting;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Which creatures a module goes for; every module that needs it has its own switches. */
public final class Targets {
	public final Setting.Toggle players, monsters, animals;

	Targets(Flag module, boolean players, boolean monsters, boolean animals) {
		this.players = module.toggle("players", "Players", players);
		this.monsters = module.toggle("monsters", "Monsters", monsters);
		this.animals = module.toggle("animals", "Animals and others", animals);
	}

	/** Never you, your friends, the dead or spectators. */
	public boolean is(@Nullable Entity e) {
		if (!(e instanceof LivingEntity l) || e == Minecraft.getInstance().player || !l.isAlive() || e instanceof ArmorStand || e.isSpectator()) return false;
		if (Modules.FRIENDS.is(e)) return false;
		return e instanceof Player ? players.get() : e instanceof Enemy ? monsters.get() : animals.get();
	}

	/** From your eyes to the nearest point of its box, as the server measures it. */
	public static double distance(Entity e) {
		return Math.sqrt(e.getBoundingBox().distanceToSqr(Minecraft.getInstance().player.getEyePosition()));
	}

	public static float angle(Vec3 at) {
		var p = Minecraft.getInstance().player;
		float[] r = Aim.rotation(at);
		return (float) Math.hypot(Mth.wrapDegrees(r[0] - p.getYRot()), r[1] - p.getXRot());
	}

	public List<LivingEntity> near(double range, boolean walls, String order) {
		Minecraft mc = Minecraft.getInstance();
		List<LivingEntity> out = new ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (is(e) && Fight.BACKTRACK.distance(e) <= range && (walls || mc.player.hasLineOfSight(e))) out.add((LivingEntity) e);
		}
		out.sort(switch (order) {
			case "Lowest health" -> Comparator.comparingDouble(e -> e.getHealth() + e.getAbsorptionAmount());
			case "Crosshair" -> Comparator.comparingDouble(e -> angle(body(e)));
			default -> Comparator.comparingDouble(Targets::distance);
		});
		return out;
	}

	public @Nullable LivingEntity best(double range, boolean walls, String order) {
		List<LivingEntity> l = near(range, walls, order);
		return l.isEmpty() ? null : l.getFirst();
	}

	/** The point of its body closest to your eyes, so reach is never wasted. */
	public static Vec3 body(Entity e) {
		return body(e.getBoundingBox());
	}

	static Vec3 body(AABB box) {
		Vec3 eye = Minecraft.getInstance().player.getEyePosition();
		AABB b = box.deflate(0.1);
		return new Vec3(Mth.clamp(eye.x, b.minX, b.maxX), Mth.clamp(eye.y, b.minY, b.maxY), Mth.clamp(eye.z, b.minZ, b.maxZ));
	}
}
