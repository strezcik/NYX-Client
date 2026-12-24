package dev.nyxclient.ui;

import dev.nyxclient.mixin.ContainerAccess;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.text.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Locked items, sorting and the hotbar scroll. Everything goes through normal clicks, a few per tick. */
public final class SlotTools {
	private static final char LOCK = '\ue10b', SORT = '\ue047';
	private static final int BUTTON = 12;
	private static final Comparator<ItemStack> ORDER = Comparator
		.<ItemStack>comparingInt(s -> s.isEmpty() ? 1 : 0)
		.thenComparingInt(s -> BuiltInRegistries.ITEM.getId(s.getItem()))
		.thenComparingInt(s -> -s.getCount())
		.thenComparingInt(ItemStack::getDamageValue);
	private static final Anim HOVER = new Anim(14f, 0f, Anim.Kind.HOVER);

	private static @Nullable AbstractContainerMenu sorting;
	private static List<Slot> slots = List.of();
	private static int steps;

	private SlotTools() {
	}

	// ---- locks ----

	private static @Nullable Item asked;
	private static long askedAt;
	/** A key or button went up since: holding Q down is not pressing it twice. */
	public static boolean released;

	private static boolean locked(ItemStack s) {
		return Modules.ITEM_LOCK.enabled() && !s.isEmpty() && Modules.LOCKED_ITEMS.has(s.getItem());
	}

	/** False while this stack must not be dropped; the second press in a row lets it go. */
	public static boolean mayDrop(ItemStack s) {
		if (!locked(s)) return true;
		long now = Util.getMillis();
		boolean twice = Modules.LOCK_DROP.get().equals("Press twice");
		if (twice && asked == s.getItem() && released && now - askedAt < 700) {
			asked = null;
			return true;
		}
		// Held down: keep waiting for the key to come up, without starting over each time it repeats.
		if (asked != s.getItem() || released) askedAt = now;
		asked = s.getItem();
		released = false;
		Minecraft.getInstance().gui.hud.setOverlayMessage(Component.literal(Lang.tr(twice ? "This item is locked. Press again to drop it" : "This item is locked")), false);
		return false;
	}

	/** True when this click would drop a locked item. */
	public static boolean blocks(AbstractContainerMenu menu, @Nullable Slot slot, int slotId, ContainerInput input) {
		if (slot != null) return input == ContainerInput.THROW && !mayDrop(slot.getItem());
		return slotId == AbstractContainerMenu.SLOT_CLICKED_OUTSIDE && (input == ContainerInput.PICKUP || input == ContainerInput.THROW) && !mayDrop(menu.getCarried());
	}

	public static void drawSlot(GuiGraphicsExtractor g, Slot s) {
		if (!(s.container instanceof Inventory) || !locked(s.getItem())) return;
		// The lock jumps when it just kept something from being dropped.
		float k = asked == s.getItem().getItem() ? Math.max(0, 1 - (Util.getMillis() - askedAt) / 700f) : 0;
		Text.icon(g, LOCK, 6 + 4 * k, s.x + 13.5f, s.y + 2.5f, Anim.white(0.9f));
	}

	public static boolean keyPressed(AbstractContainerScreen<?> screen, @Nullable Slot hovered, int key) {
		if (Modules.ITEM_LOCK.enabled() && key == Modules.LOCK_KEY.get() && hovered != null && hovered.hasItem()) {
			Modules.LOCKED_ITEMS.toggle(hovered.getItem().getItem());
			return true;
		}
		if (Modules.SORT.enabled() && key == Modules.SORT_KEY.get()) {
			sort(screen, hovered);
			return true;
		}
		return false;
	}

	// ---- sorting ----

	private static boolean sortable(AbstractContainerScreen<?> screen) {
		return Modules.SORT.enabled() && !(screen instanceof CreativeModeInventoryScreen);
	}

	/** The small button over the container's top right corner; drawn relative to the container. */
	public static void drawButton(GuiGraphicsExtractor g, AbstractContainerScreen<?> screen, int mx, int my) {
		if (!sortable(screen)) return;
		ContainerAccess c = (ContainerAccess) screen;
		int x = c.nyx$width() - BUTTON, y = -BUTTON - 3;
		float hv = HOVER.to(overButton(screen, mx, my) ? 1f : 0f).get();
		Glass.fill(g, x, y, BUTTON, BUTTON, 4, Anim.alpha(0.72f) << 24 | 0x0B0B0E);
		Glass.stroke(g, x, y, BUTTON, BUTTON, 4, Anim.white(0.16f + 0.3f * hv));
		Text.icon(g, SORT, 7, x + BUTTON / 2f, y + BUTTON / 2f, Anim.white(sorting != null ? 1f : 0.6f + 0.4f * hv));
	}

	public static boolean overButton(AbstractContainerScreen<?> screen, double mx, double my) {
		ContainerAccess c = (ContainerAccess) screen;
		return sortable(screen) && Ui.inside((float) mx, (float) my, c.nyx$left() + c.nyx$width() - BUTTON, c.nyx$top() - BUTTON - 3, BUTTON, BUTTON);
	}

	/** Sorts what is under the mouse; else the open container, else your inventory. */
	public static void sort(AbstractContainerScreen<?> screen, @Nullable Slot hovered) {
		AbstractContainerMenu menu = screen.getMenu();
		if (!sortable(screen) || !menu.getCarried().isEmpty()) return;
		List<Slot> own = new ArrayList<>(), other = new ArrayList<>();
		Container chest = null;
		for (Slot s : menu.slots) {
			if (s.container instanceof Inventory) {
				if (s.getContainerSlot() >= 9 && s.getContainerSlot() < 36) own.add(s);
			} else if (!(s.container instanceof CraftingContainer) && (chest == null || chest == s.container)) {
				chest = s.container;
				other.add(s);
			}
		}
		// Furnaces, anvils and such have few slots, and each has its own job.
		boolean hasChest = other.size() >= 9;
		boolean useChest = hasChest && (hovered == null || !(hovered.container instanceof Inventory));
		slots = new ArrayList<>(useChest ? other : own);
		// A click with or on a bundle puts things into it, so bundles stay where they are.
		slots.removeIf(s -> s.getItem().has(DataComponents.BUNDLE_CONTENTS));
		sorting = menu;
		steps = 0;
	}

	public static void tick() {
		if (sorting == null) return;
		for (int i = 0; i < Math.round(Modules.SORT_SPEED.get()); i++) {
			if (!step()) {
				sorting = null;
				return;
			}
		}
	}

	/** Moves one stack; false when done or when something else got in the way. */
	private static boolean step() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.player.containerMenu != sorting || !sorting.getCarried().isEmpty() || ++steps > 300) return false;
		// Half-full stacks come together first.
		for (int j = slots.size() - 1; j > 0; j--) {
			ItemStack b = slots.get(j).getItem();
			if (b.isEmpty() || b.getCount() >= b.getMaxStackSize()) continue;
			for (int i = 0; i < j; i++) {
				ItemStack a = slots.get(i).getItem();
				if (a.getCount() >= a.getMaxStackSize() || !ItemStack.isSameItemSameComponents(a, b)) continue;
				move(j, i);
				return true;
			}
		}
		List<ItemStack> want = slots.stream().map(Slot::getItem).sorted(ORDER).toList();
		for (int i = 0; i < slots.size(); i++) {
			if (ItemStack.matches(slots.get(i).getItem(), want.get(i))) continue;
			for (int j = i + 1; j < slots.size(); j++) {
				if (!ItemStack.matches(slots.get(j).getItem(), want.get(i))) continue;
				move(j, i);
				return true;
			}
		}
		return false;
	}

	/** Picks up the stack at from, puts it on to, and brings back what was there. */
	private static void move(int from, int to) {
		Minecraft mc = Minecraft.getInstance();
		click(from);
		click(to);
		if (!mc.player.containerMenu.getCarried().isEmpty()) click(from);
	}

	private static void click(int i) {
		Minecraft mc = Minecraft.getInstance();
		mc.gameMode.handleContainerInput(sorting.containerId, slots.get(i).index, 0, ContainerInput.PICKUP, mc.player);
	}

	// ---- hotbar scroll ----

	/** Turns the column of the held slot: the next row's item comes to your hand. */
	public static boolean scrolled(double dir) {
		Minecraft mc = Minecraft.getInstance();
		if (!Modules.HOTBAR_SCROLL.held() || mc.player == null || dir == 0) return false;
		int held = mc.player.getInventory().getSelectedSlot();
		for (int n = 1; n <= 3; n++) {
			int row = dir > 0 ? n : 4 - n;
			mc.gameMode.handleContainerInput(mc.player.inventoryMenu.containerId, held + 9 * row, held, ContainerInput.SWAP, mc.player);
		}
		return true;
	}
}
