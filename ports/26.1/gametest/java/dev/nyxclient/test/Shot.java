package dev.nyxclient.test;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;

/** The test library's own pictures draw an extra frame that Sodium isn't ready for in 26.1; this keeps what is on the screen. */
final class Shot {
	private static int count;

	static Path take(ClientGameTestContext c, String name) {
		c.waitTick();
		var saved = new CompletableFuture<Void>();
		String file = "%04d_%s.png".formatted(count++, name);
		c.runOnClient(mc -> Screenshot.grab(mc.gameDirectory, file, mc.getMainRenderTarget(), 1, said -> saved.complete(null)));
		c.waitFor(mc -> saved.isDone());
		return c.computeOnClient(mc -> mc.gameDirectory.toPath().resolve("screenshots").resolve(file));
	}
}
