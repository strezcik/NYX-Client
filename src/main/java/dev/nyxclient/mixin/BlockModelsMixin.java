package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.ui.BlockSwap;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockStateModelSet.class)
abstract class BlockModelsMixin {
	@Inject(method = "<init>", at = @At("RETURN"))
	private void nyx$reloaded(CallbackInfo ci) {
		BlockSwap.clear();
	}

	@ModifyReturnValue(method = "get", at = @At("RETURN"))
	private BlockStateModel nyx$swap(BlockStateModel model, BlockState state) {
		return BlockSwap.swap(model, state);
	}
}
