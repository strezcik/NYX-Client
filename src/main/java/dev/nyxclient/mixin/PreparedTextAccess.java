package dev.nyxclient.mixin;

import java.util.List;
import net.minecraft.client.gui.font.TextRenderable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.client.gui.Font$PreparedTextBuilder")
public interface PreparedTextAccess {
	@Accessor("glyphs")
	List<TextRenderable.Styled> nyx$glyphs();
}
