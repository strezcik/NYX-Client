package dev.nyxclient.module.impl;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

/** A list kept on this computer; friends are marked on their nametag. */
public final class Friends extends Flag {
	public final Setting.Text names = text("names", "Friends", "", "Names, with commas", 1000);
	private final Setting.Toggle middle = toggle("middle", "Middle click a player to add or remove", true);

	public Friends() {
		super("friends", Category.PLAYER, "Friends", "Marks the people you know", false);
	}

	public boolean is(Entity e) {
		return enabled() && e instanceof Player p && names.list().contains(p.getScoreboardName().toLowerCase(Locale.ROOT));
	}

	/** True when the click was used for the list. */
	public boolean middleClick() {
		Minecraft mc = Minecraft.getInstance();
		if (!enabled() || !middle.get() || !(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player p)) return false;
		String name = p.getScoreboardName();
		List<String> list = new ArrayList<>(names.list());
		boolean gone = list.remove(name.toLowerCase(Locale.ROOT));
		if (!gone) list.add(name);
		names.set(String.join(", ", list));
		mc.gui.hud.setOverlayMessage(Component.literal(Lang.tr(gone ? "%s is no longer a friend" : "%s is now a friend", name)), false);
		return true;
	}
}
