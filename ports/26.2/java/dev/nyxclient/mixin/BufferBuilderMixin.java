package dev.nyxclient.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BufferBuilder.class)
abstract class BufferBuilderMixin implements VertexConsumer {
	@Shadow
	@Final
	@Mutable
	private static String[] elementNames;

	@Unique
	private static int nyx$uv3;

	@Shadow
	private long beginElement(int semantic) {
		throw new AssertionError();
	}

	@Inject(method = "<clinit>", at = @At("RETURN"))
	private static void nyx$name(CallbackInfo ci) {
		nyx$uv3 = elementNames.length;
		elementNames = Arrays.copyOf(elementNames, nyx$uv3 + 1);
		elementNames[nyx$uv3] = "UV3";
	}

	@Override
	public VertexConsumer setUv3(float u, float v) {
		long at = beginElement(nyx$uv3);
		if (at != -1) {
			MemoryUtil.memPutFloat(at, u);
			MemoryUtil.memPutFloat(at + 4, v);
		}
		return this;
	}
}
