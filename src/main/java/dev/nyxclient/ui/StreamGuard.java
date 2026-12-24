package dev.nyxclient.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.mojang.renderpearl.api.device.GpuSurface;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.opengl.GlTexture;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Modules;
import dev.nyxclient.screen.NyxPauseScreen;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.opengl.WGL;
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.windows.GDI32;
import org.lwjgl.system.windows.PIXELFORMATDESCRIPTOR;
import org.lwjgl.system.windows.POINT;
import org.lwjgl.system.windows.User32;

/**
 * Stream Guard: every frame is drawn twice. The game's own window, which streams and recordings see, gets it with all
 * of Nyx switched off. The one with Nyx goes to a second window exactly above it that Windows leaves out of every capture.
 */
public final class StreamGuard {
	/** These protect you on stream, so viewers get them as well. */
	private static final Set<String> KEPT = Set.of("stream_guard", "name_hide", "coordinate_spoofer", "anti_leak");
	/** These change blocks or textures themselves, which both pictures share. */
	private static final Set<String> SHARED = Set.of("xray", "clutter_remover", "debris", "custom_glint", "hit_color");
	private static final int POPUP = 0x80000000, LAYERED = 0x80000, TRANSPARENT = 0x20, TOOL = 0x80, NO_ACTIVATE = 0x08000000;
	private static final int EXCLUDE_FROM_CAPTURE = 0x11;

	/** The picture for viewers is being drawn. */
	private static boolean clean;
	private static boolean drew;
	private static final List<Module> PAUSED = new ArrayList<>();
	private static @Nullable Screen twin;

	private static final long GET_WINDOW = Util.getPlatform() == Util.OS.WINDOWS ? User32.getLibrary().getFunctionAddress("GetWindow") : 0;
	private static long window, dc;
	private static int fbo, x, y, w, h;
	private static boolean visible;
	private static boolean borderless;

	private StreamGuard() {
	}

	/** Chunk threads ask for modules too, at any time: for them nothing changes. */
	public static boolean clean() {
		return clean && RenderSystem.isOnRenderThread();
	}

	public static boolean keeps(String module) {
		return KEPT.contains(module);
	}

	/** Someone else decides now what is on. */
	public static void forget() {
		PAUSED.clear();
	}

	/** Switched off only for as long as the guard is on. */
	public static boolean paused(Module m) {
		return PAUSED.contains(m);
	}

	public static boolean on() {
		return Modules.STREAM_GUARD.enabled();
	}

	public static void tick(Minecraft mc) {
		// In exclusive fullscreen the game has the monitor to itself and the private window stays unseen.
		if (on() ? !borderless || mc.getWindow().isExclusiveFullscreen() : borderless) {
			borderless = on();
			mc.getWindow().setExclusiveFullscreen(!borderless && mc.options.exclusiveFullscreen().get());
		}
		if (!on()) {
			if (PAUSED.isEmpty()) return;
			for (Module m : PAUSED) m.setEnabled(true);
			PAUSED.clear();
			return;
		}
		for (Module m : Modules.all()) {
			if (!m.enabled() || !SHARED.contains(m.id)) continue;
			m.setEnabled(false);
			if (!PAUSED.contains(m)) PAUSED.add(m);
		}
	}

	/** Before the game draws its frame: the same one without Nyx, into the game's window. */
	public static void before(Minecraft mc, GpuSurface surface, boolean advance) {
		drew = false;
		if (!on()) {
			if (window != 0) close();
			twin = null;
			return;
		}
		if (!surface.isAcquired()) return;
		if (window == 0 && !open(mc)) {
			close();
			Modules.STREAM_GUARD.setEnabled(false);
			SystemToast.add(mc.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION, Component.literal("Stream Guard"), Component.literal("Needs Windows 10 or 11 and OpenGL graphics"));
			return;
		}
		var main = mc.gameRenderer.mainRenderTarget();
		var encoder = RenderSystem.getDevice().createCommandEncoder();
		if (mc.gui.overlay() != null) {
			// The loading screen moves on when it is drawn, so it can't be drawn twice.
			encoder.clearColorTexture(main.getColorTexture(), new Vector4f(0, 0, 0, 1));
		} else {
			DeltaTracker delta = mc.getDeltaTracker();
			clean = true;
			try {
				mc.gameRenderer.update(delta);
				try (var gizmos = mc.levelExtractor.collectPerFrameMainThreadGizmos()) {
					mc.gameRenderer.extract(delta, advance);
				}
				try (var gizmos = mc.levelRenderer.collectPerFrameRenderThreadGizmos()) {
					mc.gameRenderer.render();
				}
			} finally {
				clean = false;
			}
		}
		surface.blitFromTexture(encoder, main.getColorTextureView());
		drew = true;
	}

	/** The finished frame with Nyx; true if it went to the private window. */
	public static boolean present(Minecraft mc, GpuTextureView frame) {
		if (!drew) return false;
		place(mc);
		long game = WGL.wglGetCurrentDC(), context = WGL.wglGetCurrentContext(null);
		if (!WGL.wglMakeCurrent(null, dc, context)) {
			WGL.wglMakeCurrent(null, game, context);
			LogUtils.getLogger().warn("Stream Guard: the private window can't be drawn to");
			Modules.STREAM_GUARD.setEnabled(false);
			return true;
		}
		int read = GL33C.glGetInteger(GL33C.GL_READ_FRAMEBUFFER_BINDING), draw = GL33C.glGetInteger(GL33C.GL_DRAW_FRAMEBUFFER_BINDING);
		boolean scissor = GL33C.glIsEnabled(GL33C.GL_SCISSOR_TEST);
		if (scissor) GL33C.glDisable(GL33C.GL_SCISSOR_TEST);
		if (fbo == 0) fbo = GL33C.glGenFramebuffers();
		GL33C.glBindFramebuffer(GL33C.GL_READ_FRAMEBUFFER, fbo);
		GL33C.glFramebufferTexture2D(GL33C.GL_READ_FRAMEBUFFER, GL33C.GL_COLOR_ATTACHMENT0, GL33C.GL_TEXTURE_2D, ((GlTexture) frame.texture()).glId(), 0);
		GL33C.glBindFramebuffer(GL33C.GL_DRAW_FRAMEBUFFER, 0);
		// Straight to the front: recorders hook the swapping of buffers, and this window must never show up there.
		GL33C.glDrawBuffer(GL33C.GL_FRONT);
		int fw = frame.getWidth(0), fh = frame.getHeight(0);
		GL33C.glBlitFramebuffer(0, 0, fw, fh, 0, 0, w, h, GL33C.GL_COLOR_BUFFER_BIT, GL33C.GL_NEAREST);
		GL33C.glFlush();
		GL33C.glDrawBuffer(GL33C.GL_BACK);
		GL33C.glBindFramebuffer(GL33C.GL_READ_FRAMEBUFFER, read);
		GL33C.glBindFramebuffer(GL33C.GL_DRAW_FRAMEBUFFER, draw);
		if (scissor) GL33C.glEnable(GL33C.GL_SCISSOR_TEST);
		WGL.wglMakeCurrent(null, game, context);
		return true;
	}

	/** Nyx's own screens don't exist for viewers: they see the game, its pause menu or its title screen. */
	public static @Nullable Screen screen(@Nullable Screen real) {
		if (!clean() || real == null || !real.getClass().getName().startsWith("dev.nyxclient")) return real;
		Minecraft mc = Minecraft.getInstance();
		Class<? extends Screen> kind = mc.level == null ? TitleScreen.class : real instanceof NyxPauseScreen ? PauseScreen.class : null;
		if (kind == null) return null;
		int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		if (twin == null || twin.getClass() != kind) {
			twin = kind == TitleScreen.class ? new TitleScreen() : new PauseScreen(true);
			twin.init(sw, sh);
		} else if (twin.width != sw || twin.height != sh) {
			twin.resize(sw, sh);
		}
		return twin;
	}

	private static long game(Minecraft mc) {
		return SDLProperties.SDL_GetPointerProperty(SDLVideo.SDL_GetWindowProperties(mc.getWindow().handle()), SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0L);
	}

	private static boolean open(Minecraft mc) {
		if (Util.getPlatform() != Util.OS.WINDOWS || !(mc.gameRenderer.mainRenderTarget().getColorTexture() instanceof GlTexture)) return false;
		long game = game(mc);
		long exclude = User32.getLibrary().getFunctionAddress("SetWindowDisplayAffinity");
		if (game == 0 || exclude == 0) return false;
		window = User32.CreateWindowEx(null, LAYERED | TRANSPARENT | TOOL | NO_ACTIVATE, "STATIC", "", POPUP, 0, 0, 16, 16, game, 0, 0, 0);
		if (window == 0) return false;
		User32.SetLayeredWindowAttributes(null, window, 0, (byte) 255, 2);
		// Without this the window would show viewers everything, so then there is none.
		if (JNI.callPI(window, EXCLUDE_FROM_CAPTURE, exclude) == 0) return false;
		dc = User32.GetDC(window);
		long gameDc = WGL.wglGetCurrentDC();
		try (PIXELFORMATDESCRIPTOR format = PIXELFORMATDESCRIPTOR.calloc()) {
			int same = GDI32.GetPixelFormat(null, gameDc);
			if (dc == 0 || same == 0 || GDI32.DescribePixelFormat(null, gameDc, same, format) == 0 || !GDI32.SetPixelFormat(null, dc, same, format)) return false;
		}
		x = y = w = h = -1;
		visible = false;
		return true;
	}

	private static void place(Minecraft mc) {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			POINT at = POINT.calloc(stack);
			IntBuffer width = stack.mallocInt(1), height = stack.mallocInt(1);
			long game = game(mc);
			SDLVideo.SDL_GetWindowSizeInPixels(mc.getWindow().handle(), width, height);
			int nw = width.get(0), nh = height.get(0);
			User32.ClientToScreen(game, at);
			// Directly above the game, whatever moved in front of what meanwhile.
			long above = JNI.callPP(game, 3, GET_WINDOW);
			if (above != window) User32.SetWindowPos(null, window, above, 0, 0, 0, 0, 0x10 | 0x1 | 0x2 | 0x200);
			if (at.x() != x || at.y() != y || nw != w || nh != h) {
				x = at.x();
				y = at.y();
				w = nw;
				h = nh;
				User32.SetWindowPos(null, window, 0, x, y, w, h, 0x10 | 0x4);
			}
		}
		if (!visible) {
			visible = true;
			User32.ShowWindow(window, 8);
		}
	}

	private static void close() {
		if (window != 0) User32.DestroyWindow(null, window);
		window = dc = 0;
	}
}
