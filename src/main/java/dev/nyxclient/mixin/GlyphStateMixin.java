package dev.nyxclient.mixin;

import dev.nyxclient.ui.text.Letter;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GlyphRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GlyphRenderState.class)
abstract class GlyphStateMixin {
	@Shadow
	@Final
	private TextRenderable renderable;

	/** Vanilla samples letters without smoothing; distance fields need it. */
	@Inject(method = "textureSetup", at = @At("HEAD"), cancellable = true)
	private void nyx$smooth(CallbackInfoReturnable<TextureSetup> cir) {
		if (renderable instanceof Letter.Placed) cir.setReturnValue(Text.textureSetup());
	}
}
