package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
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

	@ModifyExpressionValue(method = "setupGlintTexturing", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
	private static Object nyx$speed(Object vanilla) {
		return Modules.GLINT.enabled() ? (Object) (0.5 * Modules.GLINT_SPEED.get()) : vanilla;
	}
}
