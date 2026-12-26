package dev.nyxclient.mixin;

import dev.nyxclient.compat.MessageLine;
import net.minecraft.client.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(GuiMessage.Line.class)
abstract class ChatLineMixin implements MessageLine {
	@Unique
	private GuiMessage nyx$message;

	@Override
	public GuiMessage parent() {
		return nyx$message;
	}

	@Override
	public void nyx$parent(GuiMessage message) {
		nyx$message = message;
	}
}
