package dev.nyxclient;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayDeque;

/** Mouse clicks of the last second, for CPS. Fed from MouseHandlerMixin while no menu is open. */
public final class Clicks {
	private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();

	private Clicks() {
	}

	public static void press(int button) {
		if (button == InputConstants.MOUSE_BUTTON_LEFT) LEFT.add(System.currentTimeMillis());
		else if (button == InputConstants.MOUSE_BUTTON_RIGHT) RIGHT.add(System.currentTimeMillis());
	}

	public static int left() {
		return count(LEFT);
	}

	public static int right() {
		return count(RIGHT);
	}

	private static int count(ArrayDeque<Long> q) {
		long cut = System.currentTimeMillis() - 1000;
		while (!q.isEmpty() && q.peekFirst() < cut) q.pollFirst();
		return q.size();
	}
}
