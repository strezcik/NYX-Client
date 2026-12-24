package dev.nyxclient.mixin;

import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.ServerData;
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
	private void nyx$packs(Minecraft mc, ServerAddress address, ServerData server, TransferState transfer, CallbackInfo ci) {
		dev.nyxclient.module.Modules.AUTO_RECONNECT.connecting(server);
		KeptPacks.connecting(server.ip);
	}
}
