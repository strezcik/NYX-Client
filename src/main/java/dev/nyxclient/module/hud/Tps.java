package dev.nyxclient.module.hud;

import java.util.ArrayDeque;
/** Server speed, measured from its time packets. */
public final class Tps extends TextHud {
	private static final ArrayDeque<long[]> TIMES = new ArrayDeque<>();
	private static float tps = 20f;

	public Tps() {
		super("tps", "TPS", "How fast the server runs; 20 is full speed", '\ue038', 0.008f, 0.42f, false);
		graphed();
	}

	/** A time packet arrived: compares world time with real time over the last few packets. */
	public static void onTime(long gameTime) {
		long now = System.currentTimeMillis();
		long[] last = TIMES.peekLast();
		// A new world, a jump in time or a long pause: start over.
		if (last != null && (gameTime <= last[0] || now - last[1] > 10_000)) TIMES.clear();
		TIMES.add(new long[] {gameTime, now});
		if (TIMES.size() > 6) TIMES.poll();
		long[] a = TIMES.peekFirst();
		if (now > a[1]) tps = Math.min(20f, (gameTime - a[0]) * 1000f / (now - a[1]));
	}

	@Override
	protected float sample() {
		return tps;
	}

	@Override
	protected String text(boolean preview) {
		return String.format(java.util.Locale.ROOT, "%.1f TPS", tps);
	}
}
