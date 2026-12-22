package dev.nyxclient.mixin;

import dev.nyxclient.ui.BlockSwap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LeavesBlock.class)
abstract class LeavesMixin {
	@Inject(method = "skipRendering", at = @At("HEAD"), cancellable = true)
	private void nyx$inside(BlockState state, BlockState neighbor, Direction direction, CallbackInfoReturnable<Boolean> cir) {
		if (neighbor.getBlock() instanceof LeavesBlock && BlockSwap.leaves()) cir.setReturnValue(true);
	}
}
