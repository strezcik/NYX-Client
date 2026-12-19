package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(TextureTransform.class)
abstract class GlintMixin {
	@ModifyVariable(method = "setupGlintTexturing", at = @At("HEAD"), argsOnly = true)
	private static float nyx$size(float scale) {
		// Armor stretches the picture a lot; ours would be one white cloud there.
		return Modules.GLINT.enabled() ? scale / Modules.GLINT_SIZE.get() * (scale < 1 && Modules.GLINT_STYLE.index() != 1 ? 3 : 1) : scale;
	}
}
