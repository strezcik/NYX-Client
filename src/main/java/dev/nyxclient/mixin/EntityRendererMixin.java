package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.WorldTags;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
	/** Hands names over to the HUD; vanilla has already decided who may be seen. */
	@Inject(method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V", at = @At("RETURN"))
	private void nyx$names(Entity entity, EntityRenderState state, float partialTicks, double nameDistance, double belowDistance, CallbackInfo ci) {
		if (!Modules.TAGS.enabled() && !WorldTags.far || state.nameTag == null || state.nameTagAttachment == null) return;
		WorldTags.name(entity, entity.getPosition(partialTicks).add(state.nameTagAttachment).add(0, 0.35, 0), state.nameTag, state.scoreText, state.distanceToCameraSq);
		state.nameTag = null;
		state.scoreText = null;
	}
}
