package dev.nyxclient.ui.text;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** A text broken into rows and single letters, for whoever moves each letter on its own. All sizes in ems. */
public record Letters(List<One> all, int rows) {
	public static final float ROW = 1.25f;

	/** x: where the pen is, 0 is the middle of the row; y: the baseline, down from the first one. */
	public record One(Face face, int letter, float x, float y, float width) {
		/** The four corners: left top, left bottom, right bottom, right top. */
		public void corners(Corner out) {
			Face.Glyph g = face.glyph(letter);
			if (!g.visible()) return;
			out.at(x + g.x0(), y + g.y0(), g.u0(), g.v0());
			out.at(x + g.x0(), y + g.y1(), g.u0(), g.v1());
			out.at(x + g.x1(), y + g.y1(), g.u1(), g.v1());
			out.at(x + g.x1(), y + g.y0(), g.u1(), g.v0());
		}
	}

	public interface Corner {
		void at(float x, float y, float u, float v);
	}

	/** The face that can draw this letter: the wanted one, or a font of Windows for Chinese, Japanese and Korean. */
	private static @Nullable Face face(Face wanted, int letter) {
		if (wanted.has(letter)) return wanted;
		for (Face f : Face.OF_WINDOWS) {
			if (f.there() && f.has(letter)) return f;
		}
		return null;
	}

	/** Reads the fonts this text needs; they are large, so not on the thread that draws. */
	public static void prepare(String text) {
		if (text.codePoints().noneMatch(c -> c >= 0x1100)) return;
		for (Face f : Face.OF_WINDOWS) {
			if (f.there()) f.has(' ');
		}
	}

	/** Bakes one letter ahead of time, so a new line never hitches. */
	public static void warm(Face face, int letter) {
		Face f = face(face, letter);
		if (f != null) f.glyph(letter);
	}

	public static Letters of(Face face, String text, float max) {
		int[] cps = text.strip().codePoints().toArray();
		int n = 0;
		Face[] faces = new Face[cps.length];
		float[] wide = new float[cps.length];
		float total = 0;
		for (int cp : cps) {
			Face f = face(face, cp);
			// Notes and emojis nobody has a letter for.
			if (f == null) continue;
			if (n > 0 && faces[n - 1] == f) {
				float kern = f.kern(f.glyph(cps[n - 1]).index(), f.glyph(cp).index());
				wide[n - 1] += kern;
				total += kern;
			}
			cps[n] = cp;
			faces[n] = f;
			total += wide[n++] = f.glyph(cp).advance();
		}
		// Rows of about the same length look better than a full one and a rest.
		int want = Math.max(1, (int) Math.ceil(total / max));
		float limit = Math.min(max, total / want);
		List<int[]> rows = rows(cps, wide, n, limit);
		while (rows.size() > want && limit < max) rows = rows(cps, wide, n, limit = Math.min(max, limit * 1.07f));
		List<One> out = new ArrayList<>(n);
		for (int r = 0; r < rows.size(); r++) {
			int from = rows.get(r)[0], to = rows.get(r)[1];
			float w = 0;
			for (int i = from; i < to; i++) w += wide[i];
			float pen = -w / 2;
			for (int i = from; i < to; i++) {
				if (!Character.isWhitespace(cps[i])) out.add(new One(faces[i], cps[i], pen, r * ROW, wide[i]));
				pen += wide[i];
			}
		}
		return new Letters(out, rows.size());
	}

	/** Breaks at spaces and next to Chinese and Japanese letters; a longer word stays whole. */
	private static List<int[]> rows(int[] cps, float[] wide, int n, float limit) {
		List<int[]> rows = new ArrayList<>();
		int from = 0, cut = -1;
		float w = 0;
		for (int i = 0; i < n; i++) {
			if (i > from && (Character.isWhitespace(cps[i]) || cps[i] >= 0x2E80 && !Character.UnicodeBlock.HANGUL_SYLLABLES.equals(Character.UnicodeBlock.of(cps[i])) && Character.isLetter(cps[i]))) cut = i;
			w += wide[i];
			if (w <= limit + 0.01f || cut < 0 || Character.isWhitespace(cps[i])) continue;
			rows.add(new int[] {from, cut});
			from = cut;
			while (from < i && Character.isWhitespace(cps[from])) from++;
			cut = -1;
			w = 0;
			for (int k = from; k <= i; k++) w += wide[k];
		}
		if (from < n || rows.isEmpty()) rows.add(new int[] {from, n});
		return rows;
	}
}
