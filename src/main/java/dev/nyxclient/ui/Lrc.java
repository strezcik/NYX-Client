package dev.nyxclient.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads timed lyrics, and cleans song names up so the search finds them. */
public final class Lrc {
	/** Milliseconds; end is when the next line starts. */
	public record Line(long at, long end, String text) {
	}

	private static final Pattern TIME = Pattern.compile("\\G\\s*\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]"), WORD_TIME = Pattern.compile("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>");
	private static final String EXTRA = "official|video|audio|lyrics?|visuali[sz]er|remaster(ed)?|feat\\.?|ft\\.?|with|hd|hq|4k|mv|m/v|explicit|prod\\.?";
	private static final Pattern BRACKETS = Pattern.compile("\\s*[(\\[][^)\\]]*\\b(" + EXTRA + ")(?![\\w])[^)\\]]*[)\\]]", Pattern.CASE_INSENSITIVE),
		TAIL = Pattern.compile("\\s+-\\s+([0-9]{4}\\s+)?(remaster|official|lyric|radio edit|single version|album version).*$|\\s+(feat|ft)\\.?\\s.*$", Pattern.CASE_INSENSITIVE);
	private static final int MOST = 2000, LONGEST = 200;

	private Lrc() {
	}

	/** Lines without words are kept: they say when the one before is over. */
	public static List<Line> parse(String lrc) {
		List<Line> found = new ArrayList<>();
		for (String row : lrc.split("\\R")) {
			Matcher m = TIME.matcher(row);
			List<Long> times = new ArrayList<>();
			int end = 0;
			while (m.find()) {
				String part = m.group(3);
				long ms = part == null ? 0 : Math.round(Integer.parseInt(part) * Math.pow(10, 3 - part.length()));
				times.add(Integer.parseInt(m.group(1)) * 60_000L + Integer.parseInt(m.group(2)) * 1000L + ms);
				end = m.end();
			}
			String text = WORD_TIME.matcher(row.substring(end)).replaceAll("").replaceAll("\\s+", " ").strip();
			if (text.length() > LONGEST) text = text.substring(0, LONGEST);
			// A line of notes is a pause.
			if (text.codePoints().noneMatch(Character::isLetterOrDigit)) text = "";
			for (long t : times) if (found.size() < MOST) found.add(new Line(t, 0, text));
		}
		found.sort(Comparator.comparingLong(Line::at));
		List<Line> out = new ArrayList<>(found.size());
		for (int i = 0; i < found.size(); i++) out.add(new Line(found.get(i).at, i + 1 < found.size() ? found.get(i + 1).at : Long.MAX_VALUE, found.get(i).text));
		return out;
	}

	public static String title(String title) {
		String t = TAIL.matcher(BRACKETS.matcher(title).replaceAll("")).replaceAll("").strip();
		return t.isEmpty() ? title.strip() : t;
	}

	/** The first of several, without what YouTube adds to channels. */
	public static String artist(String artist) {
		return artist.replaceAll("(?i)\\s+-\\s+topic$|vevo$", "").split("[,;]|\\s+&\\s+|\\s+(?i:feat|ft)\\.?\\s")[0].strip();
	}

	/** Whether two names mean the same song. */
	public static boolean same(String a, String b) {
		String x = plain(title(a)), y = plain(title(b));
		return !x.isEmpty() && !y.isEmpty() && (x.contains(y) || y.contains(x));
	}

	private static String plain(String s) {
		return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKD).toLowerCase(Locale.ROOT).replace('\u0131', 'i').replaceAll("[^\\p{L}\\p{N}]", "");
	}
}
