package dev.nyxclient.module.hud;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.module.Setting;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** How many totems you have left, and how many everyone near you has used. */
public final class Totems extends TextHud {
	private final Setting.Toggle chat = add(new Setting.Toggle("chat", "Say it in chat when others use one", true));
	private final Map<UUID, Integer> pops = new HashMap<>();

	public Totems() {
		super("totems", "Totems", "Totems left, and a count for each player", '\ue158', 0.1f, 0.54f, false);
	}

	public void popped(@Nullable Entity e) {
		if (!enabled() || !(e instanceof Player p)) return;
		int n = pops.merge(p.getUUID(), 1, Integer::sum);
		if (chat.get() && p != Minecraft.getInstance().player) tell(Lang.tr("%s used %s", p.getScoreboardName(), Lang.tr(count(n))));
	}

	private static String count(int n) {
		return n + (n == 1 ? " totem" : " totems");
	}

	private static void tell(String s) {
		if (!dev.nyxclient.ui.StreamGuard.on()) Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal(s));
	}

	@Override
	public void tick() {
		var level = Minecraft.getInstance().level;
		if (level == null) {
			pops.clear();
			return;
		}
		if (pops.isEmpty()) return;
		for (Player p : level.players()) {
			if (!p.isDeadOrDying()) continue;
			Integer n = pops.remove(p.getUUID());
			if (n != null && chat.get() && p != Minecraft.getInstance().player) tell(Lang.tr("%s died after %s", p.getScoreboardName(), Lang.tr(count(n))));
		}
	}

	@Override
	protected @Nullable String text(boolean preview) {
		var p = Minecraft.getInstance().player;
		if (p == null) return preview ? "3 totems" : null;
		int n = p.getInventory().countItem(Items.TOTEM_OF_UNDYING), used = pops.getOrDefault(p.getUUID(), 0);
		if (n == 0 && used == 0 && !preview) return null;
		return count(n) + (used > 0 ? "  |  " + used + " used" : "");
	}
}
