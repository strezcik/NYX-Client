package dev.nyxclient.ui;

import java.util.ArrayList;
import java.util.List;

/** Quick leave: the textures of the server you left stay loaded, so coming back is instant too. */
public interface KeptPacks {
	List<KeptPacks> HOLDING = new ArrayList<>();

	void nyx$keep();

	/** Takes away what the world you are in now did not ask for again. */
	void nyx$settle();

	static void settle() {
		HOLDING.forEach(KeptPacks::nyx$settle);
		HOLDING.clear();
	}

	/** Another server than the last one: its textures go before anything new is loaded. */
	static void connecting(String address) {
		if (!address.equals(Address.last)) settle();
		Address.last = address;
	}

	final class Address {
		private static String last = "";

		private Address() {
		}
	}
}
