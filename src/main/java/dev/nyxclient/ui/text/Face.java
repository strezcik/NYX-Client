package dev.nyxclient.ui.text;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;

/**
 * One TrueType face whose glyphs are baked on demand into signed distance fields. All metrics
 * are in ems, so text can be drawn at any size from the same bake.
 */
public enum Face {
	MEDIUM("inter-medium", 64),
	SEMIBOLD("inter-semibold", 64),
	DISPLAY_LIGHT("inter-display-light", 128),
	DISPLAY_MEDIUM("inter-display-medium", 128),
	DISPLAY_SEMIBOLD("inter-display-semibold", 128),
	DISPLAY_BOLD("inter-display-bold", 128),
	ICON("lucide", 64),
	/** Read from the PC, never shipped: Chinese and Japanese, and Korean. shortcut: thousands of different letters fill the atlas, give it a second page if that ever happens. */
	CHINESE("msyhbd.ttc", 48),
	KOREAN("malgunbd.ttf", 48);

	static final Face[] OF_WINDOWS = {CHINESE, KOREAN};

	/** The "small font" servers write with, and the capital each one is drawn from. */
	private static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰғɢʜɪᴊᴋʟᴍɴᴏᴘǫꞯʀꜱᴛᴜᴠᴡʏᴢ", CAPITALS = "ABCDEFFGHIJKLMNOPQQRSTUVWYZ";
	private static final Logger LOGGER = LogUtils.getLogger();
	/** How far the distance field reaches past the outline, in baked pixels. */
	static final int SPREAD = 8;

	private final String file;
	private final int emPx;
	private final Int2ObjectOpenHashMap<Glyph> glyphs = new Int2ObjectOpenHashMap<>();
	private final Int2BooleanOpenHashMap covered = new Int2BooleanOpenHashMap();
	/** Looking a pair up in the font itself is slow, and the same few come every frame. */
	private final Int2FloatOpenHashMap kerns = new Int2FloatOpenHashMap();
	private STBTTFontinfo info;
	private float pxPerUnit, emPerUnit;
	private float ascent;

	Face(String file, int emPx) {
		this.file = file;
		this.emPx = emPx;
	}

	/** A baked glyph: its quad relative to the pen on the baseline (ems, y down) and its atlas cell. */
	record Glyph(int index, float advance, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, boolean visible) {
	}

	private java.nio.file.Path ofWindows() {
		return java.nio.file.Path.of(java.util.Objects.requireNonNullElse(System.getenv("WINDIR"), "C:/Windows"), "Fonts", file);
	}

	/** False for a font this PC doesn't have. */
	boolean there() {
		return ordinal() < CHINESE.ordinal() || info != null || java.nio.file.Files.isReadable(ofWindows());
	}

	private void load() {
		if (info != null) return;
		try (InputStream in = ordinal() < CHINESE.ordinal() ? Face.class.getResourceAsStream("/assets/nyxclient/fonts/" + file + ".ttf") : java.nio.file.Files.newInputStream(ofWindows())) {
			if (in == null) throw new IOException("missing font " + file);
			byte[] bytes = in.readAllBytes();
			// stb keeps reading from this buffer for as long as the face lives, so it is never freed.
			ByteBuffer data = MemoryUtil.memAlloc(bytes.length).put(bytes).flip();
			info = STBTTFontinfo.malloc();
			if (!STBTruetype.stbtt_InitFont(info, data, STBTruetype.stbtt_GetFontOffsetForIndex(data, 0))) throw new IOException("bad font " + file);
			pxPerUnit = STBTruetype.stbtt_ScaleForMappingEmToPixels(info, emPx);
			emPerUnit = pxPerUnit / emPx;
			int[] asc = new int[1], desc = new int[1], gap = new int[1];
			STBTruetype.stbtt_GetFontVMetrics(info, asc, desc, gap);
			ascent = asc[0] * emPerUnit;
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Distance from the top of a line to its baseline, in ems. */
	public float ascent() {
		load();
		return ascent;
	}

	/** Whether the font draws this character itself (no '?' stand-in). */
	public boolean has(int codepoint) {
		return covered.computeIfAbsent(codepoint, cp -> {
			load();
			return SMALL_CAPS.indexOf(cp) >= 0 || STBTruetype.stbtt_FindGlyphIndex(info, cp) != 0;
		});
	}

	Glyph glyph(int codepoint) {
		Glyph g = glyphs.get(codepoint);
		if (g != null) return g;
		load();
		int small = this == ICON ? -1 : SMALL_CAPS.indexOf(codepoint);
		if (small >= 0) {
			// Inter has only some of these; a shrunk capital from the heavier face keeps the strokes as thick.
			Glyph c = (this == MEDIUM ? SEMIBOLD : this).glyph(CAPITALS.charAt(small));
			float k = 0.8f;
			g = new Glyph(0, c.advance * k + 0.02f, c.x0 * k, c.y0 * k, c.x1 * k, c.y1 * k, c.u0, c.v0, c.u1, c.v1, c.visible);
			glyphs.put(codepoint, g);
			return g;
		}
		int index = STBTruetype.stbtt_FindGlyphIndex(info, codepoint);
		if (index == 0 && codepoint != '?') {
			g = glyph('?');
		} else {
			g = bake(index);
		}
		glyphs.put(codepoint, g);
		return g;
	}

	private Glyph bake(int index) {
		int[] adv = new int[1], lsb = new int[1];
		STBTruetype.stbtt_GetGlyphHMetrics(info, index, adv, lsb);
		float advance = adv[0] * emPerUnit;
		try (MemoryStack stack = MemoryStack.stackPush()) {
			IntBuffer w = stack.mallocInt(1), h = stack.mallocInt(1), xo = stack.mallocInt(1), yo = stack.mallocInt(1);
			ByteBuffer sdf = STBTruetype.stbtt_GetGlyphSDF(info, pxPerUnit, index, SPREAD, (byte) 128, 128f / SPREAD, w, h, xo, yo);
			if (sdf == null) return new Glyph(index, advance, 0, 0, 0, 0, 0, 0, 0, 0, false);
			try {
				int[] cell = Atlas.place(sdf, w.get(0), h.get(0));
				if (cell == null) {
					LOGGER.warn("Nyx text atlas is full; glyph {} of {} skipped", index, file);
					return new Glyph(index, advance, 0, 0, 0, 0, 0, 0, 0, 0, false);
				}
				float s = Atlas.SIZE;
				return new Glyph(index, advance,
					xo.get(0) / (float) emPx, yo.get(0) / (float) emPx,
					(xo.get(0) + w.get(0)) / (float) emPx, (yo.get(0) + h.get(0)) / (float) emPx,
					cell[0] / s, cell[1] / s, (cell[0] + w.get(0)) / s, (cell[1] + h.get(0)) / s, true);
			} finally {
				STBTruetype.stbtt_FreeSDF(sdf);
			}
		}
	}

	/** Extra space between two glyphs, in ems (reads both the kern table and GPOS pairs). */
	float kern(int left, int right) {
		// Glyph numbers are 16 bits wide in every font.
		return kerns.computeIfAbsent(left << 16 | right, pair -> STBTruetype.stbtt_GetGlyphKernAdvance(info, pair >>> 16, pair & 0xFFFF) * emPerUnit);
	}
}
