package dev.nyxclient.ui;

import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

/** Small signs on places in the world, one size from any distance; drawn on the HUD, so they stay sharp. */
public final class WorldLabels {
	/** Color with its alpha; extra is the quieter part behind the text. */
	public record Label(Vec3 at, String text, String extra, int color) {
	}

	private static final float SIZE = 7, H = 13;
	private static final List<Supplier<List<Label>>> MODULES = new ArrayList<>();

	private WorldLabels() {
	}

	/** Asked every frame. */
	public static void add(Supplier<List<Label>> module) {
		MODULES.add(module);
	}

	public static void draw(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		Vec3 eye = mc.gameRenderer.mainCamera().position();
		List<Label> all = MODULES.stream().flatMap(m -> m.get().stream()).sorted(Comparator.comparingDouble(l -> l.at.distanceToSqr(eye))).toList();
		if (all.isEmpty()) return;
		WorldView.begin();
		// The nearer one wins where two would lie on each other.
		List<float[]> taken = new ArrayList<>();
		for (Label l : all) {
			WorldView.Spot s = WorldView.project(l.at);
			if (s == null) continue;
			float tw = Text.width(Face.MEDIUM, SIZE, l.text, 0), w = 8 + tw + (l.extra.isEmpty() ? 0 : 5 + Text.width(Face.MEDIUM, SIZE, l.extra, 0)), x = s.x() - w / 2, y = s.y() - H;
			if (x + w < 0 || y + H < 0 || x > g.guiWidth() || y > g.guiHeight() || taken.stream().anyMatch(t -> x < t[0] + t[2] && t[0] < x + w && y < t[1] + H && t[1] < y + H)) continue;
			taken.add(new float[] {x, y, w});
			float a = (l.color >>> 24) / 255f;
			g.pose().pushMatrix();
			g.pose().translate(x, y);
			Glass.fill(g, 0, 0, w, H, 4.5f, Anim.alpha(0.62f * a) << 24 | 0x0B0B0E);
			Glass.stroke(g, 0, 0, w, H, 4.5f, Anim.white(0.16f * a));
			Text.draw(g, Face.MEDIUM, SIZE, l.text, 4, 2.3f, l.color, 0);
			if (!l.extra.isEmpty()) Text.draw(g, Face.MEDIUM, SIZE, l.extra, 9 + tw, 2.3f, Anim.white(0.6f * a), 0);
			g.pose().popMatrix();
		}
	}
}
