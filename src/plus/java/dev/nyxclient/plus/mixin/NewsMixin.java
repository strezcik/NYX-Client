package dev.nyxclient.plus.mixin;

import dev.nyxclient.plus.Find;
import dev.nyxclient.plus.Plus;
import dev.nyxclient.plus.See;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket;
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

	@Inject(method = "handleBlockUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V", shift = At.Shift.AFTER))
	private void nyx$changing(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
		Plus.changing(packet.getPos(), packet.getBlockState());
	}

	@Inject(method = "handleChunkBlocksUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V", shift = At.Shift.AFTER))
	private void nyx$allChanging(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
		packet.runUpdates(Plus::changing);
	}

	@Inject(method = "handleSoundEvent", at = @At("RETURN"))
	private void nyx$soundEvent(ClientboundSoundPacket packet, CallbackInfo ci) {
		Find.NOISES.sound(packet.getSound().value().location(), packet.getX(), packet.getY(), packet.getZ());
	}

	@Inject(method = "handleBlockEvent", at = @At("RETURN"))
	private void nyx$blockEvent(ClientboundBlockEventPacket packet, CallbackInfo ci) {
		Find.NOISES.moved(packet.getPos(), packet.getBlock());
	}

	@Inject(method = "handleBlockDestruction", at = @At("RETURN"))
	private void nyx$blockDestruction(ClientboundBlockDestructionPacket packet, CallbackInfo ci) {
		Find.NOISES.mined(packet.getPos());
	}

	@Inject(method = "handleLevelEvent", at = @At("RETURN"))
	private void nyx$levelEvent(ClientboundLevelEventPacket packet, CallbackInfo ci) {
		// Those for everyone come from a made-up place.
		if (!packet.isGlobalEvent()) Find.NOISES.event(packet.getType(), packet.getPos(), packet.getData());
	}

	@Inject(method = "handleLevelChunkWithLight", at = @At("RETURN"))
	private void nyx$chunk(ClientboundLevelChunkWithLightPacket packet, CallbackInfo ci) {
		Find.HIDDEN.chunk(packet);
	}

	@Inject(method = "handleBlockEntityData", at = @At("RETURN"))
	private void nyx$given(ClientboundBlockEntityDataPacket packet, CallbackInfo ci) {
		Find.HIDDEN.given(packet.getPos(), packet.getType());
	}

	@Inject(method = "handleWaypoint", at = @At("RETURN"))
	private void nyx$waypoint(ClientboundTrackedWaypointPacket packet, CallbackInfo ci) {
		Find.LOCATOR.heard(packet.waypoint());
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
