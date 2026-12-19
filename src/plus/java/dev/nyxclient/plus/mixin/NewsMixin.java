package dev.nyxclient.plus.mixin;

import dev.nyxclient.plus.See;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class NewsMixin {
	@Inject(method = "handlePlayerInfoRemove", at = @At("RETURN"))
	private void nyx$left(ClientboundPlayerInfoRemovePacket packet, CallbackInfo ci) {
		See.left(packet.profileIds());
	}

	@Inject(method = "handleBlockUpdate", at = @At("RETURN"))
	private void nyx$block(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
		See.changed(packet.getPos(), packet.getBlockState());
	}

	@Inject(method = "handleChunkBlocksUpdate", at = @At("RETURN"))
	private void nyx$blocks(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
		packet.runUpdates(See::changed);
	}
}
