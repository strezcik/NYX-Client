package dev.nyxclient.mixin;

import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.entity.state.BlockDisplayEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BlockDisplayEntityRenderState.class)
public interface BlockDisplayStateAccess {
	@Mutable
	@Accessor("blockModel")
	void nyx$blockModel(BlockModelRenderState model);
}
