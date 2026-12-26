package dev.nyxclient.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector.CustomGeometryRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jspecify.annotations.Nullable;

/** What gets drawn after water and glass; 26.1 has no place for that itself. AfterMixin draws it. */
public final class After {
	private record Item(PoseStack.Pose pose, CustomGeometryRenderer what) {
	}

	private static final Map<RenderType, List<Item>> WAITING = new LinkedHashMap<>();

	/** Set while the world draws what comes before its water. */
	public static boolean wait;

	private After() {
	}

	public static void add(RenderType type, PoseStack.Pose pose, CustomGeometryRenderer what) {
		WAITING.computeIfAbsent(type, t -> new ArrayList<>()).add(new Item(pose, what));
	}

	public static <S> void model(RenderType type, PoseStack.Pose pose, Model<? super S> model, S state, int light, int overlay, int color, @Nullable TextureAtlasSprite sprite) {
		add(type, pose, (at, out) -> {
			PoseStack stack = new PoseStack();
			stack.last().set(at);
			VertexConsumer to = sprite == null ? out : sprite.wrap(out);
			model.setupAnim(state);
			model.renderToBuffer(stack, to, light, overlay, color);
		});
	}

	public static void draw(MultiBufferSource.BufferSource to) {
		if (WAITING.isEmpty()) return;
		WAITING.forEach((type, items) -> {
			VertexConsumer out = to.getBuffer(type);
			for (Item i : items) i.what.render(i.pose, out);
			to.endBatch(type);
		});
		WAITING.clear();
	}
}
