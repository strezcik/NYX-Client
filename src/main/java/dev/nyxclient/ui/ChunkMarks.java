package dev.nyxclient.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Chunks marked by a module: a flat sheet with round corners, and small pictures above it that say why. */
public final class ChunkMarks {
	public record Mark(ChunkPos chunk, double y, List<ItemStack> icons) {
		Vec3 top() {
			return new Vec3(chunk.getMinBlockX() + 8, y + 2, chunk.getMinBlockZ() + 8);
		}
	}

	/** What one module marks; fill from 0 to 1. */
	public record Group(List<Mark> marks, int rgb, float fill, boolean walls) {
		public static final Group NONE = new Group(List.of(), 0, 0, false);
	}

	private static final class Shown {
		final long since = System.nanoTime();
		long looked;
		boolean seen;
	}

	private static final int MOST_ICONS = 60;
	private static final List<Supplier<Group>> MODULES = new ArrayList<>();
	private static final Map<ChunkPos, Shown> SHOWN = new HashMap<>();

	private ChunkMarks() {
	}

	/** Asked every frame. */
	public static void add(Supplier<Group> module) {
		MODULES.add(module);
	}

	private static float in(ChunkPos c) {
		float t = Anim.clamp01((System.nanoTime() - SHOWN.computeIfAbsent(c, k -> new Shown()).since) / 3.5e8f);
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	static void submit(SubmitNodeStorage nodes, Vec3 camera) {
		List<Group> groups = MODULES.stream().map(Supplier::get).filter(g -> !g.marks.isEmpty()).toList();
		if (!SHOWN.isEmpty()) {
			Set<ChunkPos> now = groups.stream().flatMap(g -> g.marks.stream()).map(Mark::chunk).collect(Collectors.toSet());
			SHOWN.keySet().retainAll(now);
		}
		for (Group g : groups) WorldFx.add(nodes, g.walls ? WorldFx.PLATE_THROUGH : WorldFx.PLATE, v -> g.marks.forEach(m -> sheet(v, m, g, camera)));
	}

	private static void sheet(VertexConsumer v, Mark m, Group g, Vec3 camera) {
		float in = in(m.chunk), half = 7.7f * (0.8f + 0.2f * in);
		Vec3 at = m.top().subtract(camera);
		int color = Anim.alpha(in) << 24 | g.rgb & 0xFFFFFF;
		for (int c = 0; c < 4; c++) {
			float x = c > 1 ? half : -half, z = c == 1 || c == 2 ? half : -half;
			v.addVertex((float) at.x + x, (float) at.y - 2, (float) at.z + z).setColor(color).setUv(x, z).setUv3(half, 2.6f).setLineWidth(g.fill);
		}
	}

	/** On the HUD, so the pictures stay sharp and never get too small to make out. */
	public static void icons(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		Vec3 eye = mc.gameRenderer.mainCamera().position();
		boolean begun = false;
		for (Supplier<Group> module : MODULES) {
			Group group = module.get();
			List<Mark> near = group.marks.stream().filter(m -> !m.icons.isEmpty()).sorted(Comparator.comparingDouble((Mark m) -> m.top().distanceToSqr(eye))).limit(MOST_ICONS).toList();
			if (near.isEmpty()) continue;
			if (!begun) WorldView.begin();
			begun = true;
			// Far ones first, near ones over them.
			for (Mark m : near.reversed()) if (group.walls || seen(mc, m, eye)) icon(g, m);
		}
	}

	private static boolean seen(Minecraft mc, Mark m, Vec3 eye) {
		Shown s = SHOWN.computeIfAbsent(m.chunk, k -> new Shown());
		long now = System.nanoTime();
		if (now - s.looked > 100_000_000L) {
			s.looked = now;
			s.seen = mc.level.clip(new ClipContext(eye, m.top(), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.MISS;
		}
		return s.seen;
	}

	private static void icon(GuiGraphicsExtractor g, Mark m) {
		WorldView.Spot s = WorldView.project(m.top());
		if (s == null) return;
		float in = in(m.chunk), k = Math.clamp(s.scale() * 0.1f, 0.8f, 1.5f) * (0.7f + 0.3f * in), w = m.icons.size() * 18 + 6, h = 24;
		g.pose().pushMatrix();
		g.pose().translate(s.x(), s.y());
		g.pose().scale(k, k);
		g.pose().translate(-w / 2, -h);
		Glass.fill(g, 0, 0, w, h, 7, Anim.alpha(0.62f * in) << 24 | 0x0B0B0E);
		Glass.stroke(g, 0, 0, w, h, 7, Anim.white(0.16f * in));
		for (int i = 0; i < m.icons.size(); i++) g.fakeItem(m.icons.get(i), 4 + i * 18, 4);
		g.pose().popMatrix();
	}
}
