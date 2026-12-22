package dev.nyxclient.plus;

import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Hitting, placing and using items on your behalf. */
final class Hands {
	private Hands() {
	}

	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	/** Hotbar slot with the first fitting item, the held one first; -1 if there is none. */
	static int hotbar(Predicate<ItemStack> fits) {
		var inv = mc().player.getInventory();
		if (fits.test(inv.getSelectedItem())) return inv.getSelectedSlot();
		for (int i = 0; i < 9; i++) {
			if (fits.test(inv.getItem(i))) return i;
		}
		return -1;
	}

	static int hotbar(Item item) {
		return hotbar(s -> s.is(item));
	}

	/** Does something with another hotbar slot in hand, then goes back. */
	static void with(int slot, Runnable act) {
		var inv = mc().player.getInventory();
		int own = inv.getSelectedSlot();
		inv.setSelectedSlot(slot);
		act.run();
		inv.setSelectedSlot(own);
	}

	static void swing() {
		LocalPlayer p = mc().player;
		p.swing(InteractionHand.MAIN_HAND, p.getMainHandItem().getAttackAnimation(), false);
		p.connection.send(ServerboundPunchPacket.INSTANCE);
	}

	static void hit(Entity e) {
		if (!Plus.CRITICALS.hold(e)) strike(e);
	}

	/** Right now, critical or not. */
	static void strike(Entity e) {
		mc().gameMode.attack(mc().player, e);
		swing();
	}

	static boolean use(Vec3 at, BlockPos pos, Direction face) {
		LocalPlayer p = mc().player;
		boolean ok = mc().gameMode.useItemOn(p, InteractionHand.MAIN_HAND, new BlockHitResult(at, face, pos, false)) instanceof InteractionResult.Success;
		if (ok) p.swing(InteractionHand.MAIN_HAND, p.getMainHandItem().getInteractAnimation(), false);
		return ok;
	}

	static boolean replaceable(BlockPos pos) {
		return mc().level.getBlockState(pos).canBeReplaced();
	}

	/** Free to build in: nothing there and nobody in the way. */
	static boolean free(BlockPos pos, BlockState block) {
		return replaceable(pos) && mc().level.isUnobstructed(block, pos, CollisionContext.empty());
	}

	/** Puts the block from this hotbar slot at pos, against any block next to it. */
	static boolean place(BlockPos pos, int slot, double range, boolean look) {
		if (slot < 0 || !(mc().player.getInventory().getItem(slot).getItem() instanceof BlockItem item) || !free(pos, item.getBlock().defaultBlockState())) return false;
		Vec3 eye = mc().player.getEyePosition();
		for (Direction d : Direction.values()) {
			BlockPos next = pos.relative(d);
			BlockState s = mc().level.getBlockState(next);
			if (s.canBeReplaced() || s.getCollisionShape(mc().level, next).isEmpty()) continue;
			// Chests and the like would open instead, unless you sneak.
			if (s.getMenuProvider(mc().level, next) != null && !mc().player.isShiftKeyDown()) continue;
			Vec3 at = Vec3.atCenterOf(pos).relative(d, 0.5);
			if (at.distanceTo(eye) > range) continue;
			if (look) Aim.at(at);
			boolean[] ok = {false};
			with(slot, () -> ok[0] = use(at, next, d.getOpposite()));
			return ok[0];
		}
		return false;
	}

	/** True while the normal inventory may be clicked: nothing else open, nothing on the mouse. */
	static boolean canClick() {
		LocalPlayer p = mc().player;
		return p.containerMenu == p.inventoryMenu && p.containerMenu.getCarried().isEmpty();
	}

	/** Inventory slot number to the number the open inventory uses for it. */
	static int menuSlot(int slot) {
		return slot < 9 ? 36 + slot : slot;
	}

	static void click(int menuSlot, int button, ContainerInput how) {
		mc().gameMode.handleContainerInput(mc().player.inventoryMenu.containerId, menuSlot, button, how, mc().player);
	}
}
