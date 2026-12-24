package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Setting;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;

/** The Fog module. */
public final class Fog {
	private Fog() {
	}

	/** seen: how far chunks are drawn, in blocks. */
	public static void change(FogData fog, FogType in, ClientLevel level, float seen) {
		boolean air = in == FogType.NONE || in == FogType.ATMOSPHERIC, nether = level.dimension() == Level.NETHER;
		Setting.Slider far = air ? nether ? Modules.FOG_NETHER : Modules.FOG_AIR : in == FogType.WATER ? Modules.FOG_WATER : Modules.FOG_LAVA;
		Setting.Slider thick = air ? nether ? Modules.FOG_NETHER_ALPHA : Modules.FOG_AIR_ALPHA : in == FogType.WATER ? Modules.FOG_WATER_ALPHA : Modules.FOG_LAVA_ALPHA;
		float k = far.get();
		// Clear air has its fog far behind the last chunk; coming closer has to start where you can see it.
		float end = k < 1 ? Math.min(fog.environmentalEnd, seen) : fog.environmentalEnd, start = Math.min(fog.environmentalStart, end * 0.6f);
		fog.environmentalStart = k < 1 ? start * k : fog.environmentalStart * k;
		fog.environmentalEnd = end * k;
		if (!air || k < 1) {
			fog.skyEnd *= k;
			fog.cloudEnd *= k;
		}
		if (air && Modules.FOG_COLOR.index() > 0) {
			int c = Palette.argb(Modules.FOG_COLOR, 1);
			fog.color.set((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1);
		}
		// Every shader mixes the fog in by this.
		fog.color.w *= thick.get() / 100;
		if (thick.get() <= 0) fog.environmentalStart = fog.environmentalEnd = fog.renderDistanceStart = fog.renderDistanceEnd = Float.MAX_VALUE;
	}
}
