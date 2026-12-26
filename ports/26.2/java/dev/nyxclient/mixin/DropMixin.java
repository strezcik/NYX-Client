package dev.nyxclient.mixin;

import dev.nyxclient.ui.SlotTools;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
abstract class DropMixin {
	@Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
	private void nyx$locked(boolean all, CallbackInfoReturnable<Boolean> cir) {
		if (!SlotTools.mayDrop(((LocalPlayer) (Object) this).getInventory().getSelectedItem())) cir.setReturnValue(false);
	}
}
