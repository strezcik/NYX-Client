package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.module.Modules;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
abstract class ClockMixin {
	/** In singleplayer the server's worlds pass here too, and their time is the real one. */
	@ModifyReturnValue(method = "getDayTime", at = @At("RETURN"))
	private long nyx$time(long real) {
		return (Object) this instanceof ClientLevel && Modules.TIME.active() ? Modules.TIME.apply(real) : real;
	}
}
