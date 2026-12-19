package dev.nyxclient.mixin;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where the vanilla world and server lists would go back to, so Nyx's versions go back there too. */
public final class ScreenParents {
	private ScreenParents() {
	}

	@Mixin(SelectWorldScreen.class)
	public interface Worlds {
		@Accessor("lastScreen")
		Screen nyx$parent();
	}

	@Mixin(JoinMultiplayerScreen.class)
	public interface Servers {
		@Accessor("lastScreen")
		Screen nyx$parent();
	}
}
