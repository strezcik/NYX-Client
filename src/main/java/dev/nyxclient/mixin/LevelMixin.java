package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class LevelMixin {
	/** Weather: only the client's own copy of the world; the integrated server keeps its weather. */
	@Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
	private void nyx$rain(float a, CallbackInfoReturnable<Float> cir) {
		if (Modules.CLEAR_WEATHER.enabled() && (Object) this instanceof ClientLevel) cir.setReturnValue(Modules.CLEAR_WEATHER.weather.get().equals("Clear") ? 0f : 1f);
	}

	@Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true)
	private void nyx$thunder(float a, CallbackInfoReturnable<Float> cir) {
		if (Modules.CLEAR_WEATHER.enabled() && (Object) this instanceof ClientLevel) cir.setReturnValue(Modules.CLEAR_WEATHER.weather.get().equals("Thunder") ? 1f : 0f);
	}
}
