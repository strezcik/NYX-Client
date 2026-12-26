package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.ui.BlockSwap;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockModelShaper.class)
abstract class BlockModelsMixin {
	@Inject(method = "replaceCache", at = @At("RETURN"))
	private void nyx$reloaded(CallbackInfo ci) {
		BlockSwap.clear();
	}

	@ModifyReturnValue(method = "getBlockModel", at = @At("RETURN"))
	private BlockStateModel nyx$swap(BlockStateModel model, BlockState state) {
		return BlockSwap.swap(model, state);
	}
}
