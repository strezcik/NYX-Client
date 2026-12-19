package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.nyxclient.ui.WorldSky;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SkyRenderer.class)
abstract class SkyMixin {
	@Shadow
	@Final
	private RenderTarget renderTarget;

	@WrapMethod(method = "render")
	private void nyx$sky(GpuBufferSlice skyFog, SkyRenderState state, Operation<Void> original) {
		if (!WorldSky.active()) {
			original.call(skyFog, state);
			return;
		}
		RenderSystem.setShaderFog(skyFog);
		try (var pass = RenderSystem.getDevice().createCommandEncoder()
				.createRenderPass(() -> "Nyx sky", renderTarget.getColorTextureView(), Optional.empty(), renderTarget.getDepthTextureView(), OptionalDouble.empty())) {
			WorldSky.draw(pass);
		}
	}
}
