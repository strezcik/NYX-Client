package dev.nyxclient.compat;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;

/** Lines the client itself puts into the chat; 1.21.11 can't tell them from the server's. */
public interface Chat {
	default void addClientSystemMessage(Component text) {
		GuiMessageSource.own = true;
		try {
			((ChatComponent) this).addMessage(text);
		} finally {
			GuiMessageSource.own = false;
		}
	}
}
