package dev.nyxclient.ui.text;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.VanillaStyle;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import org.joml.Matrix4fc;

/**
 * A vanilla letter drawn in Inter instead. It keeps vanilla's width, so nothing a server has lined
 * up moves; characters Inter lacks (icons, resource pack pictures) stay vanilla's next to it.
 */
public record Letter(Face face, int codepoint, GlyphInfo info) implements BakedGlyph {
	/** Inter's capitals as tall as vanilla's 7 units, so nearly every line fits without shrinking. */
	private static final float SIZE = 9.6f;
	private static final float SPACE = 4;
	private static final Long2ObjectOpenHashMap<Letter> CACHE = new Long2ObjectOpenHashMap<>();

	/** Whose letters the line of GUI text being laid out gets; null for text in the world. */
	public static @org.jspecify.annotations.Nullable Boolean plain;

	/** Whether Nyx has this character and may draw it: other fonts and letters the server's pack changes stay as they are. */
	public static boolean inter(int cp, Style style) {
		return Face.MEDIUM.has(cp) && FontDescription.DEFAULT.equals(style.getFont()) && !PackFonts.changes(cp);
	}

	/** Font's lookup for one character; hands back vanilla's when Inter can't draw it. */
	public static BakedGlyph swap(int cp, Style style, BakedGlyph vanilla) {
		if (cp <= 32 || style.isObfuscated() || (plain != null ? plain : !VanillaStyle.on(Modules.FONT, Modules.FONT_WORLD))
			|| !inter(cp, style)) return vanilla;
		long key = (long) cp << 1 | (style.isBold() ? 1 : 0);
		Letter l = CACHE.get(key);
		// The info changes with the resource pack.
		if (l == null || l.info != vanilla.info()) CACHE.put(key, l = new Letter(style.isBold() ? Face.SEMIBOLD : Face.MEDIUM, cp, vanilla.info()));
		return l;
	}

	@Override
	public TextRenderable.Styled createGlyph(float x, float y, int color, int shadowColor, Style style, float boldOffset, float shadowOffset) {
		return new Placed(this, x, y, info.getAdvance(style.isBold()), color, shadowColor, style);
	}

	/** Spaces the letters of a finished line evenly inside the width vanilla gave them. */
	public static void arrange(List<TextRenderable.Styled> glyphs) {
		for (int i = 0; i < glyphs.size(); ) {
			if (!(glyphs.get(i) instanceof Placed first)) {
				i++;
				continue;
			}
			int end = i + 1;
			float natural = first.glyph.advance();
			Placed last = first;
			// One stretch: letters with at most one space between them. Wider gaps are columns and stay put.
			while (end < glyphs.size() && glyphs.get(end) instanceof Placed p && p.y == first.y) {
				float gap = p.vanillaX - last.vanillaX - last.advance;
				if (gap < -0.01f || gap > SPACE + 1.5f) break;
				natural += p.glyph.advance() + between(last, p, gap);
				last = p;
				end++;
			}
			int gaps = end - i - 1;
			float target = last.vanillaX + last.advance - 1 - first.vanillaX, size = SIZE;
			float extra = gaps > 0 ? Math.clamp((target - natural * size) / gaps, -0.5f, 0.45f) : 0;
			if (natural * size + extra * gaps > target + 0.5f && target > 0) {
				size = target / natural;
				extra = 0;
			}
			float pen = first.vanillaX + (target - natural * size - extra * gaps) / 2f;
			Placed before = null;
			for (; i < end; i++) {
				Placed p = (Placed) glyphs.get(i);
				if (before != null) pen += before.glyph.advance() * size + extra + between(before, p, p.vanillaX - before.vanillaX - before.advance) * size;
				p.x = pen;
				p.size = size;
				before = p;
			}
		}
	}

	/** Kerning, plus the space character when there is one; in ems. */
	private static float between(Placed a, Placed b, float gap) {
		return gap > 1 ? a.letter.face.glyph(' ').advance() : a.letter.face == b.letter.face ? a.letter.face.kern(a.glyph.index(), b.glyph.index()) : 0;
	}

	public static final class Placed implements TextRenderable.Styled {
		private final Letter letter;
		private final Face.Glyph glyph;
		private final float vanillaX, y, advance;
		private final int color, shadow;
		private final Style style;
		private float x, size = SIZE;

		private Placed(Letter letter, float x, float y, float advance, int color, int shadow, Style style) {
			this.letter = letter;
			this.glyph = letter.face.glyph(letter.codepoint);
			this.vanillaX = this.x = x;
			this.y = y;
			this.advance = advance;
			this.color = color;
			this.shadow = shadow;
			this.style = style;
		}

		@Override
		public void render(Matrix4fc pose, VertexConsumer out, int light, boolean flat) {
			if (!glyph.visible()) return;
			if (shadow != 0) quad(pose, out, 0.6f, 0, shadow, light, flat);
			quad(pose, out, 0, flat || shadow == 0 ? 0 : 0.03f, color, light, flat);
		}

		private void quad(Matrix4fc pose, VertexConsumer out, float offset, float z, int argb, int light, boolean flat) {
			float base = y + 7 + offset, left = x + offset;
			float x0 = left + glyph.x0() * size, x1 = left + glyph.x1() * size, y0 = base + glyph.y0() * size, y1 = base + glyph.y1() * size;
			float top = style.isItalic() ? (base - y0) * 0.2f : 0, bottom = style.isItalic() ? (base - y1) * 0.2f : 0;
			vertex(pose, out, x0 + top, y0, z, glyph.u0(), glyph.v0(), argb, light, flat);
			vertex(pose, out, x0 + bottom, y1, z, glyph.u0(), glyph.v1(), argb, light, flat);
			vertex(pose, out, x1 + bottom, y1, z, glyph.u1(), glyph.v1(), argb, light, flat);
			vertex(pose, out, x1 + top, y0, z, glyph.u1(), glyph.v0(), argb, light, flat);
		}

		private static void vertex(Matrix4fc pose, VertexConsumer out, float x, float y, float z, float u, float v, int argb, int light, boolean flat) {
			out.addVertex(pose, x, y, z).setColor(argb).setUv(u, v);
			// The GUI pipeline shares Nyx's own vertex format; in the world there is light instead.
			if (flat) out.setUv3(0, 0).setLineWidth(0);
			else out.setLight(light);
		}

		@Override
		public RenderType renderType(Font.DisplayMode mode) {
			return WorldText.type(mode);
		}

		@Override
		public GpuTextureView textureView() {
			return Atlas.view();
		}

		@Override
		public RenderPipeline guiPipeline() {
			return Text.PIPELINE;
		}

		@Override
		public float left() {
			return vanillaX;
		}

		@Override
		public float top() {
			return y;
		}

		@Override
		public float right() {
			return vanillaX + advance;
		}

		@Override
		public float bottom() {
			return y + 9;
		}

		@Override
		public Style style() {
			return style;
		}
	}
}
