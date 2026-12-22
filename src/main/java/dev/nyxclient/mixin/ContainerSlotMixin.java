package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The creative item grid is drawn by Nyx as one piece, wells and items together, so a scroll
 * can slide it: the rows coming into view are filled from the item list, never popped in.
 */
@Mixin(AbstractContainerScreen.class)
abstract class ContainerSlotMixin {
	@Inject(method = "extractSlots", at = @At("HEAD"))
	private void nyx$grid(GuiGraphicsExtractor g, int mx, int my, CallbackInfo ci) {
		if (!((Object) this instanceof CreativeModeInventoryScreen s) || !VanillaStyle.creativeGrid(s)) return;
		CreativeModeInventoryScreen.ItemPickerMenu menu = (CreativeModeInventoryScreen.ItemPickerMenu) s.getMenu();
		int top = ((ItemPickerAccess) menu).nyx$row(((CreativeAccess) s).nyx$scroll());
		float off = VanillaStyle.CREATIVE_Y.get(Modules.INV_SPEED.get());
		float veil = Modules.INV_SCROLL.index() == 1 ? Math.min(1f, Math.abs(off) / 18f) : 0;
		if (veil > 0) off = 0;
		int extra = (int) Math.ceil(Math.abs(off) / 18f);
		g.enableScissor(8, 17, 8 + 162, 17 + 90);
		g.pose().pushMatrix();
		g.pose().translate(0, off);
		for (int r = -extra; r < 5 + extra; r++) {
			int row = top + r;
			for (int col = 0; col < 9; col++) {
				int x = 9 + col * 18, y = 18 + r * 18;
				VanillaStyle.slotWell(g, x - 1, y - 1, 1f);
				int i = row * 9 + col;
				if (row < 0 || i >= menu.items.size()) continue;
				ItemStack stack = menu.items.get(i);
				g.item(stack, x, y);
				g.itemDecorations(Minecraft.getInstance().font, stack, x, y);
			}
		}
		g.pose().popMatrix();
		if (veil > 0) {
			g.nextStratum();
			Glass.fill(g, 8, 17, 162, 90, 0, Anim.alpha(veil * 0.95f) << 24 | 0x0D0D10);
		}
		g.disableScissor();
	}

	/** The grid slots themselves are drawn above. */
	@Inject(method = "extractSlot", at = @At("HEAD"), cancellable = true)
	private void nyx$skip(GuiGraphicsExtractor g, Slot slot, int mx, int my, CallbackInfo ci) {
		if (VanillaStyle.isGridSlot(slot) && (Object) this instanceof CreativeModeInventoryScreen s && VanillaStyle.creativeGrid(s)) ci.cancel();
	}
}
