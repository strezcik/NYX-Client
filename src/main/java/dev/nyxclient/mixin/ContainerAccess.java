package dev.nyxclient.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContainerAccess {
	@Accessor("leftPos")
	int nyx$left();

	@Accessor("topPos")
	int nyx$top();

	@Accessor("imageWidth")
	int nyx$width();

	@Accessor("imageHeight")
	int nyx$height();
}
