package dev.nyxclient.mixin;

import dev.nyxclient.Nyx;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class KeyboardMixin {
	@Inject(method = "keyPress", at = @At("HEAD"))
	private void nyx$press(long handle, int action, KeyEvent event, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (action == 0) dev.nyxclient.ui.SlotTools.released = true;
		if (action == 1 && mc.player != null && mc.gui.screen() == null && handle == mc.getWindow().handle()) Nyx.keyPressed(event.key());
	}
}
