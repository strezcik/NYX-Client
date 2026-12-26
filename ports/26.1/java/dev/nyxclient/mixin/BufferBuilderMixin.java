package dev.nyxclient.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import dev.nyxclient.compat.Older;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(BufferBuilder.class)
abstract class BufferBuilderMixin implements VertexConsumer {
	@Shadow
	private long beginElement(VertexFormatElement element) {
		throw new AssertionError();
	}

	@Override
	public VertexConsumer setUv3(float u, float v) {
		long at = beginElement(Older.UV3);
		if (at != -1) {
			MemoryUtil.memPutFloat(at, u);
			MemoryUtil.memPutFloat(at + 4, v);
		}
		return this;
	}
}
