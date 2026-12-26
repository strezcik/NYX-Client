package dev.nyxclient.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Window.class)
public interface WindowAccess {
	/** What the window is right now; if it differs from what it should be, Minecraft changes it before the next frame. */
	@Accessor("actuallyFullscreen")
	void nyx$actually(boolean on);
}
