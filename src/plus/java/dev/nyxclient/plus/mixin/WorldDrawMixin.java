package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.nyxclient.plus.See;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
abstract class WorldDrawMixin {
	@Inject(method = "extractGizmos", at = @At("HEAD"))
	private void nyx$plus(CallbackInfo ci) {
		try (var ignored = ((LevelExtractor) (Object) this).collectPerFrameMainThreadGizmos()) {
			See.draw();
		}
	}

	/** Vanilla leaves out whoever is in a part of the world it thinks is hidden. */
	@ModifyExpressionValue(method = "isEntityVisible", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;isSectionCompiledAndVisible(Lnet/minecraft/core/BlockPos;J)Z"))
	private boolean nyx$buried(boolean visible, @Local(argsOnly = true) Entity entity) {
		return visible || See.shows(entity);
	}
}
