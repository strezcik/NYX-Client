package dev.nyxclient;

/** Run main; it throws when the calculator is wrong. */
public final class CalcCheck {
	public static void main(String[] args) {
		check("2+3*4", "14");
		check("(2+3)*4", "20");
		check("-2^2", "-4");
		check("2^3^2", "512");
		check("10/4", "2.5");
		check("0.1+0.2", "0.3");
		check("3s+5", "197");
		check("1.5m / 3", "500000");
		check("7%4-1", "2");
		check("2x3", "6");
		check("1/0", null);
		check("2+", null);
		check("hello", null);
		check("(".repeat(100000), null);
		System.out.println("calculator ok");
	}

	private static void check(String in, String want) {
		String got = Calc.eval(in);
		if (!java.util.Objects.equals(got, want)) throw new AssertionError(in.substring(0, Math.min(20, in.length())) + " = " + got + ", expected " + want);
	}
}
