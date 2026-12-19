package dev.nyxclient.ui;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.nyxclient.Nyx;
import dev.nyxclient.module.Modules;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/** Draws the hand into a picture of its own, then puts it back with a glow that follows its shape. */
public final class HandAura {
	private static final RenderPipeline MASK = pipeline("aura_mask", BindGroupLayouts.SAMPLER0, ColorTargetState.DEFAULT);
	private static final RenderPipeline BLUR = pipeline("aura_blur", BindGroupLayouts.SAMPLER0, ColorTargetState.DEFAULT);
	private static final RenderPipeline AURA = pipeline("hand_aura", BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2, new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA));
	/** The hand in full size; its blurred shape is fine at a quarter. */
	private static @Nullable TextureTarget hand, shape, blurred;

	private HandAura() {
	}

	public static void init() {
	}

	static RenderPipeline pipeline(String shader, BindGroupLayout samplers, ColorTargetState target) {
		return RenderPipelines.register(RenderPipeline.builder()
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS).withBindGroupLayout(samplers)
			.withLocation(Identifier.fromNamespaceAndPath(Nyx.ID, "pipeline/" + shader))
			.withVertexShader("core/screenquad")
			.withFragmentShader(Identifier.fromNamespaceAndPath(Nyx.ID, "core/" + shader))
			.withColorTargetState(target)
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
			.build());
	}

	public static boolean shows() {
		var player = Minecraft.getInstance().player;
		if (!Modules.AURA.enabled() || player == null) return false;
		var main = player.getMainHandItem();
		var off = player.getOffhandItem();
		if (main.isEmpty() && off.isEmpty()) return Modules.AURA_EMPTY.get() && !Modules.AURA_ENCHANTED.get();
		return !Modules.AURA_ENCHANTED.get() || main.hasFoil() || off.hasFoil();
	}

	/** What the hand gets drawn into instead of the frame. */
	public static GpuTextureView target() {
		var main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		if (hand == null || hand.width != main.width || hand.height != main.height) {
			if (hand != null) {
				hand.destroyBuffers();
				shape.destroyBuffers();
				blurred.destroyBuffers();
			}
			int w = Math.max(1, main.width / 4), h = Math.max(1, main.height / 4);
			hand = new TextureTarget("Nyx hand", main.width, main.height, GpuFormat.RGBA8_UNORM, null);
			shape = new TextureTarget("Nyx hand shape", w, h, GpuFormat.RGBA8_UNORM, null);
			blurred = new TextureTarget("Nyx hand glow", w, h, GpuFormat.RGBA8_UNORM, null);
		}
		return hand.getColorTextureView();
	}

	public static void finish(GpuTextureView frame, GpuTextureView depth) {
		float time = Sky.seconds() * Modules.AURA_SPEED.get();
		float beat = switch (Modules.AURA_MODE.get()) {
			case "Breathe" -> 0.6f + 0.4f * (float) Math.sin(time * 1.4f);
			case "Pulse" -> 0.35f + 0.65f * (float) Math.pow(0.5 + 0.5 * Math.sin(time * 3), 2);
			default -> 1;
		};
		float scale = hand.height / 1080f;
		// Eight steps reach to the end of the glow, at a quarter of the size.
		float step = Math.max(1, Modules.AURA_RADIUS.get() * scale / 4 / 4);
		pass(MASK, shape.getColorTextureView(), uniforms(new Vector4f(), new Vector3f(), 0), depth);
		pass(BLUR, blurred.getColorTextureView(), uniforms(new Vector4f(), new Vector3f(step / shape.width, 0, 0), 0), shape.getColorTextureView());
		pass(BLUR, shape.getColorTextureView(), uniforms(new Vector4f(), new Vector3f(0, step / shape.height, 0), 0), blurred.getColorTextureView());
		int c = Palette.argb(Modules.AURA_COLOR, 1);
		var tint = new Vector4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, Modules.AURA_GLOW.get() / 100f * beat);
		var rim = new Vector3f(Modules.AURA_RIM.get() / 100f * beat, Math.max(1, Modules.AURA_WIDTH.get() * scale), time * 0.16f % 1);
		pass(AURA, frame, uniforms(tint, rim, Modules.AURA_SHEEN.get() / 100f), hand.getColorTextureView(), depth, shape.getColorTextureView());
	}

	static GpuBufferSlice uniforms(Vector4f color, Vector3f offset, float extra) {
		return RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(), color, offset, new Matrix4f().m00(extra));
	}

	static void pass(RenderPipeline pipeline, GpuTextureView out, GpuBufferSlice uniforms, GpuTextureView... in) {
		try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Nyx effect", out, Optional.empty(), null, OptionalDouble.empty())) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
			pass.setUniform("DynamicTransforms", uniforms);
			for (int i = 0; i < in.length; i++) {
				// Depth has to be read as it is; the rest may be smoothed.
				boolean raw = pipeline == MASK || pipeline == AURA && i == 1;
				pass.setUniform("Sampler" + i, in[i], RenderSystem.getSamplerCache().getClampToEdge(raw ? FilterMode.NEAREST : FilterMode.LINEAR));
			}
			pass.draw(3, 1, 0, 0);
		}
	}
}
