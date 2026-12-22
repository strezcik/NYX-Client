package dev.nyxclient.mixin;

import com.mojang.realmsclient.RealmsAvailability;
import java.util.concurrent.CompletableFuture;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RealmsAvailability.class)
public interface RealmsAvailabilityAccess {
	@Accessor("future")
	static void nyx$future(@Nullable CompletableFuture<RealmsAvailability.Result> future) {
		throw new AssertionError();
	}
}
