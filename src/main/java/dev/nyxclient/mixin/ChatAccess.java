package dev.nyxclient.mixin;

import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChatComponent.class)
public interface ChatAccess {
	@Accessor("allMessages")
	List<GuiMessage> nyx$all();

	@Accessor("trimmedMessages")
	List<GuiMessage.Line> nyx$lines();

	@Accessor("chatScrollbarPos")
	int nyx$scroll();

	@Invoker("refreshTrimmedMessages")
	void nyx$refresh();
}
