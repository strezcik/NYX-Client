package dev.nyxclient.mixin;

import com.google.common.hash.HashCode;
import java.nio.file.Path;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "net.minecraft.client.resources.server.ServerPackManager$ServerPackData")
interface ServerPackAccess {
	@Accessor("id")
	UUID nyx$id();

	@Accessor("hash")
	@Nullable HashCode nyx$hash();

	@Accessor("path")
	@Nullable Path nyx$path();

	@Invoker("isRemoved")
	boolean nyx$removed();
}
