package dev.nyxclient.mixin;

import dev.nyxclient.ui.KeptPacks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ConnectScreen.class)
abstract class ConnectMixin {
	@Inject(method = "connect", at = @At("HEAD"))
	private void nyx$packs(CallbackInfo ci) {
		var server = Minecraft.getInstance().getCurrentServer();
		KeptPacks.connecting(server == null ? "" : server.ip);
	}
}
