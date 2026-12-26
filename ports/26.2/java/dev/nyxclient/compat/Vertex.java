package dev.nyxclient.compat;

import com.mojang.blaze3d.vertex.VertexConsumer;

/** The second pair of free numbers a vertex has since 26.3. Only the buffer Nyx draws into needs it. */
public interface Vertex {
	default VertexConsumer setUv3(float u, float v) {
		return (VertexConsumer) this;
	}
}
