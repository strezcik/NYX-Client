package dev.nyxclient.mixin;

import dev.nyxclient.ui.BlockFx;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sodium has a copy of its own. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.cloned.ClonedChunkSection", remap = false)
abstract class SodiumCopyMixin {
	@Shadow
	@Final
	private SectionPos pos;
	@Shadow
	@Final
	private PalettedContainerRO<BlockState> blockData;

	@Inject(method = "<init>", at = @At("RETURN"), require = 0)
	private void nyx$moving(CallbackInfo ci) {
		if (blockData instanceof PalettedContainer<BlockState> copy) BlockFx.copied(copy, pos.x(), pos.y(), pos.z());
	}
}
