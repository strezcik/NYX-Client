package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.Level;

/**
 * Coordinate Spoofer: moves every position on screen by the same hidden distance, so nothing looks odd
 * while the real spot never shows. Height is never touched.
 */
public final class CoordSpoof {
	private static final Pattern NUMBER = Pattern.compile("(?<![\\d.])-?\\d{1,8}(?:\\.\\d+)?(?!\\d)");
	/** What may stand between the numbers of one position; other words mean they are unrelated. */
	private static final Pattern BETWEEN = Pattern.compile("[\\s,/|;:=·\\[\\]()xyzXYZ]{1,10}");
	private static final Pattern CHUNK = Pattern.compile("Chunk: (-?\\d+) (-?\\d+) (-?\\d+) \\[\\d+ \\d+ in r\\.-?\\d+\\.-?\\d+\\.mca]");
	private static final Pattern SECTION = Pattern.compile("Section-relative: (\\d+) (\\d+) (\\d+)");
	/** A position counts as yours this close to anywhere you have been. */
	private static final int NEAR = 500;

	private record Place(double x, double z, int shiftX, int shiftZ) {
		boolean nearX(double v) {
			return Math.abs(v - x) < NEAR;
		}

		boolean nearZ(double v) {
			return Math.abs(v - z) < NEAR;
		}
	}

	/** Overworld distance; the Nether's is an eighth, so portals still match up. */
	private static int farX, farZ;
	private static volatile List<Place> places = List.of();
	private static final ArrayDeque<Place> BEEN = new ArrayDeque<>();

	private CoordSpoof() {
	}

	public static boolean on() {
		return Modules.SPOOF.enabled() && farX != 0;
	}

	/** A new hidden distance every time it is switched on; remembers where the player has been since. */
	public static void tick(Minecraft mc) {
		if (!Modules.SPOOF.enabled()) {
			if (farX == 0) return;
			farX = farZ = 0;
			BEEN.clear();
			places = List.of();
			return;
		}
		if (mc.player == null) return;
		if (farX == 0) {
			farX = far();
			farZ = far();
		}
		Place last = BEEN.peekLast();
		int sx = shiftX(), sz = shiftZ();
		if (last != null && last.shiftX == sx && Math.abs(last.x - mc.player.getX()) < NEAR / 2.0 && Math.abs(last.z - mc.player.getZ()) < NEAR / 2.0) return;
		BEEN.addLast(new Place(mc.player.getX(), mc.player.getZ(), sx, sz));
		if (BEEN.size() > 128) BEEN.removeFirst();
		List<Place> newest = new ArrayList<>(BEEN);
		java.util.Collections.reverse(newest);
		places = newest;
	}

	private static int far() {
		var r = ThreadLocalRandom.current();
		return r.nextInt(1300, 4000) * 8 * (r.nextBoolean() ? 1 : -1);
	}

	private static boolean nether() {
		var level = Minecraft.getInstance().level;
		return level != null && level.dimension() == Level.NETHER;
	}

	private static int shiftX() {
		return nether() ? farX / 8 : farX;
	}

	private static int shiftZ() {
		return nether() ? farZ / 8 : farZ;
	}

	/** Your own position as it may be shown. */
	public static int x(int real) {
		return on() ? real + shiftX() : real;
	}

	public static int z(int real) {
		return on() ? real + shiftZ() : real;
	}

	/** The catch-all for text from the game and servers: F3, chat, scoreboard, tab, holograms, signs. */
	public static FormattedCharSequence text(FormattedCharSequence text) {
		if (!on()) return text;
		var cps = new IntArrayList();
		var styles = new ArrayList<Style>();
		boolean[] digit = {false};
		text.accept((i, style, cp) -> {
			cps.add(cp);
			styles.add(style);
			digit[0] |= cp >= '0' && cp <= '9';
			return true;
		});
		if (!digit[0]) return text;
		// One char per code point, so places in the string and in the lists match.
		StringBuilder plain = new StringBuilder(cps.size());
		for (int i = 0; i < cps.size(); i++) plain.append(cps.getInt(i) < 0x10000 ? (char) cps.getInt(i) : '?');
		List<int[]> at = new ArrayList<>();
		List<String> with = new ArrayList<>();
		find(plain.toString(), at, with);
		if (at.isEmpty()) return text;
		var out = new IntArrayList();
		var outStyles = new ArrayList<Style>();
		int next = 0;
		for (int i = 0; i < cps.size(); i++) {
			if (next < at.size() && i == at.get(next)[0]) {
				String s = with.get(next);
				for (int c = 0; c < s.length(); c++) {
					out.add(s.charAt(c));
					outStyles.add(styles.get(i));
				}
				i = at.get(next++)[1] - 1;
				continue;
			}
			out.add(cps.getInt(i));
			outStyles.add(styles.get(i));
		}
		return sink -> {
			for (int i = 0; i < out.size(); i++) {
				if (!sink.accept(i, outStyles.get(i), out.getInt(i))) return false;
			}
			return true;
		};
	}

	/** The same for plain text. */
	public static String text(String text) {
		if (!on()) return text;
		List<int[]> at = new ArrayList<>();
		List<String> with = new ArrayList<>();
		find(text, at, with);
		StringBuilder out = new StringBuilder(text);
		for (int i = at.size() - 1; i >= 0; i--) out.replace(at.get(i)[0], at.get(i)[1], with.get(i));
		return out.toString();
	}

	/** Parts to replace, in order: from, to and what goes there. */
	private static void find(String s, List<int[]> at, List<String> with) {
		if (s.startsWith("Chunk: ") || s.startsWith("Section-relative: ")) {
			Matcher c = CHUNK.matcher(s), r = SECTION.matcher(s);
			var player = Minecraft.getInstance().getCameraEntity();
			if (player == null) return;
			int x = x(player.getBlockX()), z = z(player.getBlockZ());
			if (c.find()) {
				at.add(new int[] {c.start(), c.end()});
				with.add("Chunk: " + (x >> 4) + " " + c.group(2) + " " + (z >> 4) + " [" + (x >> 4 & 31) + " " + (z >> 4 & 31) + " in r." + (x >> 9) + "." + (z >> 9) + ".mca]");
			} else if (r.find()) {
				at.add(new int[] {r.start(), r.end()});
				with.add(String.format("Section-relative: %02d %s %02d", x & 15, r.group(2), z & 15));
			}
			return;
		}
		Matcher m = NUMBER.matcher(s);
		List<int[]> numbers = new ArrayList<>();
		while (m.find()) numbers.add(new int[] {m.start(), m.end()});
		for (int i = 0; i < numbers.size(); i++) {
			int[] a = numbers.get(i);
			double x = value(s, a);
			if (i + 2 < numbers.size()) {
				int[] b = numbers.get(i + 1), c = numbers.get(i + 2);
				double y = value(s, b), z = value(s, c);
				// Times, dates and versions are not positions.
				boolean clock = b[0] - a[1] == 1 && ":/.-".indexOf(s.charAt(a[1])) >= 0;
				if (!clock && BETWEEN.matcher(s.substring(a[1], b[0])).matches() && BETWEEN.matcher(s.substring(b[1], c[0])).matches() && y >= -128 && y <= 512) {
					Place p = null;
					for (Place q : places) {
						if (q.nearX(x) && q.nearZ(z)) {
							p = q;
							break;
						}
					}
					// "3x3x1" is a size, and three tiny numbers can be anything: only when you stand right there.
					boolean size = s.substring(a[1], b[0]).strip().equalsIgnoreCase("x") && s.substring(b[1], c[0]).strip().equalsIgnoreCase("x");
					boolean tiny = label(s, a[0]) != 'x' && Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) <= 32;
					if (p != null && (!size && !tiny || here(x, y, z))) {
						at.add(a);
						with.add(moved(s, a, p.shiftX));
						at.add(c);
						with.add(moved(s, c, p.shiftZ));
						i += 2;
						continue;
					}
				}
			}
			// "X: 120" on a line of its own, as scoreboards write it.
			char label = label(s, a[0]);
			for (Place q : places) {
				boolean isX = label == 'x' && q.nearX(x), isZ = label == 'z' && q.nearZ(x);
				if (!isX && !isZ) continue;
				at.add(a);
				with.add(moved(s, a, isX ? q.shiftX : q.shiftZ));
				break;
			}
		}
	}

	private static boolean here(double x, double y, double z) {
		var player = Minecraft.getInstance().player;
		return player != null && Math.abs(x - player.getX()) < 3 && Math.abs(y - player.getY()) < 3 && Math.abs(z - player.getZ()) < 3;
	}

	private static char label(String s, int from) {
		int i = from - 1;
		while (i >= 0 && " :=»>".indexOf(s.charAt(i)) >= 0) i--;
		if (i < 0 || i == from - 1 || i > 0 && Character.isLetter(s.charAt(i - 1))) return 0;
		// "3 x 3" and "Diamond x 5" are amounts.
		if (s.charAt(i) == 'x' && s.substring(i + 1, from).isBlank() && !s.substring(0, i).isBlank()) return 0;
		return Character.toLowerCase(s.charAt(i));
	}

	private static double value(String s, int[] part) {
		return Double.parseDouble(s.substring(part[0], part[1]));
	}

	private static String moved(String s, int[] part, int by) {
		return new BigDecimal(s.substring(part[0], part[1])).add(BigDecimal.valueOf(by)).toPlainString();
	}
}
