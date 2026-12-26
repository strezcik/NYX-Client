package dev.nyxclient.compat;

import net.minecraft.client.GuiMessageTag;
import org.jspecify.annotations.Nullable;

/** Who a chat line is from; 1.21.11 only shows it by the mark on the line. */
public enum GuiMessageSource {
	PLAYER, SYSTEM_SERVER, SYSTEM_CLIENT;

	/** Set while Nyx writes a line of its own. */
	static boolean own;

	public static GuiMessageSource of(@Nullable GuiMessageTag tag) {
		return own ? SYSTEM_CLIENT : tag == GuiMessageTag.system() || tag == GuiMessageTag.systemSinglePlayer() ? SYSTEM_SERVER : PLAYER;
	}
}
