package dev.nyxclient.ui;

import dev.nyxclient.Nyx;
import dev.nyxclient.module.Modules;
import java.util.Locale;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

/** Nyx's own capes; the rest of what you can wear is in Accessories. */
public final class Cosmetics {
	private Cosmetics() {
	}

	public static PlayerSkin withCape(PlayerSkin skin) {
		String cape = Modules.CAPE.get();
		if (!Modules.COSMETICS.enabled() || cape.equals("Off")) return skin;
		if (LivingCape.NAMES.contains(cape)) {
			Identifier living = LivingCape.texture(cape);
			return new PlayerSkin(skin.body(), new ClientAsset.ResourceTexture(living, living), skin.elytra(), skin.model(), skin.secure());
		}
		Identifier id = Identifier.fromNamespaceAndPath(Nyx.ID, "cape/" + cape.toLowerCase(Locale.ROOT).replace(' ', '_'));
		return new PlayerSkin(skin.body(), new ClientAsset.ResourceTexture(id, id.withPath(p -> "textures/" + p + ".png")), skin.elytra(), skin.model(), skin.secure());
	}
}
