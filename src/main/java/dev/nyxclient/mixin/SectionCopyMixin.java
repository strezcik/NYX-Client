package dev.nyxclient.mixin;

import dev.nyxclient.ui.BlockFx;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The copy of the world a chunk is drawn from. */
@Mixin(SectionCopy.class)
abstract class SectionCopyMixin {
	@Shadow
	@Final
	private @Nullable PalettedContainer<BlockState> section;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void nyx$moving(LevelChunk chunk, int index, CallbackInfo ci) {
		BlockFx.copied(section, chunk.getPos().x(), chunk.getSectionYFromSectionIndex(index), chunk.getPos().z());
	}
}
