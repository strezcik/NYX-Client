package dev.nyxclient.module.hud;

import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.CoordSpoof;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;

public final class Coordinates extends LinesHud {
	public final Setting.Toggle showX = add(new Setting.Toggle("x", "Show X", true));
	public final Setting.Toggle showY = add(new Setting.Toggle("y", "Show Y", true));
	public final Setting.Toggle showZ = add(new Setting.Toggle("z", "Show Z", true));
	public final Setting.Toggle facing = add(new Setting.Toggle("facing", "Direction", true));
	public final Setting.Toggle biome = add(new Setting.Toggle("biome", "Biome", true));
	public final Setting.Toggle nether = add(new Setting.Toggle("nether", "Nether / Overworld position", true));

	public Coordinates() {
		super("coordinates", "Coordinates", "Position, direction, biome and the matching Nether spot", 0.008f, 0.13f);
	}

	@Override
	protected List<Line> lines(boolean preview) {
		LocalPlayer p = Minecraft.getInstance().player;
		List<Line> out = new ArrayList<>();
		int x = p == null ? 120 : CoordSpoof.x(p.getBlockX()), y = p == null ? 64 : p.getBlockY(), z = p == null ? -48 : CoordSpoof.z(p.getBlockZ());
		String label = (showX.get() ? "X" : "") + (showY.get() ? "Y" : "") + (showZ.get() ? "Z" : "");
		if (!label.isEmpty()) out.add(new Line(label, join(showX.get() ? x : null, showY.get() ? y : null, showZ.get() ? z : null)));
		if (facing.get()) {
			String s = "North  -Z";
			if (p != null) {
				s = switch (p.getDirection()) {
					case SOUTH -> "South  +Z";
					case EAST -> "East  +X";
					case WEST -> "West  -X";
					default -> "North  -Z";
				};
			}
			out.add(new Line("Facing", s));
		}
		if (biome.get()) {
			String s = p == null ? "Plains" : p.level().getBiome(p.blockPosition()).unwrapKey()
				.map(k -> Component.translatable(Util.makeDescriptionId("biome", k.identifier())).getString()).orElse("Unknown");
			out.add(new Line("Biome", s));
		}
		if (nether.get() && (showX.get() || showZ.get()) && (p == null || p.level().dimension() != Level.END)) {
			boolean inNether = p != null && p.level().dimension() == Level.NETHER;
			out.add(new Line(inNether ? "Overworld" : "Nether", join(
				showX.get() ? inNether ? x * 8 : Math.floorDiv(x, 8) : null, showZ.get() ? inNether ? z * 8 : Math.floorDiv(z, 8) : null)));
		}
		return out;
	}

	private static String join(Integer... parts) {
		return java.util.Arrays.stream(parts).filter(java.util.Objects::nonNull).map(String::valueOf).collect(java.util.stream.Collectors.joining("  "));
	}
}
