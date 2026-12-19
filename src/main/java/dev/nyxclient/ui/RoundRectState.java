package dev.nyxclient.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/**
 * One quad that the glass shader turns into a rounded shape. The quad (x0..x1, y0..y1) can be
 * larger than the shape itself; (cx, cy, halfW, halfH, radius) describe the shape.
 */
public record RoundRectState(
	RenderPipeline pipeline,
	TextureSetup textureSetup,
	Matrix3x2fc pose,
	float x0, float y0, float x1, float y1,
	float cx, float cy, float halfW, float halfH, float radius,
	int color,
	@Nullable ScreenRectangle scissorArea,
	@Nullable ScreenRectangle bounds
) implements GuiElementRenderState {

	@Override
	public void buildVertices(VertexConsumer out) {
		corner(out, x0, y0);
		corner(out, x0, y1);
		corner(out, x1, y1);
		corner(out, x1, y0);
	}

	private void corner(VertexConsumer out, float x, float y) {
		out.addVertexWith2DPose(pose, x, y).setColor(color).setUv(x - cx, y - cy).setUv3(halfW, halfH).setLineWidth(radius);
	}
}
