package dev.nyxclient.module.hud;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.module.HudModule;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The item in your hand: its name, then durability left or how many you carry in total. */
public final class HeldItem extends HudModule {
	public HeldItem() {
		super("held_item", "Held Item", "Durability, or how many you carry in total", 0.65f, 0.87f, false);
	}

	private static ItemStack stack() {
		Player p = Minecraft.getInstance().player;
		return p == null ? ItemStack.EMPTY : p.getMainHandItem();
	}

	private static ItemStack shown() {
		ItemStack s = stack();
		return s.isEmpty() ? new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE) : s;
	}

	private static String name(ItemStack s) {
		return Text.fit(Face.SEMIBOLD, 8f, s.getHoverName().getString(), 110);
	}

	private static String detail(ItemStack s) {
		if (s.isDamageableItem()) return s.getMaxDamage() - s.getDamageValue() + " / " + s.getMaxDamage();
		Player p = Minecraft.getInstance().player;
		if (p == null) return Lang.tr("1 carried");
		Inventory inv = p.getInventory();
		int n = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (ItemStack.isSameItemSameComponents(inv.getItem(i), s)) n += inv.getItem(i).getCount();
		}
		return Lang.tr(n + " carried");
	}

	@Override
	public boolean visible() {
		return !stack().isEmpty();
	}

	@Override
	public float width() {
		ItemStack s = shown();
		return 38 + Math.max(Text.width(Face.SEMIBOLD, 8f, name(s), 0), Text.width(Face.MEDIUM, 7f, detail(s), 0));
	}

	@Override
	public float height() {
		return 28;
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		ItemStack s = shown();
		box(g, width(), 28);
		Items.draw(g, s, 7, 4);
		Text.draw(g, Face.SEMIBOLD, 8f, name(s), 30, 4.5f, Anim.white(0.95f), 0);
		Text.draw(g, Face.MEDIUM, 7f, detail(s), 30, 15, Anim.white(0.6f), 0);
	}
}
