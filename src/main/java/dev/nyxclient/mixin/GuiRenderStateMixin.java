package dev.nyxclient.mixin;

import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiRenderState.class)
abstract class GuiRenderStateMixin {
	/** Every line of GUI text passes here; menu text is drawn in Nyx type instead. */
	@Inject(method = "addText", at = @At("HEAD"), cancellable = true)
	private void nyx$text(GuiTextRenderState state, CallbackInfo ci) {
		if (VanillaStyle.text((GuiRenderState) (Object) this, state)) ci.cancel();
	}
}
