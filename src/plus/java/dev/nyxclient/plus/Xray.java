package dev.nyxclient.plus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/** Block models for X-Ray: nothing at all, or lit as if in daylight. */
public final class Xray {
	private Xray() {
	}

	public static BlockStateModel model(BlockStateModel base, boolean hidden) {
		return new Shown(base, hidden);
	}

	private record Shown(BlockStateModel base, boolean hidden) implements BlockStateModel {
		@Override
		public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
			if (hidden) return;
			int start = output.size();
			base.collectParts(random, output);
			for (int i = start; i < output.size(); i++) output.set(i, new Bright(output.get(i)));
		}

		@Override
		public Material.Baked particleMaterial() {
			return base.particleMaterial();
		}

		@Override
		public int materialFlags() {
			return base.materialFlags();
		}
	}

	private record Bright(BlockStateModelPart base) implements BlockStateModelPart {
		private static final Map<BakedQuad.MaterialInfo, BakedQuad.MaterialInfo> LIT = new ConcurrentHashMap<>();

		@Override
		public List<BakedQuad> getQuads(@Nullable Direction direction) {
			List<BakedQuad> out = new ArrayList<>();
			for (BakedQuad q : base.getQuads(direction)) {
				var lit = LIT.computeIfAbsent(q.materialInfo(), i -> new BakedQuad.MaterialInfo(i.sprite(), i.layer(), i.itemRenderType(), i.itemGlintRenderType(), i.itemGlintSpecialRenderType(), i.tintIndex(), i.shadeDirectionOverride(), 15));
				out.add(new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(), q.direction(), lit));
			}
			return out;
		}

		@Override
		public boolean useAmbientOcclusion() {
			return false;
		}

		@Override
		public Material.Baked particleMaterial() {
			return base.particleMaterial();
		}

		@Override
		public int materialFlags() {
			return base.materialFlags();
		}
	}
}
