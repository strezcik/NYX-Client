package dev.nyxclient.compat;

import net.minecraft.client.GuiMessage;

/** The message a line of chat belongs to; ChatLineMixin keeps it. */
public interface MessageLine {
	default GuiMessage parent() {
		throw new AssertionError();
	}

	default void nyx$parent(GuiMessage message) {
		throw new AssertionError();
	}
}
