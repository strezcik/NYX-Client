package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.plus.See;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ModelBlockRenderer.class)
abstract class XrayFaceMixin {
	@ModifyReturnValue(method = "shouldRenderFace", at = @At("RETURN"))
	private boolean nyx$xray(boolean renders) {
		return renders || See.xrayOn();
	}
}
