package dev.nyxclient.mixin;

import dev.nyxclient.ui.BlockFx;
import dev.nyxclient.ui.Savings;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
	@Inject(method = "sendBlockUpdated", at = @At("HEAD"), cancellable = true)
	private void nyx$sent(BlockPos pos, BlockState old, BlockState state, int flags, CallbackInfo ci) {
		if (BlockFx.later(pos, old, state) || Savings.later(pos, old, state)) ci.cancel();
	}

	@Inject(method = "setBlocksDirty", at = @At("HEAD"), cancellable = true)
	private void nyx$later(BlockPos pos, BlockState old, BlockState state, CallbackInfo ci) {
		if (BlockFx.later(pos, old, state) || Savings.later(pos, old, state)) ci.cancel();
	}
}
