package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.plus.See;
import dev.nyxclient.plus.Xray;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockStateModelSet.class)
abstract class XrayModelMixin {
	@ModifyReturnValue(method = "get", at = @At("RETURN"))
	private BlockStateModel nyx$xray(BlockStateModel model, BlockState state) {
		return See.xrayOn() ? Xray.model(model, See.xrayHides(state)) : model;
	}
}
