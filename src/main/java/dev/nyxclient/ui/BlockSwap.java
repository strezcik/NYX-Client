package dev.nyxclient.ui;

import org.joml.Vector3fc;
import org.joml.Vector3f;
import dev.nyxclient.Nyx;
import dev.nyxclient.module.Modules;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** AntiLeak, Netherite Color, Low Fire and Clutter Remover: gives block models other textures or none at all, without touching the resource packs. */
public final class BlockSwap {
	/** What the AntiLeak pack makes plain, by texture. */
	private static final Set<String> OVERWORLD = Set.of("stone", "cobblestone", "andesite", "diorite", "granite", "tuff", "polished_tuff", "tuff_bricks", "chiseled_tuff",
		"deepslate", "deepslate_top", "deepslate_bottom", "cobbled_deepslate", "polished_deepslate", "deepslate_bricks", "deepslate_tiles", "chiseled_deepslate", "calcite",
		"smooth_basalt", "dripstone_block", "obsidian", "crying_obsidian", "amethyst_block", "budding_amethyst", "gravel", "clay", "suspicious_sand", "suspicious_gravel", "bedrock",
		"raw_iron_block", "raw_copper_block", "raw_gold_block", "coal_ore", "iron_ore", "copper_ore", "gold_ore", "redstone_ore", "emerald_ore", "lapis_ore", "diamond_ore",
		"deepslate_coal_ore", "deepslate_iron_ore", "deepslate_copper_ore", "deepslate_gold_ore", "deepslate_redstone_ore", "deepslate_emerald_ore", "deepslate_lapis_ore", "deepslate_diamond_ore");
	private static final Set<String> NETHER = Set.of("netherrack", "basalt_side", "basalt_top", "blackstone", "blackstone_top", "gilded_blackstone", "soul_sand", "soul_soil", "magma",
		"ancient_debris_side", "ancient_debris_top", "nether_gold_ore", "nether_quartz_ore");
	private static final Set<String> FIRE = Set.of("minecraft:block/fire_0", "minecraft:block/fire_1", "minecraft:block/soul_fire_0", "minecraft:block/soul_fire_1");
	private static volatile String setup = "";
	/** What the Clutter Remover leaves out; read by the threads that build chunks, so never changed, only replaced. */
	private static volatile Set<Block> hidden = Set.of();
	private static final Map<BlockStateModel, BlockStateModel> NOTHING = new ConcurrentHashMap<>();
	/** Vanilla model to the one to draw; itself when nothing in it changes. */
	private static volatile Map<BlockStateModel, BlockStateModel> cache = new ConcurrentHashMap<>();

	private BlockSwap() {
	}

	/** Rebuilds the chunks once when a setting that shows in them changed, whoever changed it. */
	public static void tick(Minecraft mc) {
		String now = (Modules.ANTI_LEAK.enabled() ? "a" + Modules.ANTI_LEAK_ORES.get() : "")
			+ (Modules.DEBRIS.enabled() ? "d" + Modules.DEBRIS_COLOR.get() + Modules.DEBRIS_GLOW.get() : "")
			+ (leaves() ? "l" : "")
			+ (fire() < 1 ? "f" + fire() : "")
			+ (Modules.CLUTTER.enabled() ? "c" + Modules.CLUTTER_GRASS.get() + Modules.CLUTTER_FLOWERS.get() + Modules.CLUTTER_VINES.get() + Modules.CLUTTER_WATER.get() + Modules.CLUTTER_NETHER.get() + Modules.CLUTTER_SNOW.get() : "");
		if (now.equals(setup)) return;
		setup = now;
		hidden = clutter();
		clear();
		mc.levelExtractor.allChanged();
	}

	/** Leaves touching leaves need no face between them. */
	public static boolean leaves() {
		return Modules.PERFORMANCE.enabled() && Modules.PERF_LEAVES.get();
	}

	/** How high the flames of burning blocks are, 1 being Minecraft's. */
	private static float fire() {
		float high = !Modules.LOW_FIRE.enabled() ? 1 : switch (Modules.FIRE_BLOCKS.get()) {
			case "Low" -> 0.3f;
			case "Half" -> 0.5f;
			case "Flat" -> 0.12f;
			default -> 1;
		};
		return Modules.POTATO.enabled() && Modules.POTATO_FIRE.get() ? Math.min(high, 0.3f) : high;
	}

	/** Flames that stand on the ground; those hanging from a block above are out of the way already. */
	private static boolean flame(BakedQuad q) {
		return fire() < 1 && FIRE.contains(q.materialInfo().sprite().contents().name().toString())
			&& Math.min(Math.min(q.position0().y(), q.position1().y()), Math.min(q.position2().y(), q.position3().y())) < 0.5f;
	}

	private static Vector3f lower(Vector3fc p) {
		return new Vector3f(p.x(), p.y() * fire(), p.z());
	}

	/** New models after a resource reload. */
	public static void clear() {
		cache = new ConcurrentHashMap<>();
		NOTHING.clear();
	}

	private static Set<Block> clutter() {
		Set<Block> out = new HashSet<>();
		if (!Modules.CLUTTER.enabled()) return out;
		if (Modules.CLUTTER_GRASS.get()) out.addAll(List.of(Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.LARGE_FERN, Blocks.SHORT_DRY_GRASS, Blocks.TALL_DRY_GRASS, Blocks.DEAD_BUSH, Blocks.BUSH, Blocks.FIREFLY_BUSH, Blocks.LEAF_LITTER));
		if (Modules.CLUTTER_FLOWERS.get()) {
			BuiltInRegistries.BLOCK.getTagOrEmpty(BlockTags.SMALL_FLOWERS).forEach(b -> out.add(b.value()));
			out.addAll(List.of(Blocks.SUNFLOWER, Blocks.LILAC, Blocks.ROSE_BUSH, Blocks.PEONY, Blocks.PINK_PETALS, Blocks.WILDFLOWERS, Blocks.OPEN_EYEBLOSSOM, Blocks.CLOSED_EYEBLOSSOM, Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM));
		}
		if (Modules.CLUTTER_VINES.get()) out.addAll(List.of(Blocks.VINE, Blocks.GLOW_LICHEN, Blocks.CAVE_VINES, Blocks.CAVE_VINES_PLANT, Blocks.HANGING_ROOTS, Blocks.PALE_HANGING_MOSS));
		if (Modules.CLUTTER_WATER.get()) out.addAll(List.of(Blocks.SEAGRASS, Blocks.TALL_SEAGRASS, Blocks.KELP, Blocks.KELP_PLANT));
		if (Modules.CLUTTER_NETHER.get()) out.addAll(List.of(Blocks.CRIMSON_ROOTS, Blocks.WARPED_ROOTS, Blocks.NETHER_SPROUTS, Blocks.CRIMSON_FUNGUS, Blocks.WARPED_FUNGUS, Blocks.WEEPING_VINES, Blocks.WEEPING_VINES_PLANT, Blocks.TWISTING_VINES, Blocks.TWISTING_VINES_PLANT));
		if (Modules.CLUTTER_SNOW.get()) out.add(Blocks.SNOW);
		return out;
	}

	public static BlockStateModel swap(BlockStateModel model, BlockState state) {
		if (setup.isEmpty()) return model;
		if (!hidden.isEmpty() && hidden.contains(state.getBlock())) return NOTHING.computeIfAbsent(model, Nothing::new);
		var map = cache;
		BlockStateModel known = map.get(model);
		if (known != null) return known;
		List<BlockStateModelPart> parts = new ArrayList<>();
		model.collectParts(RandomSource.create(0), parts);
		BlockStateModel out = model;
		for (BlockStateModelPart p : parts) {
			if (changes(p)) {
				out = new Swapped(model);
				break;
			}
		}
		map.put(model, out);
		return out;
	}

	private static boolean changes(BlockStateModelPart part) {
		for (int d = 0; d <= 6; d++) {
			for (BakedQuad q : part.getQuads(d == 6 ? null : Direction.from3DDataValue(d))) {
				if (texture(q) != null || flame(q)) return true;
			}
		}
		return false;
	}

	private static @Nullable String texture(BakedQuad q) {
		Identifier id = q.materialInfo().sprite().contents().name();
		if (!id.getNamespace().equals("minecraft") || !id.getPath().startsWith("block/")) return null;
		String name = id.getPath().substring(6);
		if (Modules.DEBRIS.enabled() && name.startsWith("ancient_debris_")) return "debris_" + Modules.DEBRIS_COLOR.get().toLowerCase(Locale.ROOT);
		if (!Modules.ANTI_LEAK.enabled() || name.endsWith("_ore") && !Modules.ANTI_LEAK_ORES.get()) return null;
		return OVERWORLD.contains(name) ? "overworld" : NETHER.contains(name) ? "nether" : name.equals("end_stone") ? "end" : null;
	}

	private static BakedQuad quad(BakedQuad q) {
		if (flame(q)) {
			return new BakedQuad(lower(q.position0()), lower(q.position1()), lower(q.position2()), lower(q.position3()),
				q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(), q.direction(), q.materialInfo());
		}
		String name = texture(q);
		if (name == null) return q;
		var info = q.materialInfo();
		TextureAtlasSprite from = info.sprite(), to = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(Identifier.fromNamespaceAndPath(Nyx.ID, "swap/" + name));
		int light = name.startsWith("debris") && Modules.DEBRIS_GLOW.get() ? 15 : info.lightEmission();
		return new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(),
			uv(q.packedUV0(), from, to), uv(q.packedUV1(), from, to), uv(q.packedUV2(), from, to), uv(q.packedUV3(), from, to), q.direction(),
			new BakedQuad.MaterialInfo(to, info.layer(), info.itemRenderType(), info.itemGlintRenderType(), info.itemGlintSpecialRenderType(), info.tintIndex(), info.shadeDirectionOverride(), light));
	}

	private static long uv(long packed, TextureAtlasSprite from, TextureAtlasSprite to) {
		float u = (UVPair.unpackU(packed) - from.getU0()) / (from.getU1() - from.getU0()), v = (UVPair.unpackV(packed) - from.getV0()) / (from.getV1() - from.getV0());
		return UVPair.pack(to.getU(u), to.getV(v));
	}

	private record Nothing(BlockStateModel base) implements BlockStateModel {
		@Override
		public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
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

	private static final class Swapped implements BlockStateModel {
		private final BlockStateModel base;
		private final Map<BlockStateModelPart, BlockStateModelPart> parts = new ConcurrentHashMap<>();

		Swapped(BlockStateModel base) {
			this.base = base;
		}

		@Override
		public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
			// The way blocks are turned depends on where they are: always the same turn gives nothing away.
			RandomSource r = Modules.ANTI_LEAK.enabled() ? RandomSource.create(0) : random;
			int start = output.size();
			base.collectParts(r, output);
			for (int i = start; i < output.size(); i++) output.set(i, parts.computeIfAbsent(output.get(i), Part::new));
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

	private static final class Part implements BlockStateModelPart {
		private final BlockStateModelPart base;
		private final List<List<BakedQuad>> quads = new ArrayList<>(7);

		Part(BlockStateModelPart base) {
			this.base = base;
			for (int d = 0; d <= 6; d++) quads.add(base.getQuads(d == 6 ? null : Direction.from3DDataValue(d)).stream().map(BlockSwap::quad).toList());
		}

		@Override
		public List<BakedQuad> getQuads(@Nullable Direction direction) {
			return quads.get(direction == null ? 6 : direction.get3DDataValue());
		}

		@Override
		public boolean useAmbientOcclusion() {
			return base.useAmbientOcclusion();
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
