package dev.nyxclient.mixin;

import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Nyx's pack menu draws Minecraft's own pack screen, which keeps doing the actual work. */
public final class PackAccess {
	private PackAccess() {
	}

	@Mixin(PackSelectionScreen.class)
	public interface Screen {
		@Accessor("model")
		PackSelectionModel nyx$model();

		@Accessor("packDir")
		Path nyx$folder();

		@Invoker("getPackIcon")
		Identifier nyx$icon(Pack pack);
	}

	@Mixin(PackSelectionModel.class)
	public interface Model {
		/** Strongest first. */
		@Accessor("selected")
		List<Pack> nyx$selected();

		@Accessor("unselected")
		List<Pack> nyx$unselected();
	}
}
