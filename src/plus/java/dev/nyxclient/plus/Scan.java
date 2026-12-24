package dev.nyxclient.plus;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.module.Setting;
import dev.nyxclient.module.hud.TextHud;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Server Scan: the anticheat and plugins a server gives away in its list of commands, where Bukkit
 * writes "plugin:command". Nothing is asked of the server, so a server that hides these shows nothing.
 */
public final class Scan extends TextHud {
	private static final Map<String, String> ANTICHEATS = new LinkedHashMap<>();

	static {
		for (String s : new String[] {"FlakeAC:flakeac,fac", "Grim:grimac,grim", "Vulcan:vulcan", "Matrix:matrix,matrixac", "Spartan:spartan", "Polar:polar", "Intave:intave", "Karhu:karhu", "Verus:verus",
			"Themis:themis", "NoCheatPlus:nocheatplus,ncp", "Negativity:negativity", "AntiHaxerman:antihaxerman,ahm", "Kauri:kauri", "Horizon:horizon", "Wither:witherac", "Hawk:hawkanticheat,hawk",
			"AAC:aac,advancedanticheat", "Abyss:abyssac", "Rhea:rheaac", "LightAntiCheat:lightanticheat,lac", "Sparky:sparky", "AntiCheatReloaded:anticheatreloaded,acr", "Godseye:godseye", "Buzz:buzz", "FoxAddition:foxaddition"}) {
			int at = s.indexOf(':');
			for (String marker : s.substring(at + 1).split(",")) ANTICHEATS.put(marker, s.substring(0, at));
		}
	}

	private final Setting.Toggle count = add(new Setting.Toggle("count", "Number of plugins", true));
	private final Setting.Toggle tell = add(new Setting.Toggle("tell", "List them in chat on joining", true));
	private final Setting.Text extra = add(new Setting.Text("extra", "Also look for", "", "Names with commas between", 300));
	private Object seen;
	private int wait;
	private List<String> anticheats = List.of();
	private TreeSet<String> plugins = new TreeSet<>();

	public Scan() {
		super("server_scan", "Server Scan", "The anticheat and plugins a server gives away", '\ue537', 0.008f, 0.47f, false);
	}

	@Override
	protected @Nullable String text(boolean preview) {
		if (Minecraft.getInstance().player == null || preview && seen == null) return preview ? "Grim   24 plugins" : null;
		if (seen == null || !preview && Minecraft.getInstance().hasSingleplayerServer()) return null;
		String s = anticheats.isEmpty() ? "No anticheat seen" : String.join(", ", anticheats);
		return count.get() && !plugins.isEmpty() ? s + "   " + plugins.size() + (plugins.size() == 1 ? " plugin" : " plugins") : s;
	}

	@Override
	public void tick() {
		var connection = Minecraft.getInstance().getConnection();
		if (connection == null) {
			seen = null;
			return;
		}
		// A new list comes after joining, and again when a network moves you to another server.
		var commands = connection.getCommands();
		if (commands == seen) return;
		if (++wait < 20) return;
		wait = 0;
		boolean first = seen == null;
		seen = commands;
		List<String> names = commands.getRoot().getChildren().stream().map(n -> n.getName()).toList();
		TreeSet<String> before = plugins;
		plugins = plugins(names);
		anticheats = anticheats(names, extra.list());
		if (tell.get() && !dev.nyxclient.ui.StreamGuard.on() && !Minecraft.getInstance().hasSingleplayerServer() && (first || !plugins.equals(before))) report();
	}

	@Override
	protected void onDisable() {
		seen = null;
	}

	private void report() {
		var chat = Minecraft.getInstance().gui.hud.getChat();
		chat.addClientSystemMessage(Component.literal("Anticheat: ").withStyle(ChatFormatting.GRAY)
			.append(Component.literal(anticheats.isEmpty() ? Lang.tr("none seen, it may be hidden") : String.join(", ", anticheats)).withStyle(ChatFormatting.WHITE)));
		if (!plugins.isEmpty()) chat.addClientSystemMessage(Component.literal("Plugins (" + plugins.size() + "): ").withStyle(ChatFormatting.GRAY)
			.append(Component.literal(String.join(", ", plugins)).withStyle(ChatFormatting.WHITE)));
	}

	/** Names in front of a colon; Minecraft's and Bukkit's own commands are no plugins. */
	public static TreeSet<String> plugins(Collection<String> commands) {
		TreeSet<String> out = new TreeSet<>();
		for (String c : commands) {
			int colon = c.indexOf(':');
			if (colon > 0) out.add(c.substring(0, colon).toLowerCase(Locale.ROOT));
		}
		out.removeAll(List.of("minecraft", "bukkit", "spigot", "paper"));
		return out;
	}

	public static List<String> anticheats(Collection<String> commands, Collection<String> extra) {
		TreeSet<String> words = plugins(commands), out = new TreeSet<>();
		for (String c : commands) words.add(c.toLowerCase(Locale.ROOT));
		for (String w : words) if (ANTICHEATS.containsKey(w)) out.add(ANTICHEATS.get(w));
		for (String e : extra) if (words.contains(e.toLowerCase(Locale.ROOT))) out.add(e);
		return new ArrayList<>(out);
	}
}
