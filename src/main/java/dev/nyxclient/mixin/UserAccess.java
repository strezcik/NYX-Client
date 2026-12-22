package dev.nyxclient.mixin;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.User;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(User.class)
public interface UserAccess {
	@Mutable
	@Accessor("name")
	void nyx$name(String name);

	@Mutable
	@Accessor("uuid")
	void nyx$uuid(UUID uuid);

	@Mutable
	@Accessor("accessToken")
	void nyx$token(String token);

	@Mutable
	@Accessor("xuid")
	void nyx$xuid(Optional<String> xuid);
}
