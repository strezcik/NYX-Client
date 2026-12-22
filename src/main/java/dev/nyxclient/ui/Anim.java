package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import org.jspecify.annotations.Nullable;

/**
 * A value that glides toward a target. It runs on real elapsed time, not game ticks,
 * so motion stays smooth at any frame rate and on a lagging server.
 */
public final class Anim {
	/** What a movement belongs to, so each kind has its own switch. */
	public enum Kind {
		OPEN, SETTLE, HOVER, SCROLL, HUD, ZOOM;

		public boolean moves() {
			return Modules.ANIMATIONS.enabled() && !(Modules.POTATO.enabled() && Modules.POTATO_STILL.get()) && (switch (this) {
				case OPEN -> Modules.ANIM_OPEN;
				case SETTLE -> Modules.ANIM_SETTLE;
				case HOVER -> Modules.ANIM_HOVER;
				case SCROLL -> Modules.ANIM_SCROLL;
				case HUD -> Modules.ANIM_HUD;
				case ZOOM -> Modules.ANIM_ZOOM;
			}).get();
		}
	}

	private final @Nullable Kind kind;
	private final float speed;
	private float value;
	private float target;
	private long last = System.nanoTime();

	/** speed: higher settles faster; about 12 settles in a quarter of a second. */
	public Anim(float speed, float start) {
		this(speed, start, null);
	}

	public Anim(float speed, float start, @Nullable Kind kind) {
		this.kind = kind;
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
		return get(1f);
	}

	/** factor: a speed of its own on top of the general one. */
	public float get(float factor) {
		if (kind != null && !kind.moves()) return value = target;
		long now = System.nanoTime();
		float dt = Math.min((now - last) / 1_000_000_000f, 0.1f);
		last = now;
		value += (target - value) * (1f - (float) Math.exp(-speed * Modules.ANIM_SPEED.get() * factor * dt));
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
