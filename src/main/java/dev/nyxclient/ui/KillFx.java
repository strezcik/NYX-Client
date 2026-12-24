package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/** Light where somebody died. */
public final class KillFx {
	private static final int SPARKS = 56;
	private static final long YOURS = 10_000;

	private record Death(Vec3 at, float high, float wide, long start) {
	}

	private static final List<Death> DEATHS = new ArrayList<>();
	private static final Map<Entity, Long> HIT = new WeakHashMap<>();

	private KillFx() {
	}

	/** You hit it, so it counts as yours for a while. */
	public static void hit(Entity e) {
		HIT.put(e, System.currentTimeMillis());
	}

	public static void died(Entity e) {
		if (!Modules.KILL_FX.enabled() || !(e instanceof LivingEntity) || e == Minecraft.getInstance().player) return;
		if (Modules.KILL_WHO.get().equals("Players") && !(e instanceof Player)) return;
		if (Modules.KILL_OWN.get() && System.currentTimeMillis() - HIT.getOrDefault(e, 0L) > YOURS) return;
		DEATHS.add(new Death(e.position(), e.getBbHeight(), e.getBbWidth(), System.nanoTime()));
		if (DEATHS.size() > 24) DEATHS.removeFirst();
	}

	static void clear() {
		DEATHS.clear();
	}

	static int count() {
		return DEATHS.size();
	}

	static void submit(Minecraft mc, SubmitNodeStorage nodes, Vec3 camera) {
		if (DEATHS.isEmpty()) return;
		long now = System.nanoTime();
		float last = Modules.KILL_TIME.get();
		DEATHS.removeIf(d -> (now - d.start) / 1e9f > last);
		if (DEATHS.isEmpty()) return;
		String style = Modules.KILL_STYLE.get();
		int rgb = Palette.argb(Modules.KILL_COLOR, 1) & 0xFFFFFF;
		float size = Modules.KILL_SIZE.get();
		if (style.equals("Burst") || style.equals("Rise")) WorldFx.add(nodes, WorldFx.MOTE, v -> {
			var cam = mc.gameRenderer.mainCamera();
			Vector3fc left = cam.leftVector(), up = cam.upVector();
			boolean rise = style.equals("Rise");
			for (Death d : DEATHS) {
				float sec = (now - d.start) / 1e9f, t = Anim.clamp01(sec / last);
				Vec3 mid = d.at.subtract(camera);
				if (!rise) {
					// A short flash first.
					float flash = Anim.clamp01(1 - sec / 0.28f);
					spark(v, left, up, mid.x, mid.y + d.high / 2, mid.z, size * (0.9f + 1.6f * (1 - flash)), Anim.alpha(flash * flash * 0.8f) << 24 | rgb, 2.6f);
				}
				for (int i = 0; i < SPARKS; i++) {
					float a = WorldFx.hash(i, 11), b = WorldFx.hash(i, 12), c = WorldFx.hash(i, 13), e = WorldFx.hash(i, 14);
					double turn = a * Math.PI * 2, x, y, z;
					float show;
					if (rise) {
						double r = d.wide * (0.35 + 0.75 * Math.sqrt(b)) * size, spin = turn + t * (0.8 + c);
						x = Math.cos(spin) * r;
						z = Math.sin(spin) * r;
						y = d.high * c + (1 - Math.pow(1 - t, 2)) * (0.8 + 1.6 * e) * size;
						show = Anim.clamp01(t * 8) * (1 - t) * (1 - t);
					} else {
						// Shot out in every direction, slowed by the air and pulled down a little.
						double h = 1 - 2 * b, flat = Math.sqrt(1 - h * h), far = (1 - Math.exp(-4.2 * sec)) * (0.7 + 1.5 * c) * size;
						x = Math.cos(turn) * flat * far;
						z = Math.sin(turn) * flat * far;
						y = d.high / 2 + h * far * 0.9 - 0.9 * sec * sec * (0.4 + e);
						show = (1 - t) * (1 - t);
					}
					spark(v, left, up, mid.x + x, mid.y + y, mid.z + z, (0.11f + 0.13f * e) * (0.6f + 0.4f * size) * (1 - 0.5f * t), Anim.alpha(show) << 24 | rgb, 1.5f);
				}
			}
		});
		else {
			boolean pillar = style.equals("Pillar");
			WorldFx.add(nodes, WorldFx.RING, v -> {
				for (Death d : DEATHS) {
					float t = Anim.clamp01((now - d.start) / 1e9f / last), out = 1 - (float) Math.pow(1 - t, 4), radius = size * (pillar ? 0.5f + 0.9f * out : 0.2f + 2.2f * out), thick = 0.13f * size * (1 - 0.6f * t), half = radius + thick * 2.6f;
					int color = Anim.alpha((1 - t) * (1 - t)) << 24 | rgb;
					Vec3 at = d.at.subtract(camera).add(0, 0.03, 0);
					for (int c = 0; c < 4; c++) {
						float cx = c > 1 ? half : -half, cz = c == 1 || c == 2 ? half : -half;
						v.addVertex((float) at.x + cx, (float) at.y, (float) at.z + cz).setColor(color).setUv(cx, cz).setUv3(radius, thick).setLineWidth(pillar ? 0 : 1);
					}
				}
			});
			if (pillar) WorldFx.add(nodes, WorldFx.WALL, v -> {
				for (Death d : DEATHS) {
					float t = Anim.clamp01((now - d.start) / 1e9f / last), out = 1 - (float) Math.pow(1 - t, 3);
					Vec3 at = d.at.subtract(camera);
					for (int layer = 0; layer < 2; layer++) {
						float radius = size * (layer == 0 ? 0.5f : 0.22f) * (1 - 0.7f * t), high = size * (3 + 5 * out);
						int color = Anim.alpha((1 - t) * (layer == 0 ? 0.6f : 1)) << 24 | rgb;
						for (int i = 0; i < 32; i++) {
							for (int c = 0; c < 4; c++) {
								int side = i + (c >> 1), top = c == 1 || c == 2 ? 1 : 0;
								double a = side * Math.PI / 16;
								v.addVertex((float) (at.x + Math.cos(a) * radius), (float) at.y + top * high, (float) (at.z + Math.sin(a) * radius)).setColor(color).setUv(side / 32f, top).setUv3(t * last * 2, 24).setLineWidth(0);
							}
						}
					}
				}
			});
		}
	}

	private static void spark(com.mojang.blaze3d.vertex.VertexConsumer v, Vector3fc left, Vector3fc up, double x, double y, double z, float s, int color, float halo) {
		for (int k = 0; k < 4; k++) {
			float l = k > 1 ? 1 : -1, u = k == 1 || k == 2 ? 1 : -1;
			v.addVertex((float) x + (left.x() * l + up.x() * u) * s, (float) y + (left.y() * l + up.y() * u) * s, (float) z + (left.z() * l + up.z() * u) * s)
				.setColor(color).setUv(l, u).setUv3(0, 0).setLineWidth(halo);
		}
	}
}
