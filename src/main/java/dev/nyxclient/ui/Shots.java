package dev.nyxclient.ui;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.logging.LogUtils;
import dev.nyxclient.module.Modules;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.slf4j.Logger;

/** Screenshot Tools: larger than the window, without the HUD, straight to the clipboard. */
public final class Shots {
	private static final Logger LOG = LogUtils.getLogger();
	/** No graphics card has to go further than this, and more would not fit into memory next to the game. */
	private static final int LONGEST = 16384, MOST = 7680 * 4320;

	private Shots() {
	}

	/** How many times larger, as far as that is possible. */
	public static int times(int want, int w, int h) {
		int n = want;
		while (n > 1 && ((long) w * n * h * n > MOST || Math.max(w, h) * n > LONGEST)) n--;
		return n;
	}

	/** True when the picture was taken here. */
	public static boolean take(Minecraft mc) {
		if (!Modules.SHOTS.enabled()) return false;
		RenderTarget target = mc.gameRenderer.mainRenderTarget();
		boolean world = mc.level != null && mc.player != null && mc.gui.overlay() == null;
		int w = target.width, h = target.height, n = world ? times(switch (Modules.SHOT_SIZE.get()) {
			case "2x" -> 2;
			case "4x" -> 4;
			default -> 1;
		}, w, h) : 1;
		boolean hide = world && Modules.SHOT_HIDE.get() && !mc.gui.hud.isHidden() && mc.gui.screen() == null;
		if (n == 1 && !hide) {
			save(mc, target);
			return true;
		}
		// The same moment once more, drawn the way it is wanted.
		var window = mc.getWindow();
		int scale = window.getGuiScale();
		if (hide) mc.gui.hud.toggle();
		try {
			size(mc, w * n, h * n, scale * n);
			DeltaTracker delta = mc.getDeltaTracker();
			try (var gizmos = mc.levelExtractor.collectPerFrameMainThreadGizmos()) {
				mc.gameRenderer.update(delta);
				mc.gameRenderer.extract(delta, true);
			}
			try (var gizmos = mc.levelRenderer.collectPerFrameRenderThreadGizmos()) {
				mc.gameRenderer.render();
			}
			save(mc, target);
		} finally {
			if (hide) mc.gui.hud.toggle();
			size(mc, w, h, scale);
		}
		return true;
	}

	private static void size(Minecraft mc, int w, int h, int scale) {
		RenderTarget target = mc.gameRenderer.mainRenderTarget();
		if (target.width == w && target.height == h) return;
		mc.getWindow().setWidth(w);
		mc.getWindow().setHeight(h);
		mc.getWindow().setGuiScale(scale);
		target.resize(w, h);
	}

	private static void save(Minecraft mc, RenderTarget target) {
		Screenshot.takeScreenshot(target, image -> Util.ioPool().execute(() -> {
			try (image) {
				Path file = free(mc.gameDirectory.toPath().resolve(Screenshot.SCREENSHOT_DIR));
				image.writeToFile(file);
				Component name = Component.literal(file.getFileName().toString()).withStyle(s -> s.applyFormat(ChatFormatting.UNDERLINE).withClickEvent(new ClickEvent.OpenFile(file.toFile().getAbsoluteFile())));
				String size = " " + image.getWidth() + "x" + image.getHeight();
				mc.execute(() -> mc.showDebugChat(Component.translatable("screenshot.success", name).append(size)));
				if (Modules.SHOT_COPY.get()) copy(file, () -> mc.gui.hud.setOverlayMessage(Component.literal(Lang.tr("Copied")), false));
			} catch (Exception e) {
				LOG.warn("Couldn't save the screenshot", e);
				mc.execute(() -> mc.showDebugChat(Component.translatable("screenshot.failure", String.valueOf(e.getMessage()))));
			}
		}));
	}

	private static synchronized Path free(Path folder) throws IOException {
		Files.createDirectories(folder);
		String name = Util.getFilenameFormattedDateTime();
		for (int n = 1; ; n++) {
			Path file = folder.resolve(name + (n == 1 ? "" : "_" + n) + ".png");
			if (!Files.exists(file)) return Files.createFile(file);
		}
	}

	/** Puts the picture on the clipboard, both as an image and as a file, so it pastes anywhere. */
	public static void copy(Path file, Runnable done) {
		Minecraft mc = Minecraft.getInstance();
		if (Util.getPlatform() != Util.OS.WINDOWS) {
			// shortcut: copies only the path outside Windows, add xclip / osascript when someone needs it.
			mc.execute(() -> {
				mc.keyboardHandler.setClipboard(file.toAbsolutePath().toString());
				done.run();
			});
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
				if (code == 0) mc.execute(done);
				else LOG.warn("Copying {} failed with code {}", file, code);
			} catch (Exception e) {
				LOG.warn("Couldn't copy {}", file, e);
			}
		});
	}
}
