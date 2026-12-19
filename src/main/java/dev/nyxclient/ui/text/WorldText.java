package dev.nyxclient.ui.text;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.nyxclient.Nyx;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/** Inter in the world (holograms, signs, names): vanilla's three kinds of text with Nyx's letter shader. */
final class WorldText {
	private static final Identifier SHADER = Identifier.fromNamespaceAndPath(Nyx.ID, "core/world_text");
	private static final OitPipelineSet OIT = RenderPipelines.register(OitPipelineSet.builder("nyx_text", base(RenderPipeline.builder(RenderPipelines.WORLD_TEXT_SNIPPET))).build());
	private static final RenderType NORMAL = RenderType.create("nyx_text", setup(base(RenderPipeline.builder(RenderPipelines.WORLD_TEXT_SNIPPET))
		.withLocation(id("normal")).withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT)).build()).setOitPipelines(OIT).createRenderSetup());
	private static final RenderType OFFSET = RenderType.create("nyx_text_offset", setup(base(RenderPipeline.builder(RenderPipelines.WORLD_TEXT_SNIPPET))
		.withLocation(id("offset")).withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
		.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 1f, 10f)).build()).setOitPipelines(OIT).createRenderSetup());
	private static final RenderType SEE_THROUGH = RenderType.create("nyx_text_see_through", setup(base(RenderPipeline.builder(RenderPipelines.TEXT_SNIPPET))
		.withLocation(id("see_through")).withShaderDefine("IS_SEE_THROUGH").withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
		.withDepthStencilState(Optional.empty()).build()).createRenderSetup());

	private WorldText() {
	}

	static void init() {
	}

	static RenderType type(Font.DisplayMode mode) {
		return switch (mode) {
			case NORMAL -> NORMAL;
			case SEE_THROUGH -> SEE_THROUGH;
			case POLYGON_OFFSET -> OFFSET;
		};
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath(Nyx.ID, "pipeline/world_text_" + name);
	}

	private static RenderPipeline.Builder base(RenderPipeline.Builder b) {
		return b.withVertexShader(SHADER).withFragmentShader(SHADER).withShaderDefine("SPREAD", (float) Face.SPREAD).withShaderDefine("ATLAS", (float) Atlas.SIZE);
	}

	private static RenderSetup.RenderSetupBuilder setup(RenderPipeline pipeline) {
		RenderPipelines.register(pipeline);
		return RenderSetup.builder(pipeline).withTexture("Sampler0", Atlas.ID).useLightmap();
	}
}
