package dev.nyxclient.plus;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/** One flat color that ignores walls. */
public final class Chams {
	public static final RenderStateDataKey<Integer> COLOR = RenderStateDataKey.create(() -> "nyxclient chams");
	private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.OUTLINE_SNIPPET)
		.withLocation(Identifier.fromNamespaceAndPath("nyxclient", "pipeline/chams")).build());
	private static final Function<Identifier, RenderType> TYPE = Util.memoize(texture -> RenderType.create("nyx_chams", RenderSetup.builder(PIPELINE).withTexture("Sampler0", texture).createRenderSetup()));

	private Chams() {
	}

	@SuppressWarnings("unchecked")
	public static void submit(SubmitNodeCollector out, Model<?> model, Object state, PoseStack pose, Identifier texture, int light, int overlay, int color) {
		out.order(-1).submitModel((Model<Object>) model, state, pose, TYPE.apply(texture), light, overlay, color, null, 0);
	}
}
