package dev.nyxclient.ui.text;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.nyxclient.Nyx;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.NameHide;
import dev.nyxclient.ui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/**
 * Text drawn from distance fields: edges are worked out per screen pixel, so it stays sharp at
 * any size, any position and while scaling, unlike bitmap glyphs.
 */
public final class Text {
	static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
		.withLocation(Identifier.fromNamespaceAndPath(Nyx.ID, "pipeline/sdf_text"))
		.withVertexShader(Identifier.fromNamespaceAndPath(Nyx.ID, "core/sdf_text"))
		.withFragmentShader(Identifier.fromNamespaceAndPath(Nyx.ID, "core/sdf_text"))
		.withShaderDefine("SPREAD", (float) Face.SPREAD)
		.withShaderDefine("ATLAS", (float) Atlas.SIZE)
		.withVertexBinding(0, Glass.FORMAT)
		.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
		.build());

	/** What a shader that draws letters somewhere else needs. */
	public static final Identifier LETTERS = Atlas.ID;
	public static final float SPREAD = Face.SPREAD, ATLAS = Atlas.SIZE;

	private static final String ELLIPSIS = "…";

	private Text() {
	}

	/** Forces the pipeline to register before the first resource load. */
	public static void init() {
		WorldText.init();
	}

	public static TextureSetup textureSetup() {
		return Atlas.setup();
	}

	/** Bakes the printable ASCII range of every face up front, so menus don't hitch on first open. */
	public static void warmUp() {
		for (Face face : Face.values()) {
			if (face == Face.CHINESE) break;
			for (int c = 32; c < 127; c++) face.glyph(c);
		}
	}

	/** Width of text in units; tracking is extra space per letter, in ems. */
	public static float width(Face face, float size, String text, float tracking) {
		text = NameHide.text(text);
		float pen = 0;
		int prev = -1;
		int last = 0;
		for (int i = 0; i < text.length(); ) {
			int cp = text.codePointAt(i);
			i += Character.charCount(cp);
			Face.Glyph g = face.glyph(cp);
			if (prev >= 0) pen += face.kern(prev, g.index());
			pen += g.advance() + tracking;
			prev = g.index();
			last++;
		}
		return (last > 0 ? pen - tracking : 0) * size;
	}

	/** Cuts text to fit maxWidth, ending in an ellipsis when it had to cut. */
	public static String fit(Face face, float size, String text, float maxWidth) {
		text = NameHide.text(text);
		if (width(face, size, text, 0) <= maxWidth) return text;
		float room = maxWidth - width(face, size, ELLIPSIS, 0);
		int end = text.length();
		while (end > 0 && width(face, size, text.substring(0, end), 0) > room) {
			end = text.offsetByCodePoints(end, -1);
		}
		return text.substring(0, end).stripTrailing() + ELLIPSIS;
	}

	/** Draws one icon glyph centred on (cx, cy) by its drawn shape, not its line box. */
	public static void icon(GuiGraphicsExtractor g, char icon, float size, float cx, float cy, int argb) {
		Face.Glyph gl = Face.ICON.glyph(icon);
		float x = cx - (gl.x0() + gl.x1()) / 2f * size;
		float baseline = cy - (gl.y0() + gl.y1()) / 2f * size;
		draw(g, Face.ICON, size, String.valueOf(icon), x, baseline - Face.ICON.ascent() * size, argb, 0);
	}

	/** Draws text with its line top at y. */
	public static void draw(GuiGraphicsExtractor g, Face face, float size, String text, float x, float y, int argb, float tracking) {
		if ((argb >>> 24) < 3 || text.isEmpty()) return;
		int[] cps = codePoints(NameHide.text(text));
		run(g.guiRenderState, new Matrix3x2f(g.pose()), g.scissorStack.peek(), face, size, cps, 0, cps.length, x,
			Ui.snap(y + face.ascent() * size), argb, tracking * size);
	}

	/** String.codePoints() goes through a stream, which is a lot of garbage for every text in every frame. */
	private static int[] codePoints(String text) {
		int[] out = new int[text.codePointCount(0, text.length())];
		for (int i = 0, n = 0; i < text.length(); n++) {
			out[n] = text.codePointAt(i);
			i += Character.charCount(out[n]);
		}
		return out;
	}

	/**
	 * Submits cps[from, to) on a baseline, starting at pen; extra is added after every glyph.
	 * Returns where the pen ends. The lower-level entry, used for vanilla text too.
	 */
	public static float run(GuiRenderState rs, Matrix3x2fc pose, @Nullable ScreenRectangle scissor, Face face, float size,
		int[] cps, int from, int to, float pen, float baseline, int argb, float extra) {
		float[] quads = new float[(to - from) * 8];
		int n = 0;
		int prev = -1;
		float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
		for (int i = from; i < to; i++) {
			Face.Glyph gl = face.glyph(cps[i]);
			if (prev >= 0) pen += face.kern(prev, gl.index()) * size;
			if (gl.visible()) {
				float x0 = pen + gl.x0() * size, y0 = baseline + gl.y0() * size;
				float x1 = pen + gl.x1() * size, y1 = baseline + gl.y1() * size;
				int o = n * 8;
				quads[o] = x0;
				quads[o + 1] = y0;
				quads[o + 2] = x1;
				quads[o + 3] = y1;
				quads[o + 4] = gl.u0();
				quads[o + 5] = gl.v0();
				quads[o + 6] = gl.u1();
				quads[o + 7] = gl.v1();
				n++;
				minX = Math.min(minX, x0);
				minY = Math.min(minY, y0);
				maxX = Math.max(maxX, x1);
				maxY = Math.max(maxY, y1);
			}
			pen += gl.advance() * size + extra;
			prev = gl.index();
		}
		if (n == 0 || (argb >>> 24) < 3) return pen;
		int bx = (int) Math.floor(minX), by = (int) Math.floor(minY);
		ScreenRectangle bounds = new ScreenRectangle(bx, by, (int) Math.ceil(maxX) - bx + 1, (int) Math.ceil(maxY) - by + 1).transformMaxBounds(pose);
		if (scissor != null) bounds = scissor.intersection(bounds);
		if (bounds != null) rs.addGuiElement(new State(Atlas.setup(), new Matrix3x2f(pose), quads, n, argb, scissor, bounds));
		return pen;
	}

	/** Advance of cps[from, to) without extra spacing. */
	public static float advance(Face face, float size, int[] cps, int from, int to) {
		float pen = 0;
		int prev = -1;
		for (int i = from; i < to; i++) {
			Face.Glyph gl = face.glyph(cps[i]);
			if (prev >= 0) pen += face.kern(prev, gl.index()) * size;
			pen += gl.advance() * size;
			prev = gl.index();
		}
		return pen;
	}

	private record State(
		TextureSetup textureSetup, Matrix3x2fc pose, float[] quads, int count, int color,
		@Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds
	) implements GuiElementRenderState {
		@Override
		public RenderPipeline pipeline() {
			return PIPELINE;
		}

		@Override
		public void buildVertices(VertexConsumer out) {
			for (int i = 0; i < count; i++) {
				int o = i * 8;
				float x0 = quads[o], y0 = quads[o + 1], x1 = quads[o + 2], y1 = quads[o + 3];
				float u0 = quads[o + 4], v0 = quads[o + 5], u1 = quads[o + 6], v1 = quads[o + 7];
				vertex(out, x0, y0, u0, v0);
				vertex(out, x0, y1, u0, v1);
				vertex(out, x1, y1, u1, v1);
				vertex(out, x1, y0, u1, v0);
			}
		}

		private void vertex(VertexConsumer out, float x, float y, float u, float v) {
			out.addVertexWith2DPose(pose, x, y).setColor(color).setUv(u, v).setUv3(0, 0).setLineWidth(0);
		}
	}
}
