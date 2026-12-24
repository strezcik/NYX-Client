package dev.nyxclient.ui;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.nyxclient.Nyx;
import dev.nyxclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

/** Rounded glass shapes drawn through Minecraft's own renderer, so they work on OpenGL and Vulkan. */
public final class Glass {
	/** Margin around each shape's quad so the anti-aliased edge is never clipped. */
	private static final float PAD = 2f;

	public static final VertexFormat FORMAT = VertexFormat.builder(0)
		.addAttribute("Position", GpuFormat.RGB32_FLOAT)
		.addAttribute("Color", GpuFormat.RGBA8_UNORM)
		.addAttribute("UV0", GpuFormat.RG32_FLOAT)
		.addAttribute("UV3", GpuFormat.RG32_FLOAT)
		.addAttribute("LineWidth", GpuFormat.R32_FLOAT)
		.build();

	private static final RenderPipeline FILL = pipeline("fill", "FILL", false);
	private static final RenderPipeline STROKE = pipeline("stroke", "STROKE", false);
	private static final RenderPipeline RING = pipeline("ring", "RING", false);
	private static final RenderPipeline BACKDROP = pipeline("backdrop", "BACKDROP", true);
	private static final RenderPipeline GLOW = pipeline("glow", "GLOW", false);
	private static final RenderPipeline EDGE = pipeline("edge", "EDGE", false);
	private static final RenderPipeline IMAGE = pipeline("image", "IMAGE", true);
	private static final RenderPipeline MAP = pipeline("map", "MAP", true);

	private Glass() {
	}

	/** Forces the pipelines to register before the first resource load. */
	public static void init() {
	}

	private static RenderPipeline pipeline(String name, String define, boolean sampled) {
		Identifier shader = Identifier.fromNamespaceAndPath(Nyx.ID, "core/glass");
		RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
			.withLocation(Identifier.fromNamespaceAndPath(Nyx.ID, "pipeline/glass_" + name))
			.withVertexShader(shader)
			.withFragmentShader(shader)
			.withShaderDefine(define)
			.withVertexBinding(0, FORMAT);
		if (sampled) builder.withBindGroupLayout(BindGroupLayouts.SAMPLER0);
		return RenderPipelines.register(builder.build());
	}

	public static void fill(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, int argb) {
		// Dark panels follow the "Panel darkness" setting; full-screen veils (no corners) don't.
		if (radius > 0 && argb >>> 24 > 90 && (argb & 0xE0E0E0) == 0) {
			argb = Math.round((argb >>> 24) * Modules.INTERFACE.panels.get() / 100f) << 24 | argb & 0xFFFFFF;
		}
		shape(g, FILL, TextureSetup.noTexture(), x, y, w, h, radius, argb, x - PAD, y - PAD, x + w + PAD, y + h + PAD);
	}

	/** A one-pixel edge, brighter along the top. */
	public static void stroke(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, int argb) {
		shape(g, STROKE, TextureSetup.noTexture(), x, y, w, h, radius, argb, x - PAD, y - PAD, x + w + PAD, y + h + PAD);
	}

	/** An even circle line, {@code width} thick and centred on radius r. */
	public static void ring(GuiGraphicsExtractor g, float cx, float cy, float r, float width, int argb) {
		float o = r + width / 2;
		add(g, RING, TextureSetup.noTexture(), cx - o, cy - o, o * 2, o * 2, width, argb, cx - o - PAD, cy - o - PAD, cx + o + PAD, cy + o + PAD);
	}

	/** A texture stretched over a rounded shape, sampled smoothly (never pixelated); argb tints it. */
	public static void image(GuiGraphicsExtractor g, Identifier texture, float x, float y, float w, float h, float radius, int argb) {
		var view = Minecraft.getInstance().getTextureManager().getTexture(texture).getTextureView();
		TextureSetup setup = TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
		shape(g, IMAGE, setup, x, y, w, h, radius, argb, x - PAD, y - PAD, x + w + PAD, y + h + PAD);
	}

	/** Part of a 128 x 128 block map: moved by dx, dz blocks (up to 4) from its middle and showing {@code blocks} across. */
	public static void map(GuiGraphicsExtractor g, Identifier texture, float x, float y, float size, float radius, float dx, float dz, float blocks, float alpha) {
		var view = Minecraft.getInstance().getTextureManager().getTexture(texture).getTextureView();
		TextureSetup setup = TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
		int argb = Anim.alpha(alpha) << 24 | Anim.alpha((dx + 4) / 8f) << 16 | Anim.alpha((dz + 4) / 8f) << 8 | Anim.alpha(blocks / 128f);
		shape(g, MAP, setup, x, y, size, size, radius, argb, x - PAD, y - PAD, x + size + PAD, y + size + PAD);
	}

	/** A soft shadow or glow that fades out over {@code soft} units around the shape. */
	public static void glow(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, float soft, int argb) {
		if (Modules.POTATO.enabled() && Modules.POTATO_MENUS.get()) return;
		float s = Math.max(1, Math.round(soft));
		float r = Math.min(radius, Math.min(w, h) / 2f);
		// Bypasses shape(): its radius clamp would wreck the packed softness.
		add(g, GLOW, TextureSetup.noTexture(), x, y, w, h, r + s * 1024f, argb, x - s, y - s, x + w + s, y + h + s);
	}

	/** Color along the edge of the whole screen, fading out over {@code soft} units towards the middle. */
	public static void edge(GuiGraphicsExtractor g, float w, float h, float soft, int argb) {
		add(g, EDGE, TextureSetup.noTexture(), 0, 0, w, h, Math.min(soft, Math.min(w, h) / 2), argb, 0, 0, w, h);
	}

	/**
	 * Covers the whole screen with the sharp frame, leaving the blurred frame showing inside the
	 * given shape. screenW/screenH are the screen size in the current pose's units. sharpInside 1 hides the blur, 0 shows it fully; animate it for a blur fade-in.
	 */
	public static void backdrop(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, float sharpInside, float screenW, float screenH) {
		int argb = Anim.alpha(sharpInside) << 24 | 0xFFFFFF;
		shape(g, BACKDROP, Backdrop.request(), x, y, w, h, radius, argb, 0, 0, screenW, screenH);
	}

	private static void shape(
		GuiGraphicsExtractor g, RenderPipeline pipeline, TextureSetup textures,
		float x, float y, float w, float h, float radius, int argb,
		float qx0, float qy0, float qx1, float qy1
	) {
		float round = Math.min(w, h) / 2f;
		// Pills and circles stay round; every other corner follows the "Corner roundness" setting.
		float r = radius >= round ? round : Math.min(radius * Modules.INTERFACE.corners.get() / 100f, round);
		add(g, pipeline, textures, x, y, w, h, r, argb, qx0, qy0, qx1, qy1);
	}

	private static void add(
		GuiGraphicsExtractor g, RenderPipeline pipeline, TextureSetup textures,
		float x, float y, float w, float h, float r, int argb,
		float qx0, float qy0, float qx1, float qy1
	) {
		Matrix3x2f pose = new Matrix3x2f(g.pose());
		@Nullable ScreenRectangle scissor = g.scissorStack.peek();
		int bx = (int) Math.floor(qx0), by = (int) Math.floor(qy0);
		ScreenRectangle bounds = new ScreenRectangle(bx, by, (int) Math.ceil(qx1) - bx, (int) Math.ceil(qy1) - by).transformMaxBounds(pose);
		if (scissor != null) bounds = scissor.intersection(bounds);
		g.guiRenderState.addGuiElement(new RoundRectState(
			pipeline, textures, pose, qx0, qy0, qx1, qy1,
			x + w / 2f, y + h / 2f, w / 2f, h / 2f, r, argb, scissor, bounds));
	}
}
