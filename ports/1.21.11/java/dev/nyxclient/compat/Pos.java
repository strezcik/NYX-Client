package dev.nyxclient.compat;

import net.minecraft.world.level.ChunkPos;

/** ChunkPos has plain fields in 1.21.11. */
public interface Pos {
	default int x() {
		return ((ChunkPos) (Object) this).x;
	}

	default int z() {
		return ((ChunkPos) (Object) this).z;
	}
}
