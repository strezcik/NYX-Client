package dev.nyxclient.module.hud;

import dev.nyxclient.module.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Shows up only when health, food or a tool is about to run out. */
public final class Warnings extends TextHud {
	private final Setting.Slider health = add(new Setting.Slider("health", "Health below", 30, 0, 100, 5, "%"));
	private final Setting.Slider food = add(new Setting.Slider("food", "Food below", 35, 0, 100, 5, "%"));
	private final Setting.Slider durability = add(new Setting.Slider("durability", "Durability below", 10, 0, 50, 1, "%"));
	private final Setting.Toggle sound = add(new Setting.Toggle("sound", "Sound", true));
	private String before = "";

	public Warnings() {
		super("warnings", "Warnings", "Low health, food or durability", '\ue193', 0.46f, 0.66f, false);
	}

	@Override
	protected @Nullable String text(boolean preview) {
		String s = now();
		return s != null ? s : preview ? "Low health" : null;
	}

	private @Nullable String now() {
		var p = Minecraft.getInstance().player;
		if (p == null || p.isDeadOrDying() || p.getAbilities().invulnerable) return null;
		StringBuilder b = new StringBuilder();
		if (p.getHealth() / p.getMaxHealth() * 100 < health.get()) b.append("Low health");
		if (p.getFoodData().getFoodLevel() * 5 < food.get()) b.append(b.isEmpty() ? "" : "  |  ").append("Low food");
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			ItemStack s = p.getItemBySlot(slot);
			if (!s.isDamageableItem()) continue;
			int left = s.getMaxDamage() - s.getDamageValue();
			if (left * 100f / s.getMaxDamage() < durability.get()) b.append(b.isEmpty() ? "" : "  |  ").append(s.getHoverName().getString()).append(' ').append(left);
		}
		return b.isEmpty() ? null : b.toString();
	}

	@Override
	public void tick() {
		String s = now();
		// Without the numbers, so a tool counting down rings once.
		String kinds = s == null ? "" : s.replaceAll("\\d", "");
		if (sound.get() && kinds.length() > before.length()) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 0.7f));
		}
		before = kinds;
	}
}
