package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.SlotTools;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeScreenMixin {
	@Shadow
	private float scrollOffs;
	@Shadow
	private boolean hasClickedOutside;

	@Unique
	private int nyx$row;

	@Unique
	private int nyx$rowNow() {
		return ((ItemPickerAccess) ((CreativeModeInventoryScreen) (Object) this).getMenu()).nyx$row(scrollOffs);
	}

	/** This screen handles clicks without asking the one it is built on. */
	@Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
	private void nyx$locked(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
		if (slot != null || hasClickedOutside) {
			if (SlotTools.blocks(((CreativeModeInventoryScreen) (Object) this).getMenu(), slot, slotId, input)) ci.cancel();
		}
	}

	@Inject(method = "mouseScrolled", at = @At("HEAD"))
	private void nyx$before(double x, double y, double sx, double sy, CallbackInfoReturnable<Boolean> cir) {
		nyx$row = nyx$rowNow();
	}

	/** The grid jumped by whole rows; start it where it was and let it slide into place. */
	@Inject(method = "mouseScrolled", at = @At("RETURN"))
	private void nyx$after(double x, double y, double sx, double sy, CallbackInfoReturnable<Boolean> cir) {
		int moved = nyx$rowNow() - nyx$row;
		if (moved != 0 && VanillaStyle.inventory() && Modules.INV_SCROLL.index() < 2) {
			VanillaStyle.CREATIVE_Y.snap(Math.clamp(VanillaStyle.CREATIVE_Y.get() + moved * 18f, -90f, 90f)).to(0f);
		}
	}
}
