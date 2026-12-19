package dev.nyxclient;

/** Small calculator for chat: + - * / % ^, brackets, and k / m / b / s (stack of 64) after a number. */
public final class Calc {
	private final String in;
	private int at;
	private int depth;

	private Calc(String in) {
		this.in = in;
	}

	/** Null when it isn't a sum that can be worked out. */
	public static String eval(String text) {
		Calc c = new Calc(text.toLowerCase(java.util.Locale.ROOT).replace(" ", "").replace('x', '*'));
		try {
			double v = c.sum();
			if (c.at != c.in.length() || !Double.isFinite(v)) return null;
			return java.math.BigDecimal.valueOf(v).round(new java.math.MathContext(12)).stripTrailingZeros().toPlainString();
		} catch (RuntimeException e) {
			return null;
		}
	}

	private boolean eat(char c) {
		if (at >= in.length() || in.charAt(at) != c) return false;
		at++;
		return true;
	}

	private void deeper() {
		// Deep nesting would overflow the stack.
		if (++depth > 100) throw new IllegalArgumentException();
	}

	private double sum() {
		deeper();
		double v = product();
		while (true) {
			if (eat('+')) v += product();
			else if (eat('-')) v -= product();
			else {
				depth--;
				return v;
			}
		}
	}

	private double product() {
		double v = signed();
		while (true) {
			if (eat('*')) v *= signed();
			else if (eat('/')) v /= signed();
			else if (eat('%')) v %= signed();
			else return v;
		}
	}

	private double signed() {
		boolean minus = false;
		while (at < in.length() && (in.charAt(at) == '-' || in.charAt(at) == '+')) minus ^= in.charAt(at++) == '-';
		double v = number();
		// Right to left: 2^3^2 is 2^9.
		if (eat('^')) {
			deeper();
			v = Math.pow(v, signed());
			depth--;
		}
		return minus ? -v : v;
	}

	private double number() {
		if (eat('(')) {
			double v = sum();
			if (!eat(')')) throw new IllegalArgumentException();
			return v;
		}
		int from = at;
		while (at < in.length() && (Character.isDigit(in.charAt(at)) || in.charAt(at) == '.')) at++;
		double v = Double.parseDouble(in.substring(from, at));
		if (eat('k')) v *= 1e3;
		else if (eat('m')) v *= 1e6;
		else if (eat('b')) v *= 1e9;
		else if (eat('s')) v *= 64;
		return v;
	}
}
