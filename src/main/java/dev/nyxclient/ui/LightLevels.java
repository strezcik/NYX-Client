package dev.nyxclient.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nyxclient.module.Modules;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/** Marks the ground where monsters can appear. Looks at a few slices of the area each tick. */
final class LightLevels {
	private static final int HIGH = 10, STEP = 5;
	/** Lit segments of the digits 0 to 9: top, upper left, upper right, middle, lower left, lower right, bottom. */
	private static final int[] DIGITS = {0b1110111, 0b0100100, 0b1011101, 0b1101101, 0b0101110, 0b1101011, 0b1111011, 0b0100101, 0b1111111, 0b1101111};
	/** By slice of x: x, y, z, block light and sky light of every spot. */
	private static int[][] slices = new int[0][];
	private static ClientLevel level;
	private static int next;

	private LightLevels() {
	}

	static void tick(Minecraft mc) {
		if (!Modules.LIGHT_LEVELS.enabled() || mc.level != level) {
			slices = new int[0][];
			level = mc.level;
			if (!Modules.LIGHT_LEVELS.enabled()) return;
		}
		if (mc.player == null || level == null) return;
		int r = Math.round(Modules.LIGHT_RANGE.get()), side = 2 * r + 1;
		if (slices.length != side) slices = new int[side][0];
		BlockPos at = mc.player.blockPosition();
		// All of it twice a second.
		for (int n = 0; n < (side + STEP * 2 - 1) / (STEP * 2) ; n++) {
			next = (next + 1) % side;
			int x = at.getX() - r + next;
			slices[Math.floorMod(x, side)] = slice(x, at, r);
		}
	}

	private static int[] slice(int x, BlockPos at, int r) {
		int[] out = new int[80];
		int size = 0;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int z = at.getZ() - r; z <= at.getZ() + r; z++) {
			for (int y = at.getY() - HIGH; y <= at.getY() + HIGH; y++) {
				if (level.getBlockState(pos.set(x, y - 1, z)).isAir() || !SpawnPlacementTypes.ON_GROUND.isSpawnPositionOk(level, pos.set(x, y, z), EntityTypes.ZOMBIE)) continue;
				if (size + 5 > out.length) out = Arrays.copyOf(out, out.length * 2);
				out[size++] = x;
				out[size++] = y;
				out[size++] = z;
				out[size++] = level.getBrightness(LightLayer.BLOCK, pos);
				out[size++] = level.getBrightness(LightLayer.SKY, pos);
			}
		}
		return Arrays.copyOf(out, size);
	}

	/** Up to this much light from lamps a monster still appears. */
	private static int dark() {
		var type = level.dimensionType();
		return Math.min(type.monsterSpawnBlockLightLimit(), type.monsterSpawnLightTest().maxInclusive());
	}

	static void submit(Minecraft mc, SubmitNodeStorage nodes, Vec3 camera) {
		if (!Modules.LIGHT_LEVELS.enabled() || slices.length == 0) return;
		int dark = dark(), rgb = Palette.argb(Modules.LIGHT_COLOR, 1) & 0xFFFFFF, r = Math.round(Modules.LIGHT_RANGE.get());
		String style = Modules.LIGHT_STYLE.get();
		boolean all = Modules.LIGHT_ALL.get() && style.equals("Numbers"), night = Modules.LIGHT_NIGHT.get();
		float strength = Modules.LIGHT_ALPHA.get() / 100;
		int turn = Math.floorMod(Math.round(mc.gameRenderer.mainCamera().yRot() / 90), 4);
		WorldFx.add(nodes, WorldFx.PLAIN, v -> {
			for (int[] s : slices) {
				for (int i = 0; i < s.length; i += 5) {
					boolean bad = s[i + 3] <= dark, always = bad && s[i + 4] == 0;
					if (!all && !(always || bad && night)) continue;
					float x = (float) (s[i] - camera.x), y = (float) (s[i + 1] - camera.y + 0.012), z = (float) (s[i + 2] - camera.z);
					// The way they stand on the ground they could only be seen from above.
					if (y > 0) continue;
					float far = (float) Math.sqrt((x + 0.5f) * (x + 0.5f) + (z + 0.5f) * (z + 0.5f)), edge = Anim.clamp01((r - far) / 3);
					if (edge <= 0) continue;
					int color = Anim.alpha(strength * edge * (always ? 1 : bad ? 0.5f : 0.28f)) << 24 | rgb;
					if (style.equals("Squares")) quad(v, x, y, z, 0, 0.12f, 0.12f, 0.88f, 0.88f, color);
					else if (style.equals("Crosses")) cross(v, x, y, z, color);
					else number(v, x, y, z, turn, s[i + 3], color);
				}
			}
		});
	}

	private static void cross(VertexConsumer v, float x, float y, float z, int color) {
		float w = 0.035f;
		for (int way = 0; way < 2; way++) {
			float a = way == 0 ? 0.2f : 0.8f, b = 1 - a;
			at(v, x + a - w, y, z + 0.2f, color);
			at(v, x + a + w, y, z + 0.2f, color);
			at(v, x + b + w, y, z + 0.8f, color);
			at(v, x + b - w, y, z + 0.8f, color);
		}
	}

	private static void number(VertexConsumer v, float x, float y, float z, int turn, int n, int color) {
		if (n < 10) digit(v, x, y, z, turn, 0.36f, n, color);
		else {
			digit(v, x, y, z, turn, 0.18f, n / 10, color);
			digit(v, x, y, z, turn, 0.54f, n % 10, color);
		}
	}

	private static void digit(VertexConsumer v, float x, float y, float z, int turn, float left, int n, int color) {
		float t = 0.055f, w = 0.28f, h = 0.5f, top = 0.25f, mid = top + h / 2 - t / 2, right = left + w;
		int on = DIGITS[n];
		if ((on & 1) != 0) quad(v, x, y, z, turn, left, top, right, top + t, color);
		if ((on & 2) != 0) quad(v, x, y, z, turn, left, top + t, left + t, mid, color);
		if ((on & 4) != 0) quad(v, x, y, z, turn, right - t, top + t, right, mid, color);
		if ((on & 8) != 0) quad(v, x, y, z, turn, left, mid, right, mid + t, color);
		if ((on & 16) != 0) quad(v, x, y, z, turn, left, mid + t, left + t, top + h - t, color);
		if ((on & 32) != 0) quad(v, x, y, z, turn, right - t, mid + t, right, top + h - t, color);
		if ((on & 64) != 0) quad(v, x, y, z, turn, left, top + h - t, right, top + h, color);
	}

	/** Flat in the block, turned in quarters around its middle so numbers can be read from where you stand. */
	private static void quad(VertexConsumer v, float x, float y, float z, int turn, float x0, float z0, float x1, float z1, int color) {
		for (int c = 0; c < 4; c++) {
			float a = (c > 1 ? x1 : x0) - 0.5f, b = (c == 1 || c == 2 ? z1 : z0) - 0.5f, px, pz;
			switch (turn) {
				case 0 -> {
					px = -a;
					pz = -b;
				}
				case 1 -> {
					px = b;
					pz = -a;
				}
				case 2 -> {
					px = a;
					pz = b;
				}
				default -> {
					px = -b;
					pz = a;
				}
			}
			at(v, x + 0.5f + px, y, z + 0.5f + pz, color);
		}
	}

	private static void at(VertexConsumer v, float x, float y, float z, int color) {
		v.addVertex(x, y, z).setColor(color).setUv(0, 0).setUv3(0, 0).setLineWidth(0);
	}
}
