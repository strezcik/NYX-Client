package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Carries the camera from one view to the next: perspectives, freelook and freecam. A view is an angle, a distance
 * behind that angle and an offset from the eyes; only the difference to the old view fades out, so you keep full control meanwhile.
 */
public final class CameraGlide {
	/** The camera flies on its own, away from the player. */
	public static boolean free;
	private static boolean moving;

	private int mode = -1;
	private @Nullable Entity entity;
	private Vec3 eye = Vec3.ZERO, away = Vec3.ZERO;
	private float dYaw, dPitch, dDistance;
	private long start;
	private float seconds;

	/** The view to draw. */
	public Vec3 offset = Vec3.ZERO;
	public float yaw, pitch, distance;

	public static boolean moving() {
		return moving && !StreamGuard.clean();
	}

	/** Takes the view the game wants now; false if that is also the one to draw. */
	public boolean step(int mode, Entity entity, Vec3 eye, Vec3 offset, float yaw, float pitch, float distance) {
		long now = Util.getNanos();
		// Another world, a teleport or someone else's eyes: nothing to glide from.
		boolean cut = entity != this.entity || this.eye.distanceToSqr(eye) > 100 || !Modules.SMOOTH_F5.enabled();
		if (cut) seconds = 0;
		else if (mode != this.mode) {
			dYaw = Mth.wrapDegrees(this.yaw - yaw);
			// Front and back are half a turn apart: always the same way around, not whichever rounding picks.
			if (dYaw < -179) dYaw += 360;
			dPitch = this.pitch - pitch;
			dDistance = this.distance - distance;
			away = this.offset.subtract(offset);
			start = now;
			seconds = Modules.CAMERA_TIME.get() + Math.min(0.4f, (float) away.length() * 0.01f);
		}
		this.mode = mode;
		this.entity = entity;
		this.eye = eye;
		float t = seconds <= 0 ? 1 : Math.min(1, (now - start) / 1e9f / seconds), left = 1 - t * t * t * (t * (t * 6 - 15) + 10);
		moving = t < 1;
		if (!moving) seconds = 0;
		this.yaw = yaw + dYaw * left;
		this.pitch = pitch + dPitch * left;
		this.distance = Math.max(0, distance + dDistance * left);
		this.offset = offset.add(away.scale(left));
		return moving;
	}
}
