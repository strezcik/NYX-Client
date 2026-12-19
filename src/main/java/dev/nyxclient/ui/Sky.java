package dev.nyxclient.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.nyxclient.Nyx;
import dev.nyxclient.module.Modules;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/** The animated night sky behind every Nyx menu. Its clock never resets, so moving between menus is seamless. */
public final class Sky {
	private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
		.withLocation(Identifier.fromNamespaceAndPath(Nyx.ID, "pipeline/sky"))
		.withVertexShader(Identifier.fromNamespaceAndPath(Nyx.ID, "core/sky"))
		.withFragmentShader(Identifier.fromNamespaceAndPath(Nyx.ID, "core/sky"))
		.withVertexBinding(0, Glass.FORMAT)
		.build());
	private static final long START = System.nanoTime();
	/** Random start so the first shooting star doesn't always fall at the same moment. */
	private static final float SEED = (float) (Math.random() * 14);
	private static float mouseX = 0.5f, mouseY = 0.5f;

	private Sky() {
	}

	public static void init() {
	}

	public static float seconds() {
		return (System.nanoTime() - START) / 1e9f;
	}

	private static final Identifier OWN = Identifier.fromNamespaceAndPath(Nyx.ID, "own_background");
	private static long ownTime, ownChecked;
	private static int ownW, ownH;

	/** The background the player chose for out-of-game menus. True when it is one to blur. */
	public static boolean background(GuiGraphicsExtractor g) {
		var mc = Minecraft.getInstance();
		String mode = Modules.INTERFACE.background.get();
		int w = g.guiWidth(), h = g.guiHeight();
		if (mode.equals("Panorama")) {
			mc.gameRenderer.panorama().extractRenderState(g, w, h);
			return true;
		}
		if (mode.equals("Black")) {
			g.fill(0, 0, w, h, 0xFF000000);
			return false;
		}
		if (mode.equals("Own image") && ownImage(mc)) {
			float s = Math.max((float) w / ownW, (float) h / ownH);
			Glass.image(g, OWN, (w - ownW * s) / 2f, (h - ownH * s) / 2f, ownW * s, ownH * s, 0, -1);
			g.fill(0, 0, w, h, 0x59000000);
			return false;
		}
		Ui.push(g);
		draw(g, Ui.width(), Ui.height(), 1f);
		g.pose().popMatrix();
		return false;
	}

	/** Loads config/nyxclient/background.png, again whenever the file changes. */
	private static boolean ownImage(Minecraft mc) {
		long now = System.currentTimeMillis();
		if (now - ownChecked < 1000) return ownW > 0;
		ownChecked = now;
		Path file = FabricLoader.getInstance().getConfigDir().resolve(Nyx.ID).resolve("background.png");
		try {
			if (!Files.isRegularFile(file)) return (ownW = 0) > 0;
			long time = Files.getLastModifiedTime(file).toMillis();
			if (time == ownTime) return ownW > 0;
			ownTime = time;
			ownW = 0;
			try (var in = Files.newInputStream(file)) {
				NativeImage image = NativeImage.read(in);
				mc.getTextureManager().register(OWN, new DynamicTexture(() -> "Nyx own background", image));
				ownH = image.getHeight();
				ownW = image.getWidth();
			}
		} catch (IOException e) {
			LogUtils.getLogger().warn("Can't read {}: {}", file, e.toString());
		}
		return ownW > 0;
	}

	/** Fills the screen with the sky, in whatever units the pose is in. */
	public static void draw(GuiGraphicsExtractor g, float w, float h, float alpha) {
		var mc = Minecraft.getInstance();
		var window = mc.getWindow();
		// Ease the mouse so the parallax drifts rather than jumps.
		float tx = (float) (mc.mouseHandler.xpos() / Math.max(1, window.getScreenWidth()));
		float ty = (float) (mc.mouseHandler.ypos() / Math.max(1, window.getScreenHeight()));
		mouseX += (tx - mouseX) * 0.05f;
		mouseY += (ty - mouseY) * 0.05f;
		int color = Anim.alpha(alpha) << 24 | Anim.alpha(mouseX) << 16 | Anim.alpha(mouseY) << 8;
		Matrix3x2f pose = new Matrix3x2f(g.pose());
		ScreenRectangle bounds = new ScreenRectangle(0, 0, (int) Math.ceil(w), (int) Math.ceil(h)).transformMaxBounds(pose);
		g.guiRenderState.addGuiElement(new State(pose, w, h, color, seconds(), w / h, SEED, g.scissorStack.peek(), bounds));
	}

	private record State(
		Matrix3x2fc pose, float w, float h, int color, float time, float aspect, float seed,
		@Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds
	) implements GuiElementRenderState {
		@Override
		public RenderPipeline pipeline() {
			return PIPELINE;
		}

		@Override
		public TextureSetup textureSetup() {
			return TextureSetup.noTexture();
		}

		@Override
		public void buildVertices(VertexConsumer out) {
			vertex(out, 0, 0, 0, 0);
			vertex(out, 0, h, 0, 1);
			vertex(out, w, h, 1, 1);
			vertex(out, w, 0, 1, 0);
		}

		private void vertex(VertexConsumer out, float x, float y, float u, float v) {
			out.addVertexWith2DPose(pose, x, y).setColor(color).setUv(u, v).setUv3(time, aspect).setLineWidth(seed);
		}
	}
}
