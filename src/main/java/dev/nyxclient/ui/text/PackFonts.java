package dev.nyxclient.ui.text;

import com.mojang.blaze3d.font.GlyphProvider;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Which letters the server's resource pack changes: those stay the pack's, the rest are Nyx's.
 * shortcut: only looks at the pictures and font files letters come from, extend it if a pack only changes the size of Minecraft's own.
 */
public final class PackFonts {
	private static final Set<GlyphProvider> FROM_SERVER = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
	private static final Int2BooleanOpenHashMap KNOWN = new Int2BooleanOpenHashMap();
	/** Where the default font takes its letters from, the first that has one wins. */
	private static List<GlyphProvider> providers = List.of();

	private PackFonts() {
	}

	public static boolean changes(int cp) {
		return !providers.isEmpty() && KNOWN.computeIfAbsent(cp, c -> {
			for (GlyphProvider p : providers) if (p.getGlyph(c) != null) return FROM_SERVER.contains(p);
			return false;
		});
	}

	public static void loaded(GlyphProvider provider, ResourceManager files) {
		if (files instanceof Watched w && w.server) FROM_SERVER.add(provider);
	}

	/** After every change of packs or font options. */
	public static void use(List<GlyphProvider> now) {
		KNOWN.clear();
		providers = now.stream().anyMatch(FROM_SERVER::contains) ? now : List.of();
	}

	/** The game's files, remembering whether one that was read is the server's own. */
	public static final class Watched implements ResourceManager {
		private final ResourceManager all;
		private volatile boolean server;

		public Watched(ResourceManager all) {
			this.all = all;
		}

		@Override
		public Optional<Resource> getResource(Identifier file) {
			Optional<Resource> found = all.getResource(file);
			if (found.isPresent() && servers(found.get()) && !copy(file, found.get())) server = true;
			return found;
		}

		/** Minecraft names every pack a server sends this way. */
		private static boolean servers(Resource r) {
			return r.sourcePackId().startsWith("server/");
		}

		/** Many packs bring Minecraft's own letters along unchanged. */
		private boolean copy(Identifier file, Resource theirs) {
			for (Resource r : all.getResourceStack(file)) {
				if (servers(r)) continue;
				try (var a = r.open(); var b = theirs.open()) {
					if (java.util.Arrays.equals(a.readAllBytes(), b.readAllBytes())) return true;
				} catch (IOException e) {
					return false;
				}
			}
			return false;
		}

		@Override
		public Set<String> getNamespaces() {
			return all.getNamespaces();
		}

		@Override
		public List<Resource> getResourceStack(Identifier file) {
			return all.getResourceStack(file);
		}

		@Override
		public Map<Identifier, Resource> listResources(String directory, Selector selector) {
			return all.listResources(directory, selector);
		}

		@Override
		public Map<Identifier, List<Resource>> listResourceStacks(String directory, Selector selector) {
			return all.listResourceStacks(directory, selector);
		}

		@Override
		public Stream<PackResources> listPacks() {
			return all.listPacks();
		}
	}
}
