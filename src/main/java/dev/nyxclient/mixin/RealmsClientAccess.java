package dev.nyxclient.mixin;

import com.mojang.realmsclient.client.RealmsClient;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RealmsClient.class)
public interface RealmsClientAccess {
	@Accessor("realmsClientInstance")
	static void nyx$instance(@Nullable RealmsClient client) {
		throw new AssertionError();
	}
}
