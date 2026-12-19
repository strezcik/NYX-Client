package dev.nyxclient.mixin;

import dev.nyxclient.ui.CoordSpoof;
import dev.nyxclient.ui.NameHide;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiTextRenderState.class)
abstract class GuiTextStateMixin {
	@Shadow
	@Final
	@Mutable
	private FormattedCharSequence text;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void nyx$spoof(CallbackInfo ci) {
		text = NameHide.text(CoordSpoof.text(text));
	}
}
