package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Leaving a world waits for its chunks to be packed on one thread: the same format, packed lighter, takes far less time. */
@Mixin(RegionFileVersion.class)
abstract class RegionFileVersionMixin {
	@Inject(method = "wrap(Ljava/io/OutputStream;)Ljava/io/OutputStream;", at = @At("HEAD"), cancellable = true)
	private void nyx$light(OutputStream out, CallbackInfoReturnable<OutputStream> cir) {
		if ((Object) this != RegionFileVersion.VERSION_DEFLATE || !Modules.QUICK.enabled() || !Modules.QUICK_SAVE.get()) return;
		Deflater deflater = new Deflater(Deflater.BEST_SPEED);
		cir.setReturnValue(new BufferedOutputStream(new DeflaterOutputStream(out, deflater) {
			@Override
			public void close() throws IOException {
				try {
					super.close();
				} finally {
					deflater.end();
				}
			}
		}));
	}
}
