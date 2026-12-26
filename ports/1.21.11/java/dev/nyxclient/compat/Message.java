package dev.nyxclient.compat;

import net.minecraft.client.GuiMessage;

public interface Message {
	default GuiMessageSource source() {
		return GuiMessageSource.of(((GuiMessage) (Object) this).tag());
	}
}
