package dev.nyxclient.module.hud;

import dev.nyxclient.module.HudModule;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** Your inventory without opening it. */
public final class Bag extends HudModule {
	private static final float CELL = 19, PAD = 6;
	private final Setting.Toggle hotbar = add(new Setting.Toggle("hotbar", "Hotbar too", false));
	private final Setting.Toggle wells = add(new Setting.Toggle("wells", "Slot frames", true));
	private final Setting.Toggle empty = add(new Setting.Toggle("empty", "Hide when empty", true));

	public Bag() {
		super("inventory", "Inventory", "What is in your inventory, always in view", 0.992f, 0.985f, false);
	}

	private int rows() {
		return hotbar.get() ? 4 : 3;
	}

	@Override
	public boolean visible() {
		var p = Minecraft.getInstance().player;
		if (p == null) return false;
		if (!empty.get()) return true;
		for (int i = 9; i < 36; i++) {
			if (!p.getInventory().getItem(i).isEmpty()) return true;
		}
		return false;
	}

	@Override
	public float width() {
		return PAD * 2 + CELL * 9 - 1;
	}

	@Override
	public float height() {
		return PAD * 2 + CELL * rows() - 1;
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		box(g, width(), height());
		var p = Minecraft.getInstance().player;
		for (int i = 0; i < rows() * 9; i++) {
			float x = PAD + i % 9 * CELL, y = PAD + i / 9 * CELL;
			if (wells.get()) Glass.fill(g, x, y, CELL - 1, CELL - 1, 4, Anim.white(0.045f));
			ItemStack s = p == null ? ItemStack.EMPTY : p.getInventory().getItem(i < 27 ? i + 9 : i - 27);
			if (s.isEmpty()) continue;
			g.pose().pushMatrix();
			g.pose().translate(x + 1, y + 1);
			g.item(s, 0, 0);
			g.pose().popMatrix();
			if (s.isDamageableItem() && s.isDamaged()) {
				Glass.fill(g, x + 2, y + 15, 14, 1.5f, 0.75f, 0x80000000);
				Glass.fill(g, x + 2, y + 15, Math.max(1.5f, 14 * Items.left(s)), 1.5f, 0.75f, Anim.white(0.95f));
			}
			if (s.getCount() > 1) {
				String n = String.valueOf(s.getCount());
				float w = Text.width(Face.SEMIBOLD, 7, n, 0);
				g.nextStratum();
				Text.draw(g, Face.SEMIBOLD, 7, n, x + CELL - 2 - w + 0.5f, y + 10.5f, 0xB0000000, 0);
				Text.draw(g, Face.SEMIBOLD, 7, n, x + CELL - 2 - w, y + 10, Anim.white(1), 0);
			}
		}
	}
}
