package dev.nyxclient.mixin;

import com.mojang.authlib.GameProfile;
import dev.nyxclient.host.WorldHost;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLoginPacketListenerImpl.class)
abstract class LoginMixin {
	@Shadow
	@Final
	private MinecraftServer server;
	@Shadow
	@Final
	private Connection connection;

	@Shadow
	public abstract void disconnect(Component reason);

	/** Comes back every tick until it goes through, so waiting for the host's word is just not going on yet. */
	@Inject(method = "verifyLoginAndFinishConnectionSetup", at = @At("HEAD"), cancellable = true)
	private void nyx$letIn(GameProfile profile, CallbackInfo ci) {
		if (connection.isMemoryConnection() || !WorldHost.guards(server)) return;
		Component no = WorldHost.refusal(profile);
		if (no == null) return;
		if (no != WorldHost.WAIT) disconnect(no);
		ci.cancel();
	}
}
