package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.module.Modules;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DebugScreenOverlay.class)
abstract class DebugOverlayMixin {
	/** The chart is only drawn with F3 open, so this measures without showing it. */
	@ModifyReturnValue(method = "showProfilerChart", at = @At("RETURN"))
	private boolean nyx$measure(boolean shown) {
		return shown || Modules.PIE_FINDER.reads();
	}
}
