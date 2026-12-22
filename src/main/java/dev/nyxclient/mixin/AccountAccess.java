package dev.nyxclient.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.minecraft.UserApiService.UserProperties;
import com.mojang.authlib.services.ProfileResult;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.RemoteFriendListUpdateHandler;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.telemetry.ClientTelemetryManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Everything the game builds once from the account it was started with. */
@Mixin(Minecraft.class)
public interface AccountAccess {
	@Mutable
	@Accessor("userApiService")
	void nyx$api(UserApiService api);

	@Mutable
	@Accessor("profileFuture")
	void nyx$profile(CompletableFuture<ProfileResult> profile);

	@Mutable
	@Accessor("userPropertiesFuture")
	void nyx$properties(CompletableFuture<UserProperties> properties);

	@Mutable
	@Accessor("profileKeyPairManager")
	void nyx$keys(ProfileKeyPairManager keys);

	@Accessor("remoteFriendListUpdateHandler")
	RemoteFriendListUpdateHandler nyx$friends();

	@Mutable
	@Accessor("remoteFriendListUpdateHandler")
	void nyx$friends(RemoteFriendListUpdateHandler friends);

	@Mutable
	@Accessor("playerSocialManager")
	void nyx$social(PlayerSocialManager social);

	@Mutable
	@Accessor("telemetryManager")
	void nyx$telemetry(ClientTelemetryManager telemetry);

	@Accessor("reportingContext")
	void nyx$reports(ReportingContext reports);
}
