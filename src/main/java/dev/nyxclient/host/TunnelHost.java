package dev.nyxclient.host;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The host's end: takes WebSockets on this computer only (cloudflared brings them) and passes what is inside on to the world.
 * Without the key nothing reaches Minecraft.
 */
public final class TunnelHost implements Closeable {
	static final String PROTOCOL = "nyx-world-1";
	/** Written out: with IPv6 preferred, "loopback" can mean another address than the one Minecraft and cloudflared are told. */
	static final InetAddress HERE = InetAddress.ofLiteral("127.0.0.1");
	private static final int LARGEST = 1 << 16;

	private final ServerSocket listener;
	private final int world, most;
	private final Set<Guest> guests = ConcurrentHashMap.newKeySet();
	private volatile String key;

	public TunnelHost(int world, int most, String key) throws IOException {
		this.world = world;
		this.most = most;
		this.key = key;
		listener = new ServerSocket();
		listener.bind(new InetSocketAddress(HERE, 0), 16);
		Thread.ofPlatform().daemon().name("Nyx world tunnel").start(this::accept);
	}

	public int port() {
		return listener.getLocalPort();
	}

	/** Everyone who is in stays in; the old code is dead. */
	void key(String key) {
		this.key = key;
	}

	private void accept() {
		try {
			while (true) {
				Socket s = listener.accept();
				// Enough for everyone plus a few that are still being refused.
				if (guests.size() >= most + 16) {
					s.close();
					continue;
				}
				Guest g = new Guest(s);
				guests.add(g);
				Thread.ofPlatform().daemon().name("Nyx world guest").start(g);
			}
		} catch (IOException e) {
			// Closed.
		}
	}

	@Override
	public void close() {
		try {
			listener.close();
		} catch (IOException e) {
			// Nothing to do about it.
		}
		guests.forEach(Guest::close);
	}

	private final class Guest implements Runnable, Closeable {
		private final Socket web;
		private volatile Socket game;
		private DataOutputStream out;

		Guest(Socket web) {
			this.web = web;
		}

		@Override
		public void run() {
			try {
				web.setSoTimeout(10000);
				web.setTcpNoDelay(true);
				var in = new DataInputStream(new BufferedInputStream(web.getInputStream()));
				out = new DataOutputStream(new BufferedOutputStream(web.getOutputStream(), LARGEST));
				Map<String, String> head = head(in);
				String[] offered = head.getOrDefault("sec-websocket-protocol", "").split("\\s*,\\s*");
				if (offered.length != 2 || !offered[0].equals(PROTOCOL) || !MessageDigest.isEqual(offered[1].getBytes(StandardCharsets.UTF_8), key.getBytes(StandardCharsets.UTF_8))) {
					refuse("403 Forbidden");
					return;
				}
				if (guests.stream().filter(g -> g.game != null).count() >= most) {
					refuse("503 Service Unavailable");
					return;
				}
				Socket s = new Socket();
				game = s;
				s.connect(new InetSocketAddress(HERE, world), 5000);
				s.setTcpNoDelay(true);
				say("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Protocol: " + PROTOCOL
					+ "\r\nSec-WebSocket-Accept: " + accept(head.getOrDefault("sec-websocket-key", "")) + "\r\n\r\n");
				web.setSoTimeout(0);
				Thread.ofPlatform().daemon().name("Nyx world to guest").start(this::toGuest);
				toWorld(in);
			} catch (IOException e) {
				// A guest who left.
			} finally {
				close();
			}
		}

		private void say(String text) throws IOException {
			out.write(text.getBytes(StandardCharsets.ISO_8859_1));
			out.flush();
		}

		private void refuse(String why) throws IOException {
			say("HTTP/1.1 " + why + "\r\nX-Nyx: 1\r\nContent-Length: 0\r\nConnection: close\r\n\r\n");
		}

		private void toGuest() {
			byte[] buffer = new byte[16384];
			try {
				var in = game.getInputStream();
				for (int n; (n = in.read(buffer)) >= 0; ) frame(2, buffer, n);
			} catch (IOException e) {
				// Same.
			} finally {
				close();
			}
		}

		private synchronized void frame(int kind, byte[] data, int n) throws IOException {
			out.writeByte(0x80 | kind);
			if (n < 126) {
				out.writeByte(n);
			} else {
				out.writeByte(126);
				out.writeShort(n);
			}
			out.write(data, 0, n);
			out.flush();
		}

		private void toWorld(DataInputStream in) throws IOException {
			var to = game.getOutputStream();
			while (true) {
				int kind = in.readUnsignedByte() & 15, second = in.readUnsignedByte();
				long n = second & 127;
				if (n == 126) n = in.readUnsignedShort();
				else if (n == 127) n = in.readLong();
				if ((second & 128) == 0 || n < 0 || n > LARGEST) throw new IOException("Not a WebSocket frame");
				byte[] mask = in.readNBytes(4), data = in.readNBytes((int) n);
				if (data.length < n) return;
				for (int i = 0; i < data.length; i++) data[i] ^= mask[i & 3];
				switch (kind) {
					case 0, 2 -> to.write(data);
					case 9 -> frame(10, data, Math.min(125, data.length));
					case 10 -> {
					}
					default -> {
						return;
					}
				}
			}
		}

		@Override
		public void close() {
			guests.remove(this);
			for (Socket s : new Socket[] {web, game}) {
				try {
					if (s != null) s.close();
				} catch (IOException e) {
					// Nothing to do about it.
				}
			}
		}
	}

	private static String accept(String key) {
		try {
			return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.ISO_8859_1)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Map<String, String> head(DataInputStream in) throws IOException {
		var bytes = new ByteArrayOutputStream();
		int end = 0;
		while (end != 0x0D0A0D0A) {
			int b = in.readUnsignedByte();
			bytes.write(b);
			end = end << 8 | b;
			if (bytes.size() > 16384) throw new IOException("Too long");
		}
		Map<String, String> out = new HashMap<>();
		for (String line : bytes.toString(StandardCharsets.ISO_8859_1).split("\r\n")) {
			int at = line.indexOf(':');
			if (at > 0) out.put(line.substring(0, at).toLowerCase(Locale.ROOT), line.substring(at + 1).strip());
		}
		return out;
	}
}
