package dev.nyxclient.host;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.time.Duration;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.jspecify.annotations.Nullable;

/** The guest's end: a port on this computer that Minecraft joins, and everything on it goes to the friend's world. */
public final class TunnelGuest {
	/** The first part of the Cloudflare address, a dot and the key; nothing else can be reached with a code. */
	private static final Pattern CODE = Pattern.compile("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.[A-Za-z0-9_-]{22}");
	/** The test puts its own address here. */
	public static UnaryOperator<String> route = name -> "wss://" + name + ".trycloudflare.com/";

	private static @Nullable TunnelGuest current;

	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12)).build();
	private final ServerSocket listener = new ServerSocket();
	private final URI to;
	private final String key;
	private volatile @Nullable Link first;

	private TunnelGuest(String code) throws IOException {
		int dot = code.indexOf('.');
		to = URI.create(route.apply(code.substring(0, dot)));
		key = code.substring(dot + 1);
	}

	public static boolean valid(String code) {
		return CODE.matcher(code.strip()).matches();
	}

	/** This address is a friend's world: it means nothing tomorrow, so it isn't worth remembering. */
	public static boolean is(String address) {
		TunnelGuest t = current;
		return t != null && address.equals("127.0.0.1:" + t.listener.getLocalPort());
	}

	/** Goes there and then joins; {@code failed} hears why not. Both on the game's thread. */
	public static void join(Minecraft mc, Screen back, String code, Consumer<String> failed) {
		if (!valid(code)) {
			failed.accept("This is not a code");
			return;
		}
		Thread.ofPlatform().daemon().name("Nyx join").start(() -> {
			String why;
			try {
				TunnelGuest t = new TunnelGuest(code.strip());
				t.first = t.open();
				t.listener.bind(new InetSocketAddress(TunnelHost.HERE, 0));
				Thread.ofPlatform().daemon().name("Nyx guest").start(t::accept);
				mc.execute(() -> {
					close();
					current = t;
					String address = "127.0.0.1:" + t.listener.getLocalPort();
					ConnectScreen.startConnecting(back, mc, ServerAddress.parseString(address), new ServerData("A friend's world", address, ServerData.Type.OTHER), false, null);
				});
				return;
			} catch (WebSocketHandshakeException e) {
				why = switch (e.getResponse().statusCode()) {
					case 403 -> "This code is no longer valid";
					case 503 -> "The world is full";
					default -> "This world is not open";
				};
			} catch (IOException e) {
				why = "This world is not open";
			}
			String said = why;
			mc.execute(() -> failed.accept(said));
		});
	}

	/** A new join or the end of the game. */
	public static void close() {
		if (current == null) return;
		try {
			current.listener.close();
		} catch (IOException e) {
			// Nothing to do about it.
		}
		current = null;
	}

	private Link open() throws IOException {
		Link l = new Link();
		try {
			l.web = http.newWebSocketBuilder().subprotocols(TunnelHost.PROTOCOL, key).connectTimeout(Duration.ofSeconds(12)).buildAsync(to, l).join();
			return l;
		} catch (CompletionException e) {
			throw e.getCause() instanceof IOException io ? io : new IOException(e.getCause());
		}
	}

	/** Keeps listening, so that reconnecting works. */
	private void accept() {
		try {
			while (true) {
				Socket s = listener.accept();
				s.setTcpNoDelay(true);
				Thread.ofPlatform().daemon().name("Nyx guest to world").start(() -> {
					Link l = first;
					first = null;
					try (s) {
						if (l == null) l = open();
						l.pump(s);
					} catch (IOException e) {
						// Minecraft says that the connection is gone.
					}
				});
			}
		} catch (IOException e) {
			// Closed.
		}
	}

	private static final class Link implements WebSocket.Listener {
		private WebSocket web;
		private @Nullable Socket game;
		private boolean over;

		void pump(Socket s) throws IOException {
			synchronized (this) {
				if (over) return;
				game = s;
			}
			web.request(1);
			byte[] buffer = new byte[16384];
			try {
				var in = s.getInputStream();
				// One at a time: a slow line slows the game's sending instead of filling the memory.
				for (int n; (n = in.read(buffer)) >= 0; ) web.sendBinary(ByteBuffer.wrap(buffer, 0, n), true).join();
			} catch (CompletionException e) {
				// The other side is gone.
			} finally {
				web.abort();
			}
		}

		private synchronized void end() {
			over = true;
			try {
				if (game != null) game.close();
			} catch (IOException e) {
				// Nothing to do about it.
			}
		}

		@Override
		public void onOpen(WebSocket web) {
			// Nothing is read before Minecraft is there to take it.
		}

		@Override
		public @Nullable CompletionStage<?> onBinary(WebSocket web, ByteBuffer data, boolean last) {
			try {
				Channels.newChannel(game.getOutputStream()).write(data);
				web.request(1);
			} catch (IOException e) {
				end();
			}
			return null;
		}

		@Override
		public @Nullable CompletionStage<?> onClose(WebSocket web, int code, String reason) {
			end();
			return null;
		}

		@Override
		public void onError(WebSocket web, Throwable error) {
			end();
		}
	}
}
