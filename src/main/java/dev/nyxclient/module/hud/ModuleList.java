package dev.nyxclient.module.hud;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.HudModule;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The names of the modules that are on, longest first. */
public final class ModuleList extends HudModule {
	private static final float ROW = 12, SIZE = 8f, PAD = 5;
	private final Setting.Toggle keyed = add(new Setting.Toggle("keyed", "Only modules with a key", true));
	private final Map<Module, Anim> anims = new HashMap<>();
	private List<Module> sorted = List.of();

	public ModuleList() {
		super("module_list", "Module List", "What is switched on right now", 0.992f, 0.26f, false);
	}

	private float shown(Module m) {
		boolean on = m.category != Category.HUD && m.category != Category.INTERFACE && m.enabled() && (!keyed.get() || m.key() != 0);
		return anims.computeIfAbsent(m, k -> new Anim(12f, 0f, Anim.Kind.HUD)).to(on ? 1f : 0f).get();
	}

	private static float textWidth(Module m) {
		return Text.width(Face.SEMIBOLD, SIZE, Lang.tr(m.name.getString()), 0);
	}

	private List<Module> sorted() {
		if (sorted.isEmpty()) sorted = Modules.all().stream().sorted(Comparator.comparingDouble(m -> -textWidth(m))).toList();
		return sorted;
	}

	@Override
	public float width() {
		float w = 60;
		for (Module m : sorted()) if (shown(m) > 0.01f) w = Math.max(w, textWidth(m) + PAD * 2);
		return w;
	}

	@Override
	public float height() {
		float h = 0;
		for (Module m : sorted()) h += ROW * shown(m);
		return Math.max(ROW, h);
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		float w = width(), y = 0;
		boolean right = x.get() > 0.5f;
		for (Module m : sorted()) {
			float a = shown(m);
			if (a <= 0.01f) continue;
			float tw = textWidth(m) + PAD * 2, slide = (1f - a) * 12f;
			float rx = right ? w - tw + slide : -slide;
			if (background.get()) Glass.fill(g, rx, y, tw, ROW, 0, Anim.alpha(a * 0.5f) << 24 | 0x0B0B0E);
			Glass.fill(g, right ? rx + tw - 1 : rx, y, 1, ROW, 0, Anim.white(a * 0.9f));
			Text.draw(g, Face.SEMIBOLD, SIZE, Lang.tr(m.name.getString()), rx + PAD, y + 1.4f, Anim.white(a * 0.95f), 0);
			y += ROW * a;
		}
	}
}
