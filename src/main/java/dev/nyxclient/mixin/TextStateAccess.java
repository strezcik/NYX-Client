package dev.nyxclient.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What a queued line of vanilla text says and where, so Nyx can draw it instead. */
@Mixin(GuiTextRenderState.class)
public interface TextStateAccess {
	@Accessor("font")
	Font nyx$font();

	@Accessor("text")
	FormattedCharSequence nyx$text();

	@Accessor("x")
	int nyx$x();

	@Accessor("y")
	int nyx$y();

	@Accessor("color")
	int nyx$color();

	@Accessor("backgroundColor")
	int nyx$backgroundColor();
}
