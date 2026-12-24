package dev.nyxclient.mixin;

import net.minecraft.world.level.Level;
import dev.nyxclient.ui.Lang;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import dev.nyxclient.ui.Instant;
import dev.nyxclient.ui.KeptPacks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.StreamGuard;
import dev.nyxclient.ui.WorldFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class PacketListenerMixin {
	@Inject(method = "handleEntityEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;I)V"))
	private void nyx$totem(ClientboundEntityEventPacket packet, CallbackInfo ci) {
		var entity = packet.getEntity(Minecraft.getInstance().level);
		Modules.TOTEMS.popped(entity);
		if (Modules.TOTEM_POP.enabled() && Modules.POP_RING.get()) WorldFx.pop(entity);
	}

	@WrapOperation(method = "handleEntityEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;I)V"))
	private void nyx$popParticles(ParticleEngine engine, Entity entity, ParticleOptions type, int ticks, Operation<Void> original) {
		if (Modules.TOTEM_POP.enabled()) ticks = Math.round(ticks * Modules.POP_PARTICLES.get() / 100);
		if (ticks > 0) original.call(engine, entity, type, ticks);
	}

	@WrapOperation(method = "handleEntityEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;playLocalSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V"))
	private void nyx$popSound(ClientLevel level, double x, double y, double z, SoundEvent sound, SoundSource source, float volume, float pitch, boolean delay, Operation<Void> original) {
		if (Modules.TOTEM_POP.enabled()) volume *= Modules.POP_VOLUME.get() / 100;
		if (volume > 0) original.call(level, x, y, z, sound, source, volume, pitch, delay);
	}

	@Inject(method = "handleEntityEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;handleEntityEvent(B)V"))
	private void nyx$died(ClientboundEntityEventPacket packet, CallbackInfo ci) {
		if (packet.getEventId() == net.minecraft.world.entity.EntityEvent.DEATH) dev.nyxclient.ui.KillFx.died(packet.getEntity(Minecraft.getInstance().level));
	}

	@Inject(method = "handleRemoveEntities", at = @At("RETURN"))
	private void nyx$removed(ClientboundRemoveEntitiesPacket packet, CallbackInfo ci) {
		packet.entityIds().forEach((int id) -> Instant.confirmed(id));
	}

	@Inject(method = "handleLogin", at = @At("RETURN"))
	private void nyx$joined(CallbackInfo ci) {
		KeptPacks.settle();
	}

	@Inject(method = "handlePlayerCombatKill", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;shouldShowDeathScreen()Z"))
	private void nyx$deathSpot(ClientboundPlayerCombatKillPacket packet, CallbackInfo ci) {
		if (!Modules.DEATH_SPOT.enabled() || StreamGuard.on()) return;
		Minecraft mc = Minecraft.getInstance();
		String at = mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ();
		var dimension = mc.level.dimension();
		String where = dimension == Level.OVERWORLD ? Lang.tr("Overworld") : dimension == Level.NETHER ? "Nether" : dimension == Level.END ? Lang.tr("End") : dimension.identifier().getPath().replace('_', ' ');
		String[] parts = Lang.tr("You died at %s in the %s", "\n", where).split("\n", 2);
		mc.gui.hud.getChat().addClientSystemMessage(Component.literal(parts[0])
			.append(Component.literal(at).withStyle(s -> s.withUnderlined(true).withClickEvent(new ClickEvent.CopyToClipboard(at))))
			.append(parts[1]));
	}
}
