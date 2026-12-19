package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;

/**
 * A value that glides toward a target. It runs on real elapsed time, not game ticks,
 * so motion stays smooth at any frame rate and on a lagging server.
 */
public final class Anim {
	private final float speed;
	private float value;
	private float target;
	private long last = System.nanoTime();

	/** speed: higher settles faster; about 12 settles in a quarter of a second. */
	public Anim(float speed, float start) {
		this.speed = speed;
		this.value = start;
		this.target = start;
	}

	public Anim to(float target) {
		// The picture for viewers must not move what yours is animating.
		if (StreamGuard.clean()) return this;
		this.target = target;
		return this;
	}

	public Anim snap(float v) {
		value = v;
		target = v;
		return this;
	}

	public float target() {
		return target;
	}

	public float get() {
		long now = System.nanoTime();
		float dt = Math.min((now - last) / 1_000_000_000f, 0.1f);
		last = now;
		value += (target - value) * (1f - (float) Math.exp(-speed * Modules.INTERFACE.speed.get() * dt));
		if (Math.abs(target - value) < 0.0005f) value = target;
		return value;
	}

	public static float clamp01(float v) {
		return v < 0f ? 0f : Math.min(v, 1f);
	}

	public static int white(float a) {
		return alpha(a) << 24 | 0xFFFFFF;
	}

	public static int alpha(float a) {
		return Math.round(clamp01(a) * 255f);
	}
}
