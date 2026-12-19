package dev.nyxclient.module.hud;

import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** An item icon with a Nyx durability bar under it, shared by the armor and held item elements. */
final class Items {
	private Items() {
	}

	/** 1 is undamaged; items that can't break count as undamaged. */
	static float left(ItemStack s) {
		return s.isDamageableItem() ? 1f - s.getDamageValue() / (float) s.getMaxDamage() : 1f;
	}

	static void draw(GuiGraphicsExtractor g, ItemStack s, float x, float y) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.item(s, 0, 0);
		g.pose().popMatrix();
		if (!s.isDamageableItem()) return;
		Glass.fill(g, x, y + 18, 16, 2, 1, Anim.white(0.15f));
		Glass.fill(g, x, y + 18, Math.max(2, 16 * left(s)), 2, 1, Anim.white(0.9f));
	}
}
