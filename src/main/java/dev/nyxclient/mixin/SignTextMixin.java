package dev.nyxclient.mixin;

import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.joml.Vector2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSignEditScreen.class)
abstract class SignTextMixin {
	@Unique
	private boolean nyx$was;

	/** The writing on the sign looks as it will in the world; only the screen around it is Nyx's. */
	@Inject(method = "extractSignText", at = @At("HEAD"))
	private void nyx$plain(GuiGraphicsExtractor g, Vector2f cursor, CallbackInfo ci) {
		nyx$was = VanillaStyle.active;
		VanillaStyle.active = false;
	}

	@Inject(method = "extractSignText", at = @At("RETURN"))
	private void nyx$back(GuiGraphicsExtractor g, Vector2f cursor, CallbackInfo ci) {
		VanillaStyle.active = nyx$was;
	}
}
