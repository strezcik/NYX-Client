package dev.nyxclient.screen.menu;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.mixin.PackAccess;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Lang;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Text;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import org.jspecify.annotations.Nullable;

/** Resource packs: the ones in use on top in their order, then folders, then the rest. Applied when you leave. */
public final class NyxPackScreen extends NyxListScreen<NyxPackScreen.Entry> {
	private static final char ICON_FOLDER = '\ue0d7', ICON_OPEN = '\ue247', ICON_EYE = '\ue0ba';

	/** A pack, or a folder when pack is null. */
	static final class Entry {
		final String name;
		@Nullable Pack pack;
		int count;

		private Entry(String name) {
			this.name = name;
		}
	}

	private final PackSelectionScreen vanilla;
	private final PackAccess.Screen access;
	private final List<Pack> used, free;
	private final Map<String, Entry> known = new HashMap<>();
	private @Nullable List<Entry> shown;
	private boolean searching;
	/** The folder that is open; empty at the top. */
	private String folder = "";
	private @Nullable PackPreview preview;
	private boolean closing;
	private final Anim over = new Anim(14f, 0f, Anim.Kind.OPEN);

	public NyxPackScreen(PackSelectionScreen vanilla) {
		super(vanilla.getTitle(), vanilla, "Search packs");
		this.vanilla = vanilla;
		access = (PackAccess.Screen) vanilla;
		var model = access.nyx$model();
		model.findNewPacks();
		used = ((PackAccess.Model) model).nyx$selected();
		free = ((PackAccess.Model) model).nyx$unselected();
	}

	@Override
	public void tick() {
		// Notices files that come and go.
		vanilla.tick();
		shown = null;
	}

	/** The folder a pack lies in, or empty. */
	private static String folder(Pack p) {
		String[] parts = p.getId().split("/", 3);
		return parts.length == 3 && parts[0].equals("file") ? parts[1] : "";
	}

	private static String plain(Component c) {
		String s = ChatFormatting.stripFormatting(c.getString());
		return s == null ? "" : s.replace('\n', ' ').strip();
	}

	private static String title(Pack p) {
		String s = plain(p.getTitle());
		return s.toLowerCase(Locale.ROOT).endsWith(".zip") ? s.substring(0, s.length() - 4) : s;
	}

	private Entry entry(Pack p) {
		Entry e = known.computeIfAbsent(p.getId(), k -> new Entry(title(p)));
		e.pack = p;
		return e;
	}

	@Override
	protected List<Entry> entries() {
		boolean search = !this.search.value().isBlank();
		if (shown != null && search == searching) return shown;
		searching = search;
		List<Entry> out = new ArrayList<>();
		if (search || folder.isEmpty()) used.forEach(p -> out.add(entry(p)));
		if (search) free.forEach(p -> out.add(entry(p)));
		else if (folder.isEmpty()) {
			Map<String, Integer> folders = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
			for (List<Pack> l : List.of(used, free)) for (Pack p : l) if (!folder(p).isEmpty()) folders.merge(folder(p), 1, Integer::sum);
			folders.forEach((name, n) -> {
				Entry e = known.computeIfAbsent("folder/" + name, k -> new Entry(name));
				e.count = n;
				out.add(e);
			});
			for (Pack p : free) if (folder(p).isEmpty()) out.add(entry(p));
		} else {
			for (List<Pack> l : List.of(used, free)) for (Pack p : l) if (folder(p).equals(folder)) out.add(entry(p));
			// Its last pack was taken away.
			if (out.isEmpty()) {
				folder = "";
				return entries();
			}
		}
		return shown = out;
	}

	private boolean inUse(Entry e) {
		return e.pack != null && used.contains(e.pack);
	}

	@Override
	protected boolean pinned(Entry e) {
		return folder.isEmpty() && inUse(e);
	}

	/** Only the order of the ones in use means anything. */
	@Override
	protected void move(Entry e, int to) {
		if (!pinned(e) || to >= used.size() || e.pack.isFixedPosition() || used.get(to).isFixedPosition()) return;
		used.remove(e.pack);
		used.add(to, e.pack);
		shown = null;
	}

	@Override
	protected void saveOrder() {
	}

	@Override
	protected String heading() {
		return folder.isEmpty() ? "Resource packs" : folder;
	}

	@Override
	protected String subheading() {
		if (!folder.isEmpty()) return entries().size() == 1 ? "1 pack" : entries().size() + " packs";
		return Lang.tr("%s in use. Changes apply when you go back.", used.size());
	}

	@Override
	protected boolean matches(Entry e, String q) {
		return e.pack != null && (e.name.toLowerCase(Locale.ROOT).contains(q) || plain(e.pack.getDescription()).toLowerCase(Locale.ROOT).contains(q) || folder(e.pack).toLowerCase(Locale.ROOT).contains(q));
	}

	@Override
	protected void card(GuiGraphicsExtractor g, Entry e, float x, float y, float w, float h, float a, float hover, boolean sel) {
		float tx = x + 62, right = x + w - 16;
		boolean on = inUse(e);
		if (e.pack == null) {
			Glass.fill(g, x + 10, y + 10, 40, 40, 10, Anim.white(a * 0.08f));
			Text.icon(g, hover > 0.5f ? ICON_OPEN : ICON_FOLDER, 18, x + 30, y + 30, Anim.white(a * (0.7f + 0.3f * hover)));
			Glass.stroke(g, x + 10, y + 10, 40, 40, 10, Anim.white(a * 0.14f));
			Ui.textClipped(g, Type.BODY.raw(e.name), tx, y + 17, right - tx - 30, Anim.white(a));
			Ui.text(g, Type.small(e.count == 1 ? "1 pack" : e.count + " packs"), tx, y + 33, Anim.white(a * 0.5f));
			Text.icon(g, ICON_CHEVRON_RIGHT, 14, right - 6 + 3 * hover, y + h / 2, Anim.white(a * (0.4f + 0.5f * hover)));
			return;
		}
		Glass.image(g, access.nyx$icon(e.pack), x + 10, y + 10, 40, 40, 10, Anim.white(a));
		Glass.stroke(g, x + 10, y + 10, 40, 40, 10, Anim.white(a * 0.14f));
		boolean can = !on || !e.pack.isRequired();
		if (hover > 0.01f && can) {
			boolean over = Ui.inside(mx, my, x + 10, y + 10, 40, 40);
			float pv = anim(List.of("use", e), over);
			Glass.fill(g, x + 10, y + 10, 40, 40, 10, Anim.alpha(a * 0.55f * hover) << 24);
			Text.icon(g, on ? ICON_X : ICON_PLUS, 16 + 2 * pv, x + 30, y + 30, Anim.white(a * hover * (0.75f + 0.25f * pv)));
		}
		List<String> tags = new ArrayList<>();
		if (on) tags.add(Lang.tr("In use"));
		if (!folder(e.pack).isEmpty() && folder.isEmpty()) tags.add(folder(e.pack));
		if (!e.pack.getCompatibility().isCompatible()) tags.add(Lang.tr("Other version"));
		float tagX = right;
		for (String tag : tags.reversed()) {
			Component tc = Type.SMALL.raw(Text.fit(dev.nyxclient.ui.text.Face.MEDIUM, 8, tag, 110));
			float tw = Ui.textWidth(tc) + 14;
			tagX -= tw;
			Glass.fill(g, tagX, y + 12, tw, 15, 7.5f, Anim.white(a * 0.07f));
			Glass.stroke(g, tagX, y + 12, tw, 15, 7.5f, Anim.white(a * 0.14f));
			Ui.text(g, tc, tagX + 7, y + 15, Anim.white(a * 0.75f));
			tagX -= 5;
		}
		Ui.textClipped(g, Type.BODY.raw(e.name), tx, y + 15, tagX - tx - 10, Anim.white(a));
		Ui.textClipped(g, Type.SMALL.raw(plain(e.pack.getDescription())), tx, y + 33, right - tx, Anim.white(a * 0.55f));
	}

	@Override
	protected List<Action> actions() {
		Entry e = selected;
		if (e != null && e.pack == null) {
			return List.of(new Action(ICON_OPEN, "Open", true, true, () -> activate(e)), files());
		}
		boolean on = e != null && inUse(e);
		return List.of(new Action(on ? ICON_X : ICON_CHECK, on ? "Take out" : "Use", e != null && !(on && e.pack.isRequired()), true, () -> activate(e)),
			new Action(ICON_EYE, "Preview", e != null, false, () -> preview(e.pack)), files());
	}

	private Action files() {
		Path dir = access.nyx$folder();
		return new Action(ICON_FOLDER, "Open folder", true, false, () -> Blaze3D.openPath(folder.isEmpty() ? dir : dir.resolve(folder)));
	}

	@Override
	protected void activate(@Nullable Entry e) {
		if (e == null) return;
		if (e.pack == null) {
			folder = e.name;
			selected = null;
		} else if (!inUse(e)) {
			free.remove(e.pack);
			e.pack.getDefaultPosition().insert(used, e.pack, Pack::selectionConfig, true);
		} else if (!e.pack.isRequired()) {
			used.remove(e.pack);
			free.addFirst(e.pack);
		}
		shown = null;
	}

	@Override
	protected void back() {
		if (!folder.isEmpty() && search.value().isBlank()) {
			folder = "";
			shown = null;
			selected = null;
			return;
		}
		goThen(vanilla::onClose);
	}

	@Override
	protected void empty(GuiGraphicsExtractor g, float cx, float cy, float t) {
		emptyState(g, cx, cy, ICON_FOLDER, "No packs yet", "Drop one onto this window.", t);
	}

	@Override
	public void onFilesDrop(List<Path> files) {
		vanilla.onFilesDrop(files);
	}

	// ---- preview ----

	private void preview(Pack p) {
		if (preview != null) preview.close();
		preview = new PackPreview(p);
		closing = false;
		over.snap(0f);
	}

	@Override
	protected boolean contentInteractive() {
		return preview == null;
	}

	@Override
	protected void extractOverlay(GuiGraphicsExtractor g) {
		if (preview == null) return;
		if (closing && over.get() < 0.02f) {
			preview.close();
			preview = null;
			closing = false;
			return;
		}
		float t = over.to(closing ? 0f : 1f).get(), sw = Ui.width(), sh = Ui.height(), w = 372, h = 262, x = (sw - w) / 2, y = (sh - h) / 2 + (1 - t) * 10;
		g.fill(0, 0, (int) Math.ceil(sw), (int) Math.ceil(sh), Anim.alpha(t * 0.6f) << 24);
		if (!closing) {
			hit(0, 0, sw, sh, () -> closing = true);
			hit(x, y, w, h, () -> {
			});
		}
		Glass.fill(g, x, y, w, h, 18, Anim.alpha(t * 0.96f) << 24 | 0x0C0C0F);
		Glass.stroke(g, x, y, w, h, 18, Anim.white(t * 0.18f));
		Pack p = preview.pack;
		Glass.image(g, access.nyx$icon(p), x + 18, y + 18, 34, 34, 8, Anim.white(t));
		Ui.textClipped(g, Type.BODY.raw(title(p)), x + 62, y + 21, w - 80, Anim.white(t));
		Ui.textClipped(g, Type.SMALL.raw(plain(p.getDescription())), x + 62, y + 37, w - 80, Anim.white(t * 0.55f));
		var sprites = preview.sprites();
		int blocks = PackPreview.BLOCKS.size(), all = blocks + PackPreview.ITEMS.size();
		float cell = 42, x0 = x + (w - cell * blocks) / 2;
		for (int i = 0; i < all; i++) {
			float cx = x0 + i % blocks * cell, cy = y + 66 + i / blocks * cell;
			if (sprites == null) {
				skeleton(g, cx + 3, cy + 3, 36, 36, 7, t);
				continue;
			}
			Glass.fill(g, cx + 2, cy + 2, 38, 38, 7, Anim.white(t * 0.05f));
			sprite(g, sprites.get(i), cx + 5, cy + 5, 32, 32, t);
		}
		boolean own = true;
		if (sprites != null) {
			// The hotbar is 182 x 22.
			sprite(g, sprites.get(all), x + (w - 218.4f) / 2, y + 160, 218.4f, 26.4f, t);
			own = sprites.stream().allMatch(s -> s == null || s.own());
		}
		if (!own) {
			Component note = Type.small("Faded: the pack leaves it as it is now");
			Ui.text(g, note, x + (w - Ui.textWidth(note)) / 2, y + 196, Anim.white(t * 0.5f));
		}
		boolean on = used.contains(p);
		if (!on || !p.isRequired()) button(g, "preview:use", x + w / 2 - 124, y + h - 44, 120, 28, on ? ICON_X : ICON_CHECK, on ? "Take out" : "Use", true, t, () -> {
			activate(entry(p));
			closing = true;
		});
		button(g, "preview:close", x + w / 2 + 4, y + h - 44, 120, 28, (char) 0, "Close", false, t, () -> closing = true);
	}

	private static void sprite(GuiGraphicsExtractor g, PackPreview.@Nullable Sprite s, float x, float y, float w, float h, float t) {
		if (s == null) return;
		g.pose().pushMatrix();
		g.pose().translate(x, y).scale(w / 256f, h / 256f);
		g.blit(RenderPipelines.GUI_TEXTURED, s.texture(), 0, 0, 0, 0, 256, 256, 256, 256, Anim.white(t * (s.own() ? 1 : 0.28f)));
		g.pose().popMatrix();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (preview != null) {
			if (event.key() == InputConstants.KEY_ESCAPE) closing = true;
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return preview != null || super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
		return preview != null || super.charTyped(event);
	}

	@Override
	public void removed() {
		super.removed();
		if (preview != null) preview.close();
		preview = null;
		closing = false;
	}
}
