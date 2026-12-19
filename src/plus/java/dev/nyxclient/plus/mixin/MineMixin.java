package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.nyxclient.plus.Help;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
abstract class MineMixin {
	@Shadow
	private int destroyDelay;

	@Inject(method = "startDestroyBlock", at = @At("HEAD"), cancellable = true)
	private void nyx$start(BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> cir) {
		if (Help.startBlock(pos, face)) cir.setReturnValue(true);
	}

	@Inject(method = "continueDestroyBlock", at = @At("HEAD"))
	private void nyx$continue(BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> cir) {
		Help.keepTool();
		if (Help.FAST_BREAK.enabled() && Help.FAST_BREAK_PAUSE.get()) destroyDelay = 0;
	}

	@ModifyExpressionValue(method = "continueDestroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getDestroyProgress(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"))
	private float nyx$faster(float progress) {
		return Help.FAST_BREAK.enabled() ? progress * Help.FAST_BREAK_SPEED.get() : progress;
	}
}
