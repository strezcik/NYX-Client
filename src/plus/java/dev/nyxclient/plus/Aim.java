package dev.nyxclient.plus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Looks somewhere for the server only: your own view stays where it is. */
public final class Aim {
	private static float yaw, pitch, ownYaw, ownPitch, sentYaw, sentPitch;
	private static boolean wanted, swapped;

	private Aim() {
	}

	static float[] rotation(Vec3 at) {
		Vec3 d = at.subtract(Minecraft.getInstance().player.getEyePosition());
		return new float[] {(float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90, (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()))};
	}

	/** Sent with the next position. */
	static void at(Vec3 p) {
		float[] r = rotation(p);
		to(r[0], r[1]);
	}

	static void to(float y, float p) {
		yaw = y;
		pitch = Mth.clamp(p, -90, 90);
		wanted = true;
	}

	/** Where the server has you looking. */
	static float yaw() {
		return sentYaw;
	}

	static float pitch() {
		return sentPitch;
	}

	/** Turns your real view. */
	static void turn(float y, float p) {
		LocalPlayer me = Minecraft.getInstance().player;
		me.setYRot(me.getYRot() + Mth.wrapDegrees(y - me.getYRot()));
		me.setXRot(Mth.clamp(p, -90, 90));
	}

	/** The server already has you looking there. */
	static boolean arrived(Vec3 p) {
		float[] r = rotation(p);
		return Math.abs(Mth.wrapDegrees(r[0] - sentYaw)) < 20 && Math.abs(r[1] - sentPitch) < 20;
	}

	private static double ownY;
	private static boolean lifted;

	/** Around sending the position. */
	public static void begin(LocalPlayer p) {
		double lift = Plus.CRITICALS.lift();
		if (lift > 0) {
			lifted = true;
			ownY = p.getY();
			p.setPosRaw(p.getX(), ownY + lift, p.getZ());
			p.setOnGround(false);
		}
		if (wanted) {
			ownYaw = p.getYRot();
			ownPitch = p.getXRot();
			// Stays near the last one: a jump over many turns looks odd to others.
			p.setYRot(sentYaw + Mth.wrapDegrees(yaw - sentYaw));
			p.setXRot(pitch);
			swapped = true;
			wanted = false;
		}
		sentYaw = p.getYRot();
		sentPitch = p.getXRot();
	}

	public static void end(LocalPlayer p) {
		if (lifted) {
			lifted = false;
			p.setPosRaw(p.getX(), ownY, p.getZ());
			p.setOnGround(true);
		}
		if (!swapped) return;
		swapped = false;
		p.setYRot(ownYaw);
		p.setXRot(ownPitch);
	}
}
