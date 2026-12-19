package dev.nyxclient.module.hud;

import dev.nyxclient.Nyx;
import dev.nyxclient.module.HudModule;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/** A small live map. Columns are scanned a few rows per tick and kept, so it costs almost nothing per frame. */
public final class Minimap extends HudModule {
	private static final int N = 128, SIZE = 110, ROWS = 12;
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Nyx.ID, "minimap");
	private final Setting.Slider blocks = add(new Setting.Slider("blocks", "Blocks across", 64, 24, 112, 4, ""));
	private final Setting.Toggle round = add(new Setting.Toggle("round", "Round", true));
	private final Setting.Toggle rotate = add(new Setting.Toggle("rotate", "Turn with you (round only)", true));
	private final Setting.Toggle caves = add(new Setting.Toggle("caves", "Cave view underground", true));
	private final Setting.Toggle grey = add(new Setting.Toggle("grey", "Black and white", false));
	private final Setting.Toggle players = add(new Setting.Toggle("players", "Show players", true));
	private final Setting.Toggle mobs = add(new Setting.Toggle("mobs", "Show mobs", true));

	/** Scanned columns by world position modulo N; at says which column a cell holds. */
	private final int[] color = new int[N * N], height = new int[N * N];
	private final long[] at = new long[N * N];
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
	private @Nullable DynamicTexture texture;
	private @Nullable ClientLevel level;
	private int cx, cz, row;
	private boolean cave;

	public Minimap() {
		super("minimap", "Minimap", "The land around you, with players and mobs", 0.985f, 0.02f, false);
	}

	@Override
	public float width() {
		return SIZE;
	}

	@Override
	public float height() {
		return SIZE;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		if (texture == null) {
			texture = new DynamicTexture("nyx minimap", N, N, true);
			mc.getTextureManager().register(TEXTURE, texture);
		}
		BlockPos p = mc.player.blockPosition();
		boolean under = caves.get() && (mc.level.dimensionType().hasCeiling() || mc.level.getBrightness(LightLayer.SKY, p.above()) == 0);
		if (level != mc.level || under != cave) {
			level = mc.level;
			cave = under;
			java.util.Arrays.fill(at, Long.MIN_VALUE);
		}
		cx = p.getX();
		cz = p.getZ();
		// Columns that just came into view first, then a few rows again to notice changes.
		int budget = 6000;
		for (int z = cz - N / 2; z < cz + N / 2 && budget > 0; z++) {
			for (int x = cx - N / 2; x < cx + N / 2 && budget > 0; x++) {
				if (at[cell(x, z)] != BlockPos.asLong(x, 0, z) && scan(x, z, p.getY())) budget--;
			}
		}
		for (int r = 0; r < ROWS; r++, row = (row + 1) % N) {
			int z = cz - N / 2 + row;
			for (int x = cx - N / 2; x < cx + N / 2; x++) scan(x, z, p.getY());
		}
		var px = texture.getPixels();
		boolean bw = grey.get();
		for (int j = 0; j < N; j++) {
			for (int i = 0; i < N; i++) {
				int x = cx - N / 2 + i, z = cz - N / 2 + j, c = cell(x, z);
				int argb = at[c] == BlockPos.asLong(x, 0, z) ? color[c] : 0;
				if (bw && argb != 0) {
					int l = ((argb >> 16 & 255) * 54 + (argb >> 8 & 255) * 183 + (argb & 255) * 19) >> 8;
					argb = 0xFF000000 | l * 0x010101;
				}
				px.setPixel(i, j, argb);
			}
		}
		texture.upload();
	}

	private static int cell(int x, int z) {
		return (z & N - 1) * N + (x & N - 1);
	}

	/** False if the chunk isn't loaded. */
	private boolean scan(int x, int z, int playerY) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		if (chunk == null) return false;
		int y;
		if (cave) {
			y = playerY + 2;
			pos.set(x, y, z);
			if (chunk.getBlockState(pos).canOcclude()) {
				put(x, z, y, 0xFF17171A);
				return true;
			}
			int low = Math.max(level.getMinY(), playerY - 30);
			while (y > low && chunk.getBlockState(pos.set(x, y, z)).isAir()) y--;
		} else {
			y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
		}
		BlockState state = chunk.getBlockState(pos.set(x, y, z));
		MapColor map = state.getMapColor(level, pos);
		while (map == MapColor.NONE && y > level.getMinY()) {
			state = chunk.getBlockState(pos.set(x, --y, z));
			map = state.getMapColor(level, pos);
		}
		float light;
		if (!state.getFluidState().isEmpty()) {
			int depth = 0;
			while (depth < 12 && !chunk.getBlockState(pos.set(x, y - depth, z)).getFluidState().isEmpty()) depth++;
			light = 1f - depth * 0.035f;
		} else if (cave) {
			light = Math.clamp(1f - (playerY - y) * 0.035f, 0.35f, 1.1f);
		} else {
			// Slopes facing north catch light, like on vanilla's maps.
			int north = cell(x, z - 1);
			int dy = at[north] == BlockPos.asLong(x, 0, z - 1) ? y - height[north] : 0;
			light = dy > 0 ? 1.08f : dy < 0 ? 0.78f : 0.93f;
		}
		put(x, z, y, 0xFF000000 | shade(map.col >> 16 & 255, light) << 16 | shade(map.col >> 8 & 255, light) << 8 | shade(map.col & 255, light));
		return true;
	}

	private void put(int x, int z, int y, int argb) {
		int c = cell(x, z);
		at[c] = BlockPos.asLong(x, 0, z);
		height[c] = y;
		color[c] = argb;
	}

	private static int shade(int v, float light) {
		return Math.min(255, (int) (v * light));
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		Minecraft mc = Minecraft.getInstance();
		float r = round.get() ? SIZE / 2f : 10;
		Glass.glow(g, 0, 0, SIZE, SIZE, r, 10, Anim.alpha(0.35f) << 24);
		Glass.fill(g, 0, 0, SIZE, SIZE, r, Anim.alpha(0.8f) << 24 | 0x0B0B0E);
		if (texture == null || mc.player == null || mc.level == null) return;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		var me = mc.player.getPosition(partial);
		float yaw = mc.player.getViewYRot(partial);
		float turn = round.get() && rotate.get() ? (float) Math.toRadians(180 - yaw) : 0;
		float c = SIZE / 2f;
		g.pose().pushMatrix();
		g.pose().translate(c, c);
		g.pose().pushMatrix();
		g.pose().rotate(turn);
		Glass.map(g, TEXTURE, -c + 2, -c + 2, SIZE - 4, r - 2, Math.clamp((float) (me.x - cx), -4, 4), Math.clamp((float) (me.z - cz), -4, 4), blocks.get(), 1f);
		g.pose().popMatrix();
		float unit = (SIZE - 4) / blocks.get(), sin = Mth.sin(turn), cos = Mth.cos(turn), limit = c - 6;
		for (Entity e : mc.level.entitiesForRendering()) {
			boolean player = e instanceof Player;
			if (e == mc.player || !(e instanceof LivingEntity) || e.isInvisible() || !(player ? players : mobs).get()) continue;
			var ep = e.getPosition(partial);
			float dx = (float) (ep.x - me.x) * unit, dz = (float) (ep.z - me.z) * unit;
			float ex = dx * cos - dz * sin, ey = dx * sin + dz * cos;
			if (round.get() ? ex * ex + ey * ey > limit * limit : Math.abs(ex) > limit || Math.abs(ey) > limit) continue;
			float s = player ? 5 : 3.5f;
			Glass.fill(g, ex - s / 2 - 0.7f, ey - s / 2 - 0.7f, s + 1.4f, s + 1.4f, 9, Anim.alpha(0.85f) << 24);
			Glass.fill(g, ex - s / 2, ey - s / 2, s, s, 9, player ? 0xFFFFFFFF : e instanceof Enemy ? 0xFFFF6B6B : 0xFFB9B9C0);
		}
		// You: an arrow in the middle, pointing up when the map turns with you.
		g.pose().pushMatrix();
		g.pose().rotate((float) Math.toRadians(yaw - 180) + turn);
		Glass.fill(g, -1.4f, -5, 2.8f, 7, 1.4f, 0xFFFFFFFF);
		Glass.fill(g, -2.5f, -2.5f, 5, 5, 2.5f, 0xFFFFFFFF);
		g.pose().popMatrix();
		float nx = Mth.sin(turn) * (c - 8), ny = -Mth.cos(turn) * (c - 8);
		Glass.fill(g, nx - 5, ny - 5, 10, 10, 5, 0xE60B0B0E);
		Text.draw(g, Face.SEMIBOLD, 7, "N", nx - Text.width(Face.SEMIBOLD, 7, "N", 0) / 2f, ny - 4.2f, 0xFFFFFFFF, 0);
		g.pose().popMatrix();
		Glass.stroke(g, 0, 0, SIZE, SIZE, r, Anim.white(0.35f));
	}
}
