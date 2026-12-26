package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.module.Modules;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** After a teleport the game goes on ticking blocks of chunks it has left, and the pie chart would still list them. */
@Mixin(Level.class)
abstract class LevelTickMixin {
	@ModifyReturnValue(method = "shouldTickBlocksAt(J)Z", at = @At("RETURN"))
	private boolean nyx$left(boolean ticks, long chunk) {
		Level level = (Level) (Object) this;
		return ticks && (!level.isClientSide() || !Modules.PIE_FINDER.reads() || level.getChunkSource().hasChunk(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)));
	}
}
