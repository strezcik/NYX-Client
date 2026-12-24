package dev.nyxclient.mixin;

import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Minecraft's own way of opening a world always opens it to the whole network. */
@Mixin(IntegratedServer.class)
public interface IntegratedServerAccess {
	@Accessor("publishedPort")
	void nyx$port(int port);

	@Invoker("setMultiplayerScope")
	void nyx$scope(MinecraftServer.MultiplayerScope scope);
}
