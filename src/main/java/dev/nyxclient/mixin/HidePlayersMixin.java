package dev.nyxclient.mixin;

import dev.nyxclient.ui.Savings;
import dev.nyxclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class HidePlayersMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void nyx$hide(Entity entity, Frustum culler, double x, double y, double z, float partialTicks, CallbackInfoReturnable<Boolean> cir) {
		if (Modules.HIDE_PLAYERS.enabled() && entity instanceof Player && entity != Minecraft.getInstance().player) cir.setReturnValue(false);
		float far = Modules.ENTITY_DISTANCE.get();
		if (Modules.PERFORMANCE.enabled() && !(entity instanceof Player) && (entity.distanceToSqr(x, y, z) > far * far || Savings.hidden(entity))) cir.setReturnValue(false);
	}
}
