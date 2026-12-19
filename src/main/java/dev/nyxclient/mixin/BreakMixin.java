package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nyxclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No Ghost Blocks: a block you broke stays until the server has taken it away. */
@Mixin(MultiPlayerGameMode.class)
abstract class BreakMixin {
	@Shadow
	private int destroyDelay;
	@Unique
	private BlockPos nyx$waiting = BlockPos.ZERO;
	@Unique
	private BlockState nyx$was;
	@Unique
	private long nyx$since;

	@WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
	private boolean nyx$wait(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
		if (!Modules.NO_GHOSTS.enabled()) return original.call(level, pos, state, flags);
		nyx$waiting = pos.immutable();
		nyx$was = level.getBlockState(pos);
		nyx$since = System.currentTimeMillis();
		return true;
	}

	/** The answer is still on its way: breaking it a second time would only confuse the server. */
	@Inject(method = {"startDestroyBlock", "continueDestroyBlock"}, at = @At("HEAD"), cancellable = true)
	private void nyx$broken(BlockPos pos, Direction side, CallbackInfoReturnable<Boolean> cir) {
		if (nyx$was == null || !pos.equals(nyx$waiting)) return;
		if (!Modules.NO_GHOSTS.enabled() || System.currentTimeMillis() - nyx$since > 1000 || Minecraft.getInstance().level.getBlockState(pos) != nyx$was) {
			nyx$was = null;
			return;
		}
		if (destroyDelay > 0) destroyDelay--;
		cir.setReturnValue(true);
	}
}
