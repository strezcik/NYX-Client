package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.nyxclient.ui.Potato;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SpriteLoader.class)
abstract class SpriteLoaderMixin {
	@ModifyExpressionValue(method = "loadAndStitch", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/atlas/SpriteResourceLoader;create(Ljava/util/Set;)Lnet/minecraft/client/renderer/texture/atlas/SpriteResourceLoader;"))
	private SpriteResourceLoader nyx$potato(SpriteResourceLoader loader) {
		return Potato.wrap(loader);
	}
}
