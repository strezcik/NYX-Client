package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import net.minecraft.world.item.component.ItemContainerContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemContainerContents.class)
abstract class ContainerTextMixin {
	/** The preview shows everything, so vanilla's list of the first five is noise. */
	@Inject(method = "addToTooltip", at = @At("HEAD"), cancellable = true)
	private void nyx$noList(CallbackInfo ci) {
		if (Modules.PREVIEWS.enabled() && Modules.PREVIEW_BOXES.get()) ci.cancel();
	}
}
