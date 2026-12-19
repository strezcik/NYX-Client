package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.nyxclient.module.Modules;
import dev.nyxclient.screen.NyxPauseScreen;
import dev.nyxclient.screen.menu.NyxLockScreen;
import dev.nyxclient.screen.menu.NyxServerScreen;
import dev.nyxclient.screen.menu.NyxTitleScreen;
import dev.nyxclient.screen.menu.NyxWorldScreen;
import dev.nyxclient.ui.StreamGuard;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
abstract class GuiMixin {
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;screen:Lnet/minecraft/client/gui/screens/Screen;"))
	private Screen nyx$forViewers(Screen screen) {
		return StreamGuard.screen(screen);
	}

	/** Swaps the vanilla pause, title, world and server menus for Nyx's. F3+Esc (no menu) still pauses without one. */
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen nyx$pauseScreen(Screen screen) {
		if (screen instanceof PauseScreen pause && pause.showsPauseMenu() && !NyxPauseScreen.openingVanilla && Modules.INTERFACE.pauseMenu.get()) {
			return new NyxPauseScreen();
		}
		if (!Modules.INTERFACE.titleScreen.get()) return screen;
		if (screen instanceof TitleScreen) {
			return NyxLockScreen.unlocked ? new NyxTitleScreen() : new NyxLockScreen();
		}
		if (screen instanceof SelectWorldScreen worlds) {
			return new NyxWorldScreen(((ScreenParents.Worlds) worlds).nyx$parent());
		}
		if (screen instanceof JoinMultiplayerScreen servers) {
			return new NyxServerScreen(((ScreenParents.Servers) servers).nyx$parent());
		}
		return screen;
	}
}
