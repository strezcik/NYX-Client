package dev.nyxclient.module.hud;

import dev.nyxclient.module.HudModule;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class Armor extends HudModule {
	private static final float CELL = 22, TEXT = 24;
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	public final Setting.Choice layout = add(new Setting.Choice("layout", "Layout", "Horizontal", List.of("Horizontal", "Vertical")));
	public final Setting.Toggle percent = add(new Setting.Toggle("percent", "Durability percent", true));

	public Armor() {
		super("armor", "Armor", "What you wear and how much durability is left", 0.65f, 0.93f, false);
	}

	private static List<ItemStack> worn() {
		List<ItemStack> out = new ArrayList<>();
		Player p = Minecraft.getInstance().player;
		if (p != null) {
			for (EquipmentSlot s : SLOTS) {
				ItemStack i = p.getItemBySlot(s);
				if (!i.isEmpty()) out.add(i);
			}
		}
		return out;
	}

	private static List<ItemStack> sample() {
		return List.of(new ItemStack(net.minecraft.world.item.Items.DIAMOND_HELMET), new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE),
			new ItemStack(net.minecraft.world.item.Items.DIAMOND_LEGGINGS), new ItemStack(net.minecraft.world.item.Items.DIAMOND_BOOTS));
	}

	private static List<ItemStack> shown() {
		List<ItemStack> w = worn();
		return w.isEmpty() ? sample() : w;
	}

	private boolean vertical() {
		return layout.get().equals("Vertical");
	}

	@Override
	public boolean visible() {
		return !worn().isEmpty();
	}

	@Override
	public float width() {
		return vertical() ? 8 + CELL + (percent.get() ? TEXT : 0) : 8 + CELL * shown().size();
	}

	@Override
	public float height() {
		return vertical() ? 6 + 24 * shown().size() : 28 + (percent.get() ? 8 : 0);
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		box(g, width(), height());
		float x = 7, y = 4;
		for (ItemStack s : shown()) {
			Items.draw(g, s, x, y);
			if (percent.get()) {
				String t = Math.round(Items.left(s) * 100) + "%";
				if (vertical()) Text.draw(g, Face.SEMIBOLD, 7f, t, x + 20, y + 5, Anim.white(0.85f), 0);
				else Text.draw(g, Face.MEDIUM, 6f, t, x + 8 - Text.width(Face.MEDIUM, 6f, t, 0) / 2f, y + 22, Anim.white(0.7f), 0);
			}
			if (vertical()) y += 24;
			else x += CELL;
		}
	}
}
