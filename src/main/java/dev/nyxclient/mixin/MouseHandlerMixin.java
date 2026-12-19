package dev.nyxclient.mixin;

import dev.nyxclient.Clicks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import dev.nyxclient.module.Modules;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	/** Scrolling while zoomed changes the zoom instead of the hotbar slot. */
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void nyx$zoomScroll(long handle, double x, double y, CallbackInfo ci) {
		if (Minecraft.getInstance().gui.screen() == null && (Modules.ZOOM.scrolled(y) || dev.nyxclient.ui.SlotTools.scrolled(y))) ci.cancel();
	}

	/** Zoomed in, the mouse turns slower to match; in freelook it turns the camera, not the player. */
	@Redirect(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void nyx$turn(LocalPlayer player, double x, double y) {
		float f = Modules.ZOOM.factor();
		if (Modules.FREELOOK.held()) Modules.FREELOOK.turn(x / f, y / f);
		else player.turn(x / f, y / f);
	}

	/** Counts clicks in game for CPS. */
	@Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
	private void nyx$click(long handle, MouseButtonInfo info, int action, CallbackInfo ci) {
		if (action == 0) dev.nyxclient.ui.SlotTools.released = true;
		Minecraft mc = Minecraft.getInstance();
		if (action == 1 && info.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen
			&& Modules.SPOTIFY.clicked(((MouseHandler) (Object) this).getScaledXPos(mc.getWindow()), ((MouseHandler) (Object) this).getScaledYPos(mc.getWindow()))) {
			ci.cancel();
			return;
		}
		if (action != 1 || mc.gui.screen() != null) return;
		Clicks.press(info.button());
		if (info.button() == 2 && Modules.FRIENDS.middleClick()) ci.cancel();
	}
}
