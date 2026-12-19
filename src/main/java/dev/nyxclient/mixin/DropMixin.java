package dev.nyxclient.mixin;

import dev.nyxclient.ui.SlotTools;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
abstract class DropMixin {
	@Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
	private void nyx$locked(LocalPlayer player, boolean all, CallbackInfo ci) {
		if (!SlotTools.mayDrop(player.getInventory().getSelectedItem())) ci.cancel();
	}
}
