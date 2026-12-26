package dev.nyxclient.screen.menu;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** A few textures of a pack that isn't in use, read straight from its files. */
final class PackPreview {
	static final List<String> BLOCKS = List.of("grass_block_side", "stone", "cobblestone", "oak_planks", "oak_log", "diamond_ore", "obsidian", "glass");
	static final List<String> ITEMS = List.of("diamond_sword", "diamond_pickaxe", "bow", "golden_apple", "ender_pearl", "totem_of_undying", "diamond_chestplate", "netherite_ingot");
	/** Nobody needs more to judge a texture, and a picture can claim any size. */
	private static final int LARGEST = 1024;

	/** own: the pack brings it; otherwise it is what the game shows now. */
	record Sprite(Identifier texture, boolean own, float aspect) {
	}

	private record Read(NativeImage image, boolean own) {
	}

	final Pack pack;
	private CompletableFuture<List<@Nullable Read>> reading;
	private @Nullable List<@Nullable Sprite> sprites;
	private boolean closed;

	PackPreview(Pack pack) {
		this.pack = pack;
		reading = CompletableFuture.supplyAsync(() -> read(pack), Util.ioPool());
	}

	/** Blocks, then items, then the hotbar; null while it is read. */
	@Nullable List<@Nullable Sprite> sprites() {
		if (sprites == null && reading.isDone()) {
			sprites = new ArrayList<>();
			for (Read r : reading.join()) {
				if (r == null) {
					sprites.add(null);
					continue;
				}
				Identifier id = Identifier.fromNamespaceAndPath("nyxclient", "pack_preview/" + sprites.size());
				Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, r.image));
				sprites.add(new Sprite(id, r.own, (float) r.image.getWidth() / r.image.getHeight()));
			}
		}
		return sprites;
	}

	void close() {
		if (closed) return;
		closed = true;
		if (sprites == null) reading.thenAccept(l -> l.forEach(r -> {
			if (r != null) r.image.close();
		}));
		else for (Sprite s : sprites) if (s != null) Minecraft.getInstance().getTextureManager().release(s.texture);
	}

	private static List<@Nullable Read> read(Pack pack) {
		List<Identifier> want = new ArrayList<>();
		for (String b : BLOCKS) want.add(Identifier.withDefaultNamespace("textures/block/" + b + ".png"));
		for (String i : ITEMS) want.add(Identifier.withDefaultNamespace("textures/item/" + i + ".png"));
		want.add(Identifier.withDefaultNamespace("textures/gui/sprites/hud/hotbar.png"));
		List<PackResources> layers;
		try {
			layers = pack.open().toList();
		} catch (RuntimeException e) {
			LogUtils.getLogger().warn("Couldn't open pack {}", pack.getId(), e);
			layers = List.of();
		}
		List<@Nullable Read> out = new ArrayList<>();
		try {
			for (Identifier id : want) {
				NativeImage own = null;
				for (int i = layers.size() - 1; i >= 0 && own == null; i--) own = image(layers.get(i).getResource(PackType.CLIENT_RESOURCES, id));
				if (own != null) {
					out.add(new Read(own, true));
					continue;
				}
				NativeImage now = image(Minecraft.getInstance().getResourceManager().getResource(id).<IoSupplier<InputStream>>map(r -> r::open).orElse(null));
				out.add(now == null ? null : new Read(now, false));
			}
		} finally {
			layers.forEach(PackResources::close);
		}
		return out;
	}

	private static @Nullable NativeImage image(@Nullable IoSupplier<InputStream> from) {
		if (from == null) return null;
		try (InputStream in = from.get()) {
			NativeImage image = NativeImage.read(in);
			int w = image.getWidth(), h = image.getHeight();
			if (w > LARGEST) {
				image.close();
				return null;
			}
			if (h <= w) return image;
			// Animated: the first picture of the strip.
			NativeImage first = new NativeImage(w, w, false);
			image.copyRect(first, 0, 0, 0, 0, w, w, false, false);
			image.close();
			return first;
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}
}
