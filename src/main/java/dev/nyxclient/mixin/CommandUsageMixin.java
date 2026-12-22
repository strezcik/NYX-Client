package dev.nyxclient.mixin;

import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.NyxChat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.CommandSuggestions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(CommandSuggestions.class)
abstract class CommandUsageMixin {
	/** The hint and error line above the chat bar. */
	@Redirect(method = "extractUsage", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private void nyx$glass(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
		if (NyxChat.look(Minecraft.getInstance().gui.screen())) Glass.fill(g, x0 - 3, y0, x1 - x0 + 6, y1 - y0, 4, Anim.alpha(0.85f) << 24 | 0x0D0D10);
		else g.fill(x0, y0, x1, y1, color);
	}
}
