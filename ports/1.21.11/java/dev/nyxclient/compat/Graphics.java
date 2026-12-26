package dev.nyxclient.compat;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The later names of what GuiGraphics can draw. */
public interface Graphics {
	private GuiGraphics nyx$g() {
		return (GuiGraphics) this;
	}

	default void text(Font font, String text, int x, int y, int color, boolean shadow) {
		nyx$g().drawString(font, text, x, y, color, shadow);
	}

	default void text(Font font, String text, int x, int y, int color) {
		nyx$g().drawString(font, text, x, y, color);
	}

	default void text(Font font, Component text, int x, int y, int color, boolean shadow) {
		nyx$g().drawString(font, text, x, y, color, shadow);
	}

	default void text(Font font, Component text, int x, int y, int color) {
		nyx$g().drawString(font, text, x, y, color);
	}

	default void text(Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
		nyx$g().drawString(font, text, x, y, color, shadow);
	}

	default void text(Font font, FormattedCharSequence text, int x, int y, int color) {
		nyx$g().drawString(font, text, x, y, color);
	}

	default void centeredText(Font font, String text, int x, int y, int color) {
		nyx$g().drawCenteredString(font, text, x, y, color);
	}

	default void centeredText(Font font, Component text, int x, int y, int color) {
		nyx$g().drawCenteredString(font, text, x, y, color);
	}

	default void item(ItemStack stack, int x, int y) {
		nyx$g().renderItem(stack, x, y);
	}

	default void fakeItem(ItemStack stack, int x, int y) {
		nyx$g().renderFakeItem(stack, x, y);
	}

	default void itemDecorations(Font font, ItemStack stack, int x, int y) {
		nyx$g().renderItemDecorations(font, stack, x, y);
	}

	default void itemDecorations(Font font, ItemStack stack, int x, int y, String count) {
		nyx$g().renderItemDecorations(font, stack, x, y, count);
	}

	default void entity(EntityRenderState state, float scale, Vector3f offset, Quaternionf turn, Quaternionf camera, int x0, int y0, int x1, int y1) {
		nyx$g().submitEntityRenderState(state, scale, offset, turn, camera, x0, y0, x1, y1);
	}

	default void skin(PlayerModel model, Identifier skin, float scale, float xRot, float yRot, float pivotY, int x0, int y0, int x1, int y1) {
		nyx$g().submitSkinRenderState(model, skin, scale, xRot, yRot, pivotY, x0, y0, x1, y1);
	}

	default void map(MapRenderState state) {
		nyx$g().submitMapRenderState(state);
	}
}
