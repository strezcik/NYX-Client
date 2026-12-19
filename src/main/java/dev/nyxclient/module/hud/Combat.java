package dev.nyxclient.module.hud;

import dev.nyxclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** Last confirmed hit and the current streak. */
public final class Combat extends TextHud {
	private static @Nullable LivingEntity target;
	private static float pendingReach, reach;
	private static @Nullable LivingEntity struck;
	private static int targetHurt, combo;
	private static long until, lastHit, struckAt;

	public Combat() {
		super("combat", "Reach and Combo", "Distance of your last hit and hits in a row", '\ue2b4', 0.008f, 0.5f, false);
	}

	/** Called for every attack you make. */
	public static void attacked(Entity e) {
		var p = Minecraft.getInstance().player;
		if (p == null || !(e instanceof LivingEntity living)) return;
		pendingReach = (float) Math.sqrt(e.getBoundingBox().distanceToSqr(p.getEyePosition()));
		target = struck = living;
		struckAt = System.currentTimeMillis();
		targetHurt = living.hurtTime;
		until = System.currentTimeMillis() + 1000;
	}

	/** Whom you attacked in the last moments. */
	static @Nullable LivingEntity last() {
		return struck != null && System.currentTimeMillis() - struckAt < 1500 ? struck : null;
	}

	/** Every tick, also while the element is off: the crosshair's hit marker needs it too. */
	public static void track() {
		var p = Minecraft.getInstance().player;
		if (p == null) {
			target = struck = null;
			return;
		}
		if (p.hurtTime > 0) combo = 0;
		long now = System.currentTimeMillis();
		// The swing only counts once the target turns red.
		if (target != null) {
			if (target.hurtTime > targetHurt) {
				reach = pendingReach;
				combo++;
				Modules.CROSSHAIR.onHit();
				lastHit = now;
				target = null;
			} else {
				targetHurt = target.hurtTime;
				if (now > until) target = null;
			}
		}
		if (now - lastHit > 3000) combo = 0;
	}

	@Override
	protected String text(boolean preview) {
		return String.format(java.util.Locale.ROOT, "%.2f", reach) + " blocks  |  " + combo + " combo";
	}
}
