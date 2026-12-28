package dev.nyxclient.mixin;

import com.mojang.blaze3d.font.GlyphProvider;
import dev.nyxclient.ui.text.PackFonts;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.llamalad7.mixinextras.sugar.Local;

/** Finds out which letters come from the server's resource pack. */
@Mixin(FontManager.class)
abstract class FontManagerMixin {
	@Shadow
	@Final
	private Map<Identifier, FontSet> fontSets;

	@ModifyVariable(method = "safeLoad", at = @At("HEAD"), argsOnly = true)
	private ResourceManager nyx$watch(ResourceManager files) {
		return new PackFonts.Watched(files);
	}

	@Inject(method = "safeLoad", at = @At("RETURN"), cancellable = true)
	private void nyx$loaded(CallbackInfoReturnable<CompletableFuture<Optional<GlyphProvider>>> cir, @Local(argsOnly = true) ResourceManager files) {
		cir.setReturnValue(cir.getReturnValue().thenApply(p -> {
			p.ifPresent(provider -> PackFonts.loaded(provider, files));
			return p;
		}));
	}

	@Inject(method = {"apply", "updateOptions"}, at = @At("TAIL"))
	private void nyx$use(CallbackInfo ci) {
		if (fontSets.get(Minecraft.DEFAULT_FONT) instanceof FontSetAccess set) PackFonts.use(set.nyx$providers());
	}
}
