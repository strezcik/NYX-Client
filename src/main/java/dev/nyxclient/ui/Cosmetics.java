package dev.nyxclient.ui;

import org.joml.Vector3f;
import org.joml.Vector2f;
import org.joml.Quaternionf;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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

	/** Entity number of the figure in the settings; no real one is ever negative. */
	public static final int PREVIEW = Integer.MIN_VALUE;

	/** You with everything on, turning slowly so the back shows too. */
	public static void preview(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
		Glass.fill(g, x, y, w, h, 8, Anim.white(a * 0.04f));
		Glass.stroke(g, x, y, w, h, 8, Anim.white(a * 0.1f));
		if (a < 0.6f) return;
		var state = new AvatarRenderState();
		state.entityType = EntityTypes.PLAYER;
		state.id = PREVIEW;
		state.skin = cape(ProfileCard.skin());
		state.boundingBoxWidth = 0.6f;
		state.boundingBoxHeight = 1.8f;
		state.ageInTicks = Sky.seconds() * 20;
		state.bodyRot = Sky.seconds() * 35 % 360;
		Vector2f p = g.pose().transformPosition(x + 4, y + 4, new Vector2f()), q = g.pose().transformPosition(x + w - 4, y + h - 4, new Vector2f());
		g.entity(state, (q.y - p.y) / 2.6f, new Vector3f(0, 0.95f, 0), new Quaternionf().rotateZ((float) Math.PI), null, (int) p.x, (int) p.y, (int) q.x, (int) q.y);
	}

	public static PlayerSkin withCape(PlayerSkin skin) {
		return Modules.COSMETICS.enabled() ? cape(skin) : skin;
	}

	private static PlayerSkin cape(PlayerSkin skin) {
		String cape = Modules.CAPE.get();
		if (cape.equals("Off")) return skin;
		if (LivingCape.NAMES.contains(cape)) {
			Identifier living = LivingCape.texture(cape);
			return new PlayerSkin(skin.body(), new ClientAsset.ResourceTexture(living, living), skin.elytra(), skin.model(), skin.secure());
		}
		Identifier id = Identifier.fromNamespaceAndPath(Nyx.ID, "cape/" + cape.toLowerCase(Locale.ROOT).replace(' ', '_'));
		return new PlayerSkin(skin.body(), new ClientAsset.ResourceTexture(id, id.withPath(p -> "textures/" + p + ".png")), skin.elytra(), skin.model(), skin.secure());
	}
}
