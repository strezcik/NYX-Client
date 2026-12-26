package dev.nyxclient;

import dev.nyxclient.ui.Lrc;

/** Run main; it throws when timed lyrics are read wrongly. */
public final class LrcCheck {
	public static void main(String[] args) {
		var l = Lrc.parse("[ar:Nobody]\n[00:12.50]One\r\n[01:02.345] Two <01:02.50>words\n[00:20.1][02:00]Again\n[00:30.00]\n[00:40.00] ♪ \nno time\n[bad]\n");
		check(l.size(), 6);
		check(l.get(0), new Lrc.Line(12_500, 20_100, "One"));
		check(l.get(1).at(), 20_100L);
		check(l.get(2).text(), "");
		check(l.get(3).text(), "");
		check(l.get(4), new Lrc.Line(62_345, 120_000, "Two words"));
		check(l.get(5), new Lrc.Line(120_000, Long.MAX_VALUE, "Again"));
		check(Lrc.parse("").size(), 0);
		check(Lrc.title("Song (Official Video) [4K]"), "Song");
		check(Lrc.title("Song (feat. Someone) - 2011 Remaster"), "Song");
		check(Lrc.title("Song (Part Two)"), "Song (Part Two)");
		check(Lrc.title("(Official Video)"), "(Official Video)");
		check(Lrc.artist("NobodyVEVO"), "Nobody");
		check(Lrc.artist("Nobody - Topic"), "Nobody");
		check(Lrc.artist("One, Two & Three"), "One");
		check(Lrc.same("Déjà Song (Official Audio)", "deja song"), true);
		check(Lrc.same("Song", "Other"), false);
		check(Lrc.same("\u015e\u0131mar\u0131k", "Simarik"), true);
		System.out.println("lyrics ok");
	}

	private static void check(Object got, Object want) {
		if (!got.equals(want)) throw new AssertionError(got + ", expected " + want);
	}
}
