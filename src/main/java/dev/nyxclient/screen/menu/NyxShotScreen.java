package dev.nyxclient.screen.menu;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.nyxclient.Nyx;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Every screenshot as a wall of pictures; click one to see it large, copy or delete it. */
public final class NyxShotScreen extends NyxMenu {
	private static final Logger LOG = LogUtils.getLogger();
	private static final char IMAGES = '\ue5c4', FOLDER = '\ue247', COPY = '\ue09e';
	private static final float TOP = 82, GAP = 10;
	private static final int THUMB = 480, LARGE = 1600, KEEP = 60;

	private final Screen parent;
	private @Nullable List<Path> files;
	/** Loaded pictures, oldest use first; null while one is loading or when it can't be read. */
	private final Map<String, @Nullable Pic> pics = new LinkedHashMap<>(16, 0.75f, true);
	private final Anim scroll = new Anim(16f, 0f, Anim.Kind.SCROLL), large = new Anim(14f, 0f, Anim.Kind.OPEN);
	private float maxScroll;
	private @Nullable Path open;
	private boolean openWanted, closed;
	private long confirmAt, copiedAt;
	private static int ids;

	private record Pic(Identifier id, int w, int h) {
	}

	public NyxShotScreen(Screen parent) {
		super(Component.literal("Screenshots"));
		this.parent = parent;
	}

	private Path dir() {
		return minecraft.gameDirectory.toPath().resolve("screenshots");
	}

	@Override
	protected void init() {
		super.init();
		closed = false;
		if (files != null) return;
		Path dir = dir();
		Util.ioPool().execute(() -> {
			List<Path> found = new ArrayList<>();
			if (Files.isDirectory(dir)) {
				try (Stream<Path> s = Files.list(dir)) {
					s.filter(p -> p.getFileName().toString().endsWith(".png")).sorted(Comparator.comparing((Path p) -> p.toFile().lastModified()).reversed()).forEach(found::add);
				} catch (IOException e) {
					LOG.warn("Couldn't list {}", dir, e);
				}
			}
			minecraft.execute(() -> files = found);
		});
	}

	@Override
	public void removed() {
		super.removed();
		closed = true;
		pics.values().forEach(this::release);
		pics.clear();
		files = null;
		open = null;
	}

	private void release(@Nullable Pic p) {
		if (p != null) minecraft.getTextureManager().release(p.id);
	}

	/** The picture at most max pixels wide, or null until it is there. */
	private @Nullable Pic pic(Path file, int max) {
		String key = max + ":" + file.getFileName();
		if (pics.containsKey(key)) return pics.get(key);
		pics.put(key, null);
		Util.ioPool().execute(() -> {
			try (InputStream in = Files.newInputStream(file)) {
				NativeImage full = NativeImage.read(in);
				NativeImage out = full;
				if (full.getWidth() > max) {
					out = new NativeImage(max, Math.max(1, full.getHeight() * max / full.getWidth()), false);
					full.resizeSubRectTo(0, 0, full.getWidth(), full.getHeight(), out);
					full.close();
				}
				NativeImage ready = out;
				minecraft.execute(() -> {
					if (closed) {
						ready.close();
						return;
					}
					Identifier id = Identifier.fromNamespaceAndPath(Nyx.ID, "shot/" + ids++);
					minecraft.getTextureManager().register(id, new DynamicTexture(() -> "Nyx screenshot", ready));
					pics.put(key, new Pic(id, ready.getWidth(), ready.getHeight()));
					// The ones not looked at for longest make room.
					var it = pics.entrySet().iterator();
					while (pics.size() > KEEP && it.hasNext()) {
						var e = it.next();
						if (e.getValue() == null) continue;
						release(e.getValue());
						it.remove();
					}
				});
			} catch (Exception e) {
				LOG.warn("Couldn't read {}", file, e);
			}
		});
		return null;
	}

	@Override
	protected void content(GuiGraphicsExtractor g, float t) {
		float w = Ui.width(), h = Ui.height(), f0 = stagger(0);
		backButton(g, 32, 28, f0, () -> go(() -> parent));
		header(g, "Screenshots", files == null ? "Looking" : files.size() == 1 ? "1 picture" : files.size() + " pictures", 74, 30, f0);
		button(g, "folder", w - 32 - 120, 30, 120, 30, FOLDER, "Open folder", false, f0, () -> {
			dir().toFile().mkdirs();
			Blaze3D.openPath(dir());
		});
		if (files == null) return;
		if (files.isEmpty()) {
			emptyState(g, w / 2f, h / 2f - 20, IMAGES, "No screenshots yet", "Press F2 in game to take one.", stagger(1));
			return;
		}
		float gw = Math.min(900, w - 80), x0 = w / 2f - gw / 2f, bottom = h - 24;
		int cols = Math.max(2, Math.round(gw / 220));
		float cw = (gw - GAP * (cols - 1)) / cols, ch = cw * 9 / 16f;
		float contentH = (files.size() + cols - 1) / cols * (ch + GAP);
		maxScroll = Math.max(0, contentH - (bottom - TOP));
		if (scroll.target() > maxScroll) scroll.to(maxScroll);
		float sc = scroll.get();
		g.enableScissor(Math.round(x0 - 4), Math.round(TOP - 4), Math.round(x0 + gw + 14), Math.round(bottom));
		for (int i = 0; i < files.size(); i++) {
			Path file = files.get(i);
			float x = x0 + i % cols * (cw + GAP), y = TOP + i / cols * (ch + GAP) - sc;
			if (y + ch < TOP - 10 || y > bottom) continue;
			float a = stagger(1 + Math.min(i / cols, 6));
			boolean inside = my >= TOP && my < bottom;
			float hv = anim(file, inside && hover(x, y, cw, ch));
			Pic p = pic(file, THUMB);
			if (p == null) {
				skeleton(g, x, y, cw, ch, 10, a);
			} else {
				Glass.image(g, p.id, x, y, cw, ch, 10, Anim.white(a * (0.86f + 0.14f * hv)));
			}
			Glass.stroke(g, x, y, cw, ch, 10, Anim.white(a * (0.12f + 0.4f * hv)));
			if (inside) hit(x, y, cw, ch, () -> {
				open = file;
				openWanted = true;
				confirmAt = copiedAt = 0;
			});
		}
		if (maxScroll > 0) {
			float track = bottom - TOP - 8, thumb = Math.max(30, track * (bottom - TOP) / contentH);
			Glass.fill(g, x0 + gw + 8, TOP + 4 + (track - thumb) * (sc / maxScroll), 3, thumb, 1.5f, Anim.white(t * 0.2f));
		}
		g.disableScissor();
	}

	@Override
	protected boolean contentInteractive() {
		return !openWanted;
	}

	@Override
	protected void extractOverlay(GuiGraphicsExtractor g) {
		float t = large.to(openWanted ? 1f : 0f).get();
		if (open == null) return;
		if (!openWanted && t < 0.02f) {
			open = null;
			return;
		}
		float w = Ui.width(), h = Ui.height();
		Glass.fill(g, 0, 0, w, h, 0, Anim.alpha(t * 0.8f) << 24);
		hit(0, 0, w, h, () -> openWanted = false);
		Pic small = pic(open, THUMB), p = pic(open, LARGE);
		if (p == null) p = small;
		float ratio = p == null ? 16 / 9f : p.w / (float) p.h;
		float pw = Math.min(w - 80, (h - 130) * ratio) * (0.95f + 0.05f * t), ph = pw / ratio;
		float x = w / 2f - pw / 2f, y = (h - 60) / 2f - ph / 2f;
		if (p == null) skeleton(g, x, y, pw, ph, 12, t);
		else Glass.image(g, p.id, x, y, pw, ph, 12, Anim.white(t));
		Glass.stroke(g, x, y, pw, ph, 12, Anim.white(t * 0.2f));
		hit(x, y, pw, ph, () -> {
		});
		Component name = Type.small(open.getFileName().toString());
		Ui.text(g, name, w / 2f - Ui.textWidth(name) / 2f, y + ph + 8, Anim.white(t * 0.5f));
		boolean confirm = System.currentTimeMillis() - confirmAt < 3000, copied = System.currentTimeMillis() - copiedAt < 2000;
		Path file = open;
		actionBar(g, w / 2f, h - 54, List.of(
			new Action(ICON_ARROW_LEFT, "Newer", files != null && files.indexOf(file) > 0, false, () -> browse(-1)),
			new Action(copied ? ICON_CHECK : COPY, copied ? "Copied" : "Copy", true, true, () -> copy(file)),
			new Action(IMAGES, "Open", true, false, () -> Blaze3D.openPath(file)),
			new Action(confirm ? ICON_CHECK : ICON_TRASH, confirm ? "Delete for good?" : "Delete", true, false, () -> delete(file)),
			new Action(ICON_ARROW_RIGHT, "Older", files != null && files.indexOf(file) < files.size() - 1, false, () -> browse(1))), t);
	}

	private void browse(int by) {
		if (open == null || files == null) return;
		int i = files.indexOf(open) + by;
		if (i < 0 || i >= files.size()) return;
		open = files.get(i);
		confirmAt = copiedAt = 0;
	}

	private void delete(Path file) {
		if (System.currentTimeMillis() - confirmAt >= 3000) {
			confirmAt = System.currentTimeMillis();
			return;
		}
		confirmAt = 0;
		try {
			Files.deleteIfExists(file);
		} catch (IOException e) {
			LOG.warn("Couldn't delete {}", file, e);
			return;
		}
		int i = files.indexOf(file);
		files.remove(file);
		if (files.isEmpty()) openWanted = false;
		else open = files.get(Math.min(i, files.size() - 1));
	}

	/** Puts the picture on the clipboard, both as an image and as a file, so it pastes anywhere. */
	private void copy(Path file) {
		if (Util.getPlatform() != Util.OS.WINDOWS) {
			// shortcut: copies only the path outside Windows, add xclip / osascript when someone needs it.
			minecraft.keyboardHandler.setClipboard(file.toAbsolutePath().toString());
			copiedAt = System.currentTimeMillis();
			return;
		}
		Util.ioPool().execute(() -> {
			try {
				ProcessBuilder b = new ProcessBuilder("powershell", "-NoProfile", "-STA", "-Command",
					"Add-Type -AssemblyName System.Windows.Forms,System.Drawing;"
						+ "$d=New-Object Windows.Forms.DataObject;$i=[Drawing.Image]::FromFile($env:NYX_SHOT);$d.SetImage($i);"
						+ "$f=New-Object Collections.Specialized.StringCollection;[void]$f.Add($env:NYX_SHOT);$d.SetFileDropList($f);"
						+ "[Windows.Forms.Clipboard]::SetDataObject($d,$true)");
				b.environment().put("NYX_SHOT", file.toAbsolutePath().toString());
				int code = b.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor();
				if (code == 0) minecraft.execute(() -> copiedAt = System.currentTimeMillis());
				else LOG.warn("Copying {} failed with code {}", file, code);
			} catch (Exception e) {
				LOG.warn("Couldn't copy {}", file, e);
			}
		});
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (openWanted) browse(scrollY > 0 ? -1 : 1);
		else scroll.to(Math.max(0, Math.min(maxScroll, scroll.target() - (float) scrollY * 60)));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key == InputConstants.KEY_ESCAPE) {
			if (openWanted) openWanted = false;
			else go(() -> parent);
			return true;
		}
		if (openWanted && (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_RIGHT)) {
			browse(key == InputConstants.KEY_LEFT ? -1 : 1);
			return true;
		}
		return super.keyPressed(event);
	}
}
