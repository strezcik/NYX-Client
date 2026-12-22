package dev.nyxclient.plus;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** A building from a file: .litematic (Litematica), .schem (WorldEdit) and .nbt (structure blocks). Air is left out. */
public final class Schematic {
	private static final long LARGEST = 8_000_000;
	public final Map<BlockPos, BlockState> blocks = new HashMap<>();

	private Schematic() {
	}

	public static Path folder() throws IOException {
		return Files.createDirectories(FabricLoader.getInstance().getConfigDir().resolve("nyxclient/schematics"));
	}

	/** The newest file whose name starts like this; any for an empty name. */
	static Path find(String name) throws IOException {
		String want = name.trim().toLowerCase(Locale.ROOT);
		try (var files = Files.list(folder())) {
			return files.filter(f -> {
				String n = f.getFileName().toString().toLowerCase(Locale.ROOT);
				return n.startsWith(want) && (n.endsWith(".litematic") || n.endsWith(".schem") || n.endsWith(".nbt"));
			}).max(Comparator.comparingLong(f -> f.toFile().lastModified())).orElseThrow(() -> new IOException(want.isEmpty() ? "the folder is empty" : "nothing is called " + name.trim()));
		}
	}

	/** Turned, and moved so its lowest corner is at 0 0 0. */
	public static Schematic load(Path file, Rotation turn) throws IOException {
		Schematic raw = new Schematic();
		CompoundTag tag = NbtIo.readCompressed(file, NbtAccounter.create(512L << 20));
		String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
		try {
			if (name.endsWith(".litematic")) raw.litematic(tag);
			else if (name.endsWith(".schem")) raw.schem(tag.getCompound("Schematic").orElse(tag));
			else raw.structure(tag);
		} catch (CommandSyntaxException | IndexOutOfBoundsException e) {
			throw new IOException("the file is damaged", e);
		}
		if (raw.blocks.isEmpty()) throw new IOException("there are no blocks in it");
		int x = Integer.MAX_VALUE, y = x, z = x;
		Map<BlockPos, BlockState> turned = new HashMap<>();
		for (var e : raw.blocks.entrySet()) {
			BlockPos p = e.getKey().rotate(turn);
			turned.put(p, e.getValue().rotate(turn));
			x = Math.min(x, p.getX());
			y = Math.min(y, p.getY());
			z = Math.min(z, p.getZ());
		}
		Schematic out = new Schematic();
		for (var e : turned.entrySet()) out.blocks.put(e.getKey().offset(-x, -y, -z), e.getValue());
		return out;
	}

	private void put(int x, int y, int z, BlockState s) {
		if (!s.isAir() && !s.is(Blocks.STRUCTURE_VOID)) blocks.put(new BlockPos(x, y, z), s);
	}

	private static long volume(int x, int y, int z) throws IOException {
		long v = (long) x * y * z;
		if (x <= 0 || y <= 0 || z <= 0 || v > LARGEST) throw new IOException("it is too big");
		return v;
	}

	private static BlockState[] palette(ListTag list) {
		BlockState[] out = new BlockState[list.size()];
		for (int i = 0; i < out.length; i++) out[i] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, list.getCompoundOrEmpty(i));
		return out;
	}

	private void structure(CompoundTag tag) {
		BlockState[] palette = palette(tag.getList("palette").orElseGet(() -> tag.getListOrEmpty("palettes").getListOrEmpty(0)));
		tag.getListOrEmpty("blocks").compoundStream().forEach(b -> {
			ListTag at = b.getListOrEmpty("pos");
			put(at.getIntOr(0, 0), at.getIntOr(1, 0), at.getIntOr(2, 0), palette[b.getIntOr("state", 0)]);
		});
	}

	private void schem(CompoundTag tag) throws IOException, CommandSyntaxException {
		int w = tag.getShortOr("Width", (short) 0) & 0xFFFF, h = tag.getShortOr("Height", (short) 0) & 0xFFFF, l = tag.getShortOr("Length", (short) 0) & 0xFFFF;
		long all = volume(w, h, l);
		// Version 3 has them in a compound of their own.
		CompoundTag in = tag.getCompound("Blocks").orElse(tag), names = in.getCompoundOrEmpty("Palette");
		byte[] data = in.getByteArray("Data").or(() -> in.getByteArray("BlockData")).orElseThrow(() -> new IOException("there are no blocks in it"));
		Map<Integer, BlockState> palette = new HashMap<>();
		for (String n : names.keySet()) palette.put(names.getIntOr(n, 0), BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, n, false).blockState());
		int at = 0;
		for (int i = 0; i < all; i++) {
			int v = 0, shift = 0;
			byte b;
			do {
				b = data[at++];
				v |= (b & 127) << shift;
				shift += 7;
			} while (b < 0);
			put(i % w, i / (w * l), i / w % l, palette.getOrDefault(v, Blocks.AIR.defaultBlockState()));
		}
	}

	private void litematic(CompoundTag tag) throws IOException {
		CompoundTag regions = tag.getCompoundOrEmpty("Regions");
		for (String n : regions.keySet()) {
			CompoundTag r = regions.getCompoundOrEmpty(n), pos = r.getCompoundOrEmpty("Position"), size = r.getCompoundOrEmpty("Size");
			int sx = size.getIntOr("x", 0), sy = size.getIntOr("y", 0), sz = size.getIntOr("z", 0);
			int x0 = pos.getIntOr("x", 0) + Math.min(0, sx + 1), y0 = pos.getIntOr("y", 0) + Math.min(0, sy + 1), z0 = pos.getIntOr("z", 0) + Math.min(0, sz + 1);
			int w = Math.abs(sx), h = Math.abs(sy), l = Math.abs(sz);
			long all = volume(w, h, l);
			BlockState[] palette = palette(r.getListOrEmpty("BlockStatePalette"));
			long[] data = r.getLongArray("BlockStates").orElseThrow(() -> new IOException("there are no blocks in it"));
			int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(Math.max(0, palette.length - 1)));
			long mask = (1L << bits) - 1;
			for (int i = 0; i < all; i++) {
				// Numbers are packed without gaps, so one may start in one long and end in the next.
				long bit = (long) i * bits;
				int word = (int) (bit >> 6), off = (int) (bit & 63);
				long v = data[word] >>> off;
				if (off + bits > 64) v |= data[word + 1] << 64 - off;
				put(x0 + i % w, y0 + i / (w * l), z0 + i / w % l, palette[(int) (v & mask)]);
			}
		}
	}

	static List<String> names() {
		try (var files = Files.list(folder())) {
			return files.map(f -> f.getFileName().toString()).sorted().toList();
		} catch (IOException e) {
			return List.of();
		}
	}
}
