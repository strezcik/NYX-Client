package dev.nyxclient.mixin;

import dev.nyxclient.ui.SlotTools;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Item locks and the sort button. */
@Mixin(AbstractContainerScreen.class)
abstract class ContainerToolsMixin {
	@Shadow
	protected @Nullable Slot hoveredSlot;
	@Shadow
	@Final
	protected AbstractContainerMenu menu;

	@Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
	private void nyx$locked(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
		if (SlotTools.blocks(menu, slot, slotId, input)) ci.cancel();
	}

	@Inject(method = "extractSlot", at = @At("RETURN"))
	private void nyx$lock(GuiGraphicsExtractor g, Slot slot, int mx, int my, CallbackInfo ci) {
		SlotTools.drawSlot(g, slot);
	}

	@Inject(method = "extractSlots", at = @At("RETURN"))
	private void nyx$button(GuiGraphicsExtractor g, int mx, int my, CallbackInfo ci) {
		SlotTools.drawButton(g, (AbstractContainerScreen<?>) (Object) this, mx, my);
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void nyx$key(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		// Typing a name in an anvil or searching for a recipe isn't a shortcut.
		if (((net.minecraft.client.gui.screens.Screen) (Object) this).getFocused() instanceof net.minecraft.client.gui.components.EditBox) return;
		if (SlotTools.keyPressed((AbstractContainerScreen<?>) (Object) this, hoveredSlot, event.key())) cir.setReturnValue(true);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void nyx$click(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
		if (event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || !SlotTools.overButton(screen, event.x(), event.y())) return;
		SlotTools.sort(screen, null);
		cir.setReturnValue(true);
	}
}
