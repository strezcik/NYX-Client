package dev.nyxclient.mixin;

import dev.nyxclient.module.hud.Tps;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class TimeMixin {
	/** At the end, so it runs once: the first call hops to the main thread and never returns. */
	@Inject(method = "handleSetTime", at = @At("RETURN"))
	private void nyx$tps(ClientboundSetTimePacket packet, CallbackInfo ci) {
		Tps.onTime(packet.gameTime());
	}
}
