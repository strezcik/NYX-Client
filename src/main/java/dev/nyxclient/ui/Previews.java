package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Pictures inside item tooltips: what a shulker box holds and what a map shows. */
public final class Previews {
	private record Box(List<ItemStack> items) implements TooltipComponent {
	}

	private record MapImage(MapId id, MapItemSavedData data) implements TooltipComponent {
	}

	private Previews() {
	}

	public static void init() {
		ClientTooltipComponentCallback.EVENT.register(c -> switch (c) {
			case Box b -> new BoxView(b.items);
			case MapImage m -> new MapView(m);
			default -> null;
		});
	}

	public static Optional<TooltipComponent> of(ItemStack stack) {
		if (!Modules.PREVIEWS.enabled()) return Optional.empty();
		ItemContainerContents held = stack.get(DataComponents.CONTAINER);
		if (Modules.PREVIEW_BOXES.get() && held != null && held.nonEmptyItems().iterator().hasNext()) {
			NonNullList<ItemStack> items = NonNullList.withSize(Math.max(27, held.size()), ItemStack.EMPTY);
			held.copyInto(items);
			return Optional.of(new Box(items));
		}
		MapId id = stack.get(DataComponents.MAP_ID);
		var level = Minecraft.getInstance().level;
		if (Modules.PREVIEW_MAPS.get() && id != null && level != null) {
			MapItemSavedData data = level.getMapData(id);
			if (data != null) return Optional.of(new MapImage(id, data));
		}
		return Optional.empty();
	}

	private record BoxView(List<ItemStack> items) implements ClientTooltipComponent {
		@Override
		public int getHeight(Font font) {
			return (items.size() + 8) / 9 * 18 + 4;
		}

		@Override
		public int getWidth(Font font) {
			return 9 * 18 - 1;
		}

		@Override
		public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
			for (int i = 0; i < items.size(); i++) {
				int sx = x + i % 9 * 18, sy = y + 2 + i / 9 * 18;
				Glass.fill(g, sx, sy, 17, 17, 3, Anim.white(0.07f));
				g.item(items.get(i), sx, sy);
				g.itemDecorations(font, items.get(i), sx, sy);
			}
		}
	}

	private record MapView(MapImage map) implements ClientTooltipComponent {
		private static final int SIZE = 96;

		@Override
		public int getHeight(Font font) {
			return SIZE + 4;
		}

		@Override
		public int getWidth(Font font) {
			return SIZE;
		}

		@Override
		public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
			MapRenderState state = new MapRenderState();
			Minecraft.getInstance().getMapRenderer().extractRenderState(map.id, map.data, state);
			g.pose().pushMatrix();
			g.pose().translate(x, y + 2);
			g.pose().scale(SIZE / 128f, SIZE / 128f);
			g.map(state);
			g.pose().popMatrix();
		}
	}
}
