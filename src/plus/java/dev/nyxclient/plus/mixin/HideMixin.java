package dev.nyxclient.plus.mixin;

import dev.nyxclient.plus.See;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class HideMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void nyx$hide(Entity entity, Frustum culler, double x, double y, double z, float partial, CallbackInfoReturnable<Boolean> cir) {
		if (See.hides(entity)) cir.setReturnValue(false);
		// Too far for a body, but the name still has to be drawn.
		else if (See.farName(entity)) cir.setReturnValue(true);
	}
}
