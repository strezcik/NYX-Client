package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.nyxclient.ui.Savings;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.BlockDisplayEntityRenderState;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DisplayRenderer.BlockDisplayRenderer.class)
abstract class BlockDisplayMixin {
	/** Minecraft builds the block's model anew for every block display in every frame; lobbies have hundreds. */
	@WrapOperation(method = "extractRenderState(Lnet/minecraft/world/entity/Display$BlockDisplay;Lnet/minecraft/client/renderer/entity/state/BlockDisplayEntityRenderState;F)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockModelResolver;update(Lnet/minecraft/client/renderer/block/BlockModelRenderState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/model/BlockDisplayContext;)V"))
	private void nyx$once(BlockModelResolver resolver, BlockModelRenderState model, BlockState block, BlockDisplayContext context, Operation<Void> build,
		Display.BlockDisplay entity, BlockDisplayEntityRenderState state, float partialTicks) {
		((BlockDisplayStateAccess) state).nyx$blockModel(Savings.display(block, fresh -> build.call(resolver, fresh, block, context)));
	}
}
