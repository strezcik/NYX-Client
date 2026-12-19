package dev.nyxclient.ui;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.nyxclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/** Light that spills over the edges of bright things: the bright parts, blurred once close and once wide, on top of the frame. */
public final class Bloom {
	private static final RenderPipeline BRIGHT = HandAura.pipeline("bloom_bright", BindGroupLayouts.SAMPLER0, ColorTargetState.DEFAULT);
	private static final RenderPipeline BLUR = HandAura.pipeline("bloom_blur", BindGroupLayouts.SAMPLER0, ColorTargetState.DEFAULT);
	private static final RenderPipeline ADD = HandAura.pipeline("bloom_add", BindGroupLayouts.SAMPLER0_SAMPLER1, new ColorTargetState(BlendFunction.ADDITIVE));
	/** A quarter and a sixteenth of the frame, each with one to swap with. */
	private static @Nullable TextureTarget near, nearSwap, wide, wideSwap;

	private Bloom() {
	}

	public static void init() {
	}

	public static void draw() {
		var main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		int w = Math.max(1, main.width / 4), h = Math.max(1, main.height / 4);
		if (near == null || near.width != w || near.height != h) {
			if (near != null) {
				for (TextureTarget t : new TextureTarget[] {near, nearSwap, wide, wideSwap}) t.destroyBuffers();
			}
			near = target(w, h);
			nearSwap = target(w, h);
			wide = target(Math.max(1, w / 4), Math.max(1, h / 4));
			wideSwap = target(wide.width, wide.height);
		}
		var frame = main.getColorTextureView();
		HandAura.pass(BRIGHT, near.getColorTextureView(), at(1f / main.width, 1f / main.height, Modules.BLOOM_FROM.get() / 100), frame);
		blur(near, near, nearSwap, 1);
		blur(near, wide, wideSwap, Modules.BLOOM_SIZE.get());
		float s = Modules.BLOOM_STRENGTH.get() / 100;
		HandAura.pass(ADD, frame, at(s * 0.8f, s * 2.4f, 0), near.getColorTextureView(), wide.getColorTextureView());
	}

	private static void blur(TextureTarget from, TextureTarget to, TextureTarget swap, float step) {
		HandAura.pass(BLUR, swap.getColorTextureView(), at(step / swap.width, 0, 0), from.getColorTextureView());
		HandAura.pass(BLUR, to.getColorTextureView(), at(0, step / to.height, 0), swap.getColorTextureView());
	}

	private static GpuBufferSlice at(float x, float y, float z) {
		return HandAura.uniforms(new Vector4f(), new Vector3f(x, y, z), 0);
	}

	private static TextureTarget target(int w, int h) {
		return new TextureTarget("Nyx bloom", w, h, GpuFormat.RGBA8_UNORM, null);
	}
}
