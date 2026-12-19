package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityHitboxDebugRenderer.class)
abstract class HitboxMixin {
	/** With the Nyx module on, F3+B would draw every box twice. */
	@Inject(method = "showHitboxes", at = @At("HEAD"), cancellable = true)
	private void nyx$once(Entity entity, float partialTicks, boolean server, CallbackInfo ci) {
		if (Modules.HITBOXES.enabled()) ci.cancel();
	}
}
