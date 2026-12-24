package dev.nyxclient.host;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/** Cloudflare's own program, which gives a port on this computer a temporary public address. Only one exact version is ever run. */
final class Cloudflared {
	private static final String VERSION = "2026.10.7";
	private static final Pattern ADDRESS = Pattern.compile("https://([a-z0-9-]{1,63})\\.trycloudflare\\.com");

	/** What to download, its checksum, and the checksum of the program itself, which differs for the packed ones. */
	private record Asset(String file, String sum, String program) {
	}

	private @Nullable Process process;
	private boolean stopped;

	static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("nyxclient/cloudflared").resolve(os().contains("win") ? "cloudflared.exe" : "cloudflared");
	}

	private static String os() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
	}

	private static @Nullable Asset asset() {
		String os = os(), arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
		boolean arm = arch.equals("aarch64") || arch.equals("arm64");
		if (!arm && !arch.equals("amd64") && !arch.equals("x86_64")) return null;
		// Windows on ARM runs the normal one.
		if (os.contains("win")) return same("cloudflared-windows-amd64.exe", "2493dbc168923bb3e59e5e7716f71deced92992eea9acd6e9d74f84ac7751343");
		if (os.contains("linux")) {
			return arm ? same("cloudflared-linux-arm64", "3df43aedc9ff291d1735b5cb576cb97e0b157488796db2e32b28aecabb445775")
				: same("cloudflared-linux-amd64", "1f99fb518b83dec2ba8d870a7cc991d82a77e6196295a3d2754ba17ab9f91872");
		}
		if (os.contains("mac")) {
			return arm ? new Asset("cloudflared-darwin-arm64.tgz", "3586ccf397e98e5f437e60e7c307ca6ac463e110580503af8bb8e6f9ebf831bd", "2136431d5eb467bf447d2ee514b713e192719b143aec1d9e09bf7dc290d5bb12")
				: new Asset("cloudflared-darwin-amd64.tgz", "02f3edfd87684dd5b705607688e4eb4b323f6e777b81e7b3a85af556aa356848", "5c55e77da7012cebca19170357e196176c48c9647cc2ead404702fa125ddbd86");
		}
		return null;
	}

	private static Asset same(String file, String sum) {
		return new Asset(file, sum, sum);
	}

	/** Reads the whole program: slow enough to keep off the game's thread. */
	static boolean installed() {
		Asset a = asset();
		try {
			return a != null && Files.isRegularFile(file()) && sum(file()).equals(a.program);
		} catch (IOException e) {
			return false;
		}
	}

	/** Only after the player agreed. */
	static void download() throws IOException, InterruptedException {
		Asset a = asset();
		if (a == null) throw new IOException("Hosting doesn't work on this kind of computer");
		Path dir = Files.createDirectories(file().getParent()), got = Files.createTempFile(dir, "download", ".tmp"), ready = got;
		try (HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build()) {
			var answer = http.send(HttpRequest.newBuilder(URI.create("https://github.com/cloudflare/cloudflared/releases/download/" + VERSION + "/" + a.file)).timeout(Duration.ofMinutes(5)).build(),
				HttpResponse.BodyHandlers.ofFile(got));
			if (answer.statusCode() != 200) throw new IOException("The download didn't work");
			if (!sum(got).equals(a.sum)) throw new IOException("The download was damaged");
			if (!a.sum.equals(a.program)) {
				ready = Files.createTempFile(dir, "unpacked", ".tmp");
				unpack(got, ready);
				if (!sum(ready).equals(a.program)) throw new IOException("The download was damaged");
			}
			Files.move(ready, file(), StandardCopyOption.REPLACE_EXISTING);
			if (!os().contains("win")) Files.setPosixFilePermissions(file(), PosixFilePermissions.fromString("rwx------"));
		} finally {
			Files.deleteIfExists(got);
			Files.deleteIfExists(ready);
		}
	}

	/** The one file inside a tar.gz; its name is never used as a path. */
	private static void unpack(Path archive, Path to) throws IOException {
		try (InputStream in = new GZIPInputStream(Files.newInputStream(archive))) {
			byte[] head = in.readNBytes(512);
			while (head.length == 512 && head[0] != 0) {
				String name = new String(head, 0, 100).split("\0", 2)[0];
				long size = Long.parseLong(new String(head, 124, 11).strip(), 8);
				if (name.endsWith("cloudflared")) {
					try (var out = Files.newOutputStream(to)) {
						out.write(in.readNBytes((int) size));
					}
					return;
				}
				in.skipNBytes((size + 511) / 512 * 512);
				head = in.readNBytes(512);
			}
		}
		throw new IOException("The download was damaged");
	}

	private static String sum(Path file) throws IOException {
		try (var in = new DigestInputStream(Files.newInputStream(file), MessageDigest.getInstance("SHA-256"))) {
			in.transferTo(java.io.OutputStream.nullOutputStream());
			return HexFormat.of().formatHex(in.getMessageDigest().digest());
		} catch (NoSuchAlgorithmException e) {
			throw new IOException(e);
		}
	}

	/** Runs until {@link #stop}; tells the first part of the address once it leads here. Blocks. */
	void run(int port, Consumer<String> ready) throws IOException, InterruptedException {
		String own = file().toAbsolutePath().toString();
		// Left over when the game was killed. Nothing else uses this copy.
		ProcessHandle.allProcesses().filter(p -> p.info().command().orElse("").equalsIgnoreCase(own)).forEach(ProcessHandle::destroyForcibly);
		Process p;
		synchronized (this) {
			if (stopped) return;
			p = process = new ProcessBuilder(own, "tunnel", "--no-autoupdate", "--url", "http://127.0.0.1:" + port).redirectErrorStream(true).start();
		}
		String address = null;
		boolean told = false;
		try (BufferedReader in = p.inputReader()) {
			for (String line; (line = in.readLine()) != null; ) {
				Matcher m = ADDRESS.matcher(line);
				if (address == null && m.find()) address = m.group(1);
				if (!told && address != null && line.contains("Registered tunnel connection")) {
					told = true;
					ready.accept(address);
				}
			}
		} catch (IOException e) {
			// Stopped while reading.
		}
		p.waitFor();
		synchronized (this) {
			if (!stopped) throw new IOException(told ? "The connection to Cloudflare was lost" : "Cloudflare gave no address. Try again in a minute");
		}
	}

	synchronized void stop() {
		stopped = true;
		if (process != null) process.destroyForcibly();
	}
}
