package dev.nyxclient.mixin;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.KeptPacks;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.ServerPackManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DownloadedPackSource.class)
abstract class PackSourceMixin {
	/** Leaving a server: loading all textures again is what freezes the game, so its packs wait for the next world. */
	@WrapOperation(method = "cleanupAfterDisconnect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/server/ServerPackManager;popAll()V"))
	private void nyx$keep(ServerPackManager manager, Operation<Void> original) {
		if (Modules.QUICK.enabled() && Modules.QUICK_PACK.get()) ((KeptPacks) manager).nyx$keep();
		else original.call(manager);
	}

	@Inject(method = "configureForLocalWorld", at = @At("HEAD"))
	private void nyx$ownWorld(CallbackInfo ci) {
		KeptPacks.settle();
	}
}
