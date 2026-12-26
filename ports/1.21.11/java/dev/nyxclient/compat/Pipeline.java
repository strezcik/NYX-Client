package dev.nyxclient.compat;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import java.util.Optional;

/** Later versions keep these settings of a pipeline together. */
public interface Pipeline {
	default RenderPipeline.Builder withColorTargetState(ColorTargetState color) {
		var pipeline = (RenderPipeline.Builder) this;
		return color.blend().isPresent() ? pipeline.withBlend(color.blend().get()) : pipeline.withoutBlend();
	}

	default RenderPipeline.Builder withDepthStencilState(DepthStencilState depth) {
		return ((RenderPipeline.Builder) this).withDepthTestFunction(depth.test().old).withDepthWrite(depth.write()).withDepthBias(depth.scale(), depth.bias());
	}

	default RenderPipeline.Builder withDepthStencilState(Optional<DepthStencilState> none) {
		return ((RenderPipeline.Builder) this).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false);
	}
}
