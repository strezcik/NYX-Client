package dev.nyxclient.ui;

import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen;
import net.minecraft.client.gui.screens.inventory.CartographyTableScreen;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.gui.screens.inventory.AbstractMountInventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import dev.nyxclient.mixin.ContainerAccess;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;
import dev.nyxclient.mixin.TextStateAccess;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Restyles vanilla screens without rewriting them: their widget sprites, background textures and
 * text are swapped for Nyx glass and type as they are drawn. Layout and behaviour stay vanilla's.
 */
public final class VanillaStyle {
	/** Size of vanilla's 9-unit line in Inter: caps and x-height land where the pixel font has them. */
	private static final float TEXT_SIZE = 10.2f;
	/** Chat lines sit 9 units apart, tighter than menus; they use a smaller size there. */
	public static float textSize = TEXT_SIZE;
	/** True while a vanilla menu screen is drawing (set around the screen's render pass). */
	public static boolean active;
	/** True while the hotbar and its decorations are drawing. */
	public static boolean hud;
	private static final Anim HOTBAR_X = new Anim(22f, Float.NaN);
	/** Creative grid glide after a scroll, in units: rows slide the last step instead of jumping. */
	public static final Anim CREATIVE_Y = new Anim(14f, 0f);

	/** The container being drawn, when it is one Nyx redraws (its panel is only slots). */
	private static @org.jspecify.annotations.Nullable AbstractContainerScreen<?> container;

	private static final Map<Long, Anim> HOVER = new HashMap<>();
	private static float trackX;

	private VanillaStyle() {
	}

	/** Menus get the Nyx look; chat, books, signs and special-purpose containers keep vanilla's. */
	public static boolean enabled() {
		return Modules.INTERFACE.titleScreen.get() && !StreamGuard.clean();
	}

	public static void begin(Screen screen) {
		// Every container gets a glass panel; what its art carried (arrows, gauges, frames) is redrawn in containerPanel.
		container = screen instanceof AbstractContainerScreen<?> c ? c : null;
		active = styles(screen);
	}

	/** A slot of the creative item grid (not the player's inventory shown on the inventory tab). */
	public static boolean isGridSlot(Slot slot) {
		return slot.getClass().getSimpleName().equals("CustomCreativeSlot");
	}

	/** True when the creative screen shows a scrolling item grid that Nyx draws itself. */
	public static boolean creativeGrid(CreativeModeInventoryScreen s) {
		return enabled() && s.getMenu() instanceof CreativeModeInventoryScreen.ItemPickerMenu && !s.getMenu().slots.isEmpty() && isGridSlot(s.getMenu().slots.get(0));
	}

	/** Whether Nyx redraws this vanilla screen. */
	public static boolean styles(@org.jspecify.annotations.Nullable Screen screen) {
		return screen != null && enabled()
			&& !screen.getClass().getName().startsWith("dev.nyxclient");
	}

	/** Above 0 while a text box lays out its text: widths are then Inter's, so the caret sits where the letters are drawn. */
	public static int interWidths;

	/** Width of one character for vanilla's layout, in Inter when a text box is measuring. */
	public static float advance(int cp, Style style, float vanilla) {
		if (interWidths <= 0 || !Face.MEDIUM.has(cp) || !net.minecraft.network.chat.FontDescription.DEFAULT.equals(style.getFont())) return vanilla;
		return Text.advance(face(style), textSize, new int[] {cp}, 0, 1);
	}

	private static @org.jspecify.annotations.Nullable Screen settling;
	private static final Anim SETTLE = new Anim(14f, 1f);

	/** A new screen eases into place from slightly larger, and out of the night sky outside a world. */
	public static void settle(GuiGraphicsExtractor g, Screen screen) {
		if (StreamGuard.clean()) {
			g.pose().pushMatrix();
			return;
		}
		if (screen != settling) {
			settling = screen;
			boolean animate = active && Modules.INTERFACE.settle.get() && !(screen instanceof net.minecraft.client.gui.screens.ChatScreen);
			SETTLE.snap(animate ? 0f : 1f).to(1f);
		}
		float s = 1f + 0.035f * (1f - SETTLE.get()), cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f;
		g.pose().pushMatrix();
		g.pose().translate(cx, cy).scale(s, s).translate(-cx, -cy);
	}

	public static void settled(GuiGraphicsExtractor g) {
		g.pose().popMatrix();
		if (StreamGuard.clean()) return;
		float t = SETTLE.get();
		if (t >= 0.99f || Minecraft.getInstance().level != null || !Modules.INTERFACE.background.get().equals("Night sky")) return;
		g.nextStratum();
		Ui.push(g);
		Sky.draw(g, Ui.width(), Ui.height(), 1f - t);
		g.pose().popMatrix();
	}

	public static void end() {
		active = false;
		container = null;
	}

	/** Smooth hover for a widget, keyed by where it is (vanilla sprites carry no identity). */
	private static float hover(int kind, int x, int y, int w, int h, boolean on) {
		long key = ((long) kind << 56) ^ ((long) (x & 0x3FFF) << 42) ^ ((long) (y & 0x3FFF) << 28) ^ ((long) (w & 0x3FFF) << 14) ^ (h & 0x3FFF);
		if (HOVER.size() > 2048) HOVER.clear();
		return HOVER.computeIfAbsent(key, k -> new Anim(16f, on ? 1f : 0f)).to(on ? 1f : 0f).get();
	}

	private static int white(float a) {
		return Anim.white(Anim.clamp01(a));
	}

	/** Draws a vanilla GUI sprite in Nyx style; false hands it back to vanilla. */
	public static boolean sprite(GuiGraphicsExtractor g, Identifier id, int x, int y, int w, int h, int color) {
		if (hud && "minecraft".equals(id.getNamespace())) return hudSprite(g, id.getPath(), x, y, w, h, (color >>> 24) / 255f);
		if (!active || !"minecraft".equals(id.getNamespace())) return false;
		float a = (color >>> 24) / 255f;
		String p = id.getPath();
		switch (p) {
			case "widget/button", "widget/button_highlighted", "widget/button_disabled" -> {
				float r = Math.min(h / 2f, 10f);
				if (p.endsWith("disabled")) {
					Glass.fill(g, x, y, w, h, r, white(a * 0.03f));
					Glass.stroke(g, x, y, w, h, r, white(a * 0.08f));
				} else {
					float hv = hover(1, x, y, w, h, p.endsWith("highlighted"));
					Glass.fill(g, x, y, w, h, r, white(a * (0.07f + 0.08f * hv)));
					Glass.stroke(g, x, y, w, h, r, white(a * (0.17f + 0.22f * hv)));
				}
			}
			case "widget/text_field", "widget/text_field_highlighted" -> {
				float f = hover(2, x, y, w, h, p.endsWith("highlighted"));
				Glass.fill(g, x, y, w, h, 5, Anim.alpha(a * 0.35f) << 24);
				Glass.fill(g, x, y, w, h, 5, white(a * 0.035f));
				Glass.stroke(g, x, y, w, h, 5, white(a * (0.14f + 0.34f * f)));
			}
			case "widget/slider", "widget/slider_highlighted" -> {
				float hv = hover(3, x, y, w, h, p.endsWith("highlighted"));
				Glass.fill(g, x, y, w, h, h / 2f, white(a * (0.05f + 0.04f * hv)));
				Glass.stroke(g, x, y, w, h, h / 2f, white(a * (0.14f + 0.16f * hv)));
				trackX = x;
			}
			case "widget/slider_handle", "widget/slider_handle_highlighted" -> {
				float hv = hover(4, x, y, w, h, p.endsWith("highlighted"));
				// The filled part of the track, up to the knob.
				float fx = trackX + 3, fw = x + w / 2f - fx;
				if (fw > 0) Glass.fill(g, fx, y + 3, fw, h - 6, (h - 6) / 2f, white(a * (0.1f + 0.05f * hv)));
				// See-through, so the label drawn over it stays readable.
				Glass.fill(g, x + 1, y + 3, w - 2, h - 6, (w - 2) / 2f, white(a * (0.26f + 0.12f * hv)));
				Glass.stroke(g, x + 1, y + 3, w - 2, h - 6, (w - 2) / 2f, white(a * (0.6f + 0.3f * hv)));
			}
			case "widget/checkbox", "widget/checkbox_highlighted", "widget/checkbox_selected", "widget/checkbox_selected_highlighted" -> {
				float hv = hover(5, x, y, w, h, p.endsWith("highlighted"));
				float on = hover(6, x, y, w, h, p.contains("selected"));
				float r = Math.min(w, h) * 0.28f;
				Glass.fill(g, x, y, w, h, r, white(a * (0.05f + 0.05f * hv) * (1f - on)));
				Glass.stroke(g, x, y, w, h, r, white(a * (0.3f + 0.25f * hv) * (1f - on)));
				if (on > 0.01f) {
					Glass.fill(g, x, y, w, h, r, Palette.accent(a * on * (0.9f + 0.1f * hv)));
					Text.icon(g, '', h * 0.72f, x + w / 2f, y + h / 2f, Anim.alpha(a * on) << 24 | 0x0B0B0E);
				}
			}
			case "widget/tab", "widget/tab_highlighted", "widget/tab_selected", "widget/tab_selected_highlighted" -> {
				float hv = hover(7, x, y, w, h, p.endsWith("highlighted"));
				float sel = hover(8, x, y, w, h, p.contains("selected"));
				float ih = h - 10;
				Glass.fill(g, x + 3, y + 6, w - 6, ih, ih / 2f, white(a * (0.05f * hv + 0.09f * sel)));
				Glass.stroke(g, x + 3, y + 6, w - 6, ih, ih / 2f, white(a * (0.1f * hv + 0.24f * sel)));
			}
			default -> {
				if (!p.startsWith("container/creative_inventory/tab_")) return false;
				// Creative tabs sit clear of the panel (the art reaches 4 units into it); the selected
				// one is lit, with a short line on its outer side, clear of the item icon.
				boolean top = p.contains("_top_"), sel = p.contains("_selected_");
				float th = 26, ty = top ? y + 1 : y + 5;
				if (sel) {
					Glass.fill(g, x + 1, ty, 24, th, 6, Anim.alpha(a * 0.92f) << 24 | 0x1A1A1F);
					Glass.fill(g, x + 1, ty, 24, th, 6, white(a * 0.06f));
					Glass.stroke(g, x + 1, ty, 24, th, 6, white(a * 0.5f));
					Glass.fill(g, x + 8, top ? ty + 2.5f : ty + th - 4.5f, 10, 2, 1, white(a * 0.95f));
				} else {
					Glass.fill(g, x + 1, ty, 24, th, 6, Anim.alpha(a * 0.75f) << 24 | 0x09090B);
					Glass.stroke(g, x + 1, ty, 24, th, 6, white(a * 0.08f));
				}
			}
			case "widget/scroller" -> Glass.fill(g, x + w / 2f - 1.5f, y + 1, 3, h - 2, 1.5f, white(a * 0.38f));
			case "widget/scroller_background" -> Glass.fill(g, x + w / 2f - 1.5f, y, 3, h, 1.5f, white(a * 0.06f));
			case "widget/page_forward", "widget/page_forward_highlighted", "widget/page_backward", "widget/page_backward_highlighted" -> {
				float hv = hover(10, x, y, w, h, p.endsWith("highlighted"));
				Text.icon(g, p.contains("forward") ? ARROW : '\ue048', 12, x + w / 2f, y + h / 2f, white(a * (0.55f + 0.45f * hv)));
			}
			case "container/anvil/text_field", "container/anvil/text_field_disabled" -> {
				Glass.fill(g, x, y, w, h, 4, Anim.alpha(a * 0.4f) << 24);
				Glass.stroke(g, x, y, w, h, 4, white(a * (p.endsWith("disabled") ? 0.06f : 0.2f)));
			}
			case "container/stonecutter/recipe", "container/stonecutter/recipe_highlighted", "container/stonecutter/recipe_selected",
				"container/loom/pattern", "container/loom/pattern_highlighted", "container/loom/pattern_selected",
				"container/beacon/button", "container/beacon/button_highlighted", "container/beacon/button_selected", "container/beacon/button_disabled",
				"container/enchanting_table/enchantment_slot", "container/enchanting_table/enchantment_slot_highlighted",
				"container/enchanting_table/enchantment_slot_disabled" -> {
				float hv = hover(9, x, y, w, h, p.endsWith("highlighted"));
				float sel = p.endsWith("selected") ? 1f : 0f;
				float dim = p.endsWith("disabled") ? 0.4f : 1f;
				float r = Math.min(5f, Math.min(w, h) / 3f);
				Glass.fill(g, x + 0.5f, y + 0.5f, w - 1, h - 1, r, white(a * dim * (0.06f + 0.08f * hv + 0.16f * sel)));
				Glass.stroke(g, x + 0.5f, y + 0.5f, w - 1, h - 1, r, white(a * dim * (0.1f + 0.2f * hv + 0.4f * sel)));
			}
			case "container/stonecutter/scroller", "container/loom/scroller", "container/villager/scroller", "container/creative_inventory/scroller",
				"container/stonecutter/scroller_disabled", "container/loom/scroller_disabled", "container/villager/scroller_disabled",
				"container/creative_inventory/scroller_disabled" ->
				Glass.fill(g, x + w / 2f - 2, y, 4, h, 2, white(a * (p.endsWith("disabled") ? 0.15f : 0.55f)));
			case "container/beacon/confirm" -> Text.icon(g, CHECK, 12, x + w / 2f, y + h / 2f, white(a * 0.9f));
			case "container/beacon/cancel" -> Text.icon(g, CROSS, 12, x + w / 2f, y + h / 2f, white(a * 0.9f));
			case "container/villager/trade_arrow", "container/villager/trade_arrow_out_of_stock" ->
				Text.icon(g, ARROW, 10, x + w / 2f, y + h / 2f, white(a * (p.endsWith("stock") ? 0.2f : 0.6f)));
			case "container/villager/experience_bar_background" -> Glass.fill(g, x, y + 1, w, 3, 1.5f, white(a * 0.1f));
			case "container/slot" -> {
				Glass.fill(g, x, y, w, h, 4, white(a * 0.055f));
				Glass.stroke(g, x, y, w, h, 4, white(a * 0.07f));
			}
			case "container/crafter/disabled_slot" -> {
				Glass.fill(g, x, y, w, h, 4, Anim.alpha(a * 0.6f) << 24);
				Text.icon(g, CROSS, 10, x + w / 2f, y + h / 2f, white(a * 0.3f));
			}
			case "container/slot_highlight_back" -> Glass.fill(g, x + 4, y + 4, 16, 16, 3, white(a * 0.16f));
			case "container/slot_highlight_front" -> Glass.stroke(g, x + 4, y + 4, 16, 16, 3, white(a * 0.28f));
			case "toast/advancement", "toast/recipe", "toast/system", "toast/tutorial", "toast/now_playing" -> {
				Glass.fill(g, x, y, w, h, 8, Anim.alpha(a * 0.93f) << 24 | 0x0D0D10);
				Glass.stroke(g, x, y, w, h, 8, white(a * 0.18f));
			}
			case "tooltip/background" -> Glass.fill(g, x + 8, y + 8, w - 16, h - 16, 5, Anim.alpha(a * 0.94f) << 24 | 0x0D0D10);
			case "tooltip/frame" -> Glass.stroke(g, x + 8, y + 8, w - 16, h - 16, 5, white(a * 0.2f));
		}
		return true;
	}

	/** The hotbar: a dark glass bar of nine wells; the selection glides between them. */
	private static boolean hudSprite(GuiGraphicsExtractor g, String p, int x, int y, int w, int h, float a) {
		switch (p) {
			case "hud/hotbar" -> {
				Glass.glow(g, x, y + 2, w, h, 7, 10, Anim.alpha(a * 0.35f) << 24);
				Glass.fill(g, x, y, w, h, 7, Anim.alpha(a * 0.62f) << 24 | 0x0B0B0E);
				Glass.stroke(g, x, y, w, h, 7, white(a * 0.14f));
				for (int i = 0; i < 9; i++) Glass.fill(g, x + 3 + i * 20, y + 3, 16, 16, 4, white(a * 0.035f));
			}
			case "hud/hotbar_selection" -> {
				float target = x + 1;
				if (Float.isNaN(HOTBAR_X.get())) HOTBAR_X.snap(target);
				float sx = HOTBAR_X.to(target).get();
				Glass.fill(g, sx, y + 1, 22, 22, 6, white(a * 0.1f));
				Glass.stroke(g, sx, y + 1, 22, 22, 6, white(a * 0.85f));
			}
			case "hud/hotbar_offhand_left", "hud/hotbar_offhand_right" -> {
				float ox = p.endsWith("left") ? x + 2 : x + 5;
				Glass.fill(g, ox, y + 1, 22, 22, 7, Anim.alpha(a * 0.62f) << 24 | 0x0B0B0E);
				Glass.stroke(g, ox, y + 1, 22, 22, 7, white(a * 0.14f));
			}
			case "hud/experience_bar_background" -> Glass.fill(g, x, y + 1, w, 3, 1.5f, Anim.alpha(a * 0.55f) << 24 | 0x0B0B0E);
			default -> {
				return false;
			}
		}
		return true;
	}

	/** Draws a vanilla background texture in Nyx style; false hands it back to vanilla. */
	public static boolean texture(GuiGraphicsExtractor g, Identifier id, int x, int y, int w, int h) {
		if (!active || !"minecraft".equals(id.getNamespace())) return false;
		boolean inWorld = Minecraft.getInstance().level != null;
		if (container != null && id.getPath().startsWith("textures/gui/container/")) {
			ContainerAccess c = (ContainerAccess) container;
			// Chests blit their art in two pieces; draw the whole panel once, on the first.
			if (x == c.nyx$left() && y == c.nyx$top()) containerPanel(g, c, id.getPath());
			return true;
		}
		switch (id.getPath()) {
			// Over the sky only a light veil; over the world enough to read on.
			case "textures/gui/menu_background.png", "textures/gui/inworld_menu_background.png" ->
				Glass.fill(g, x, y, w, h, 0, Anim.alpha(inWorld ? 0.6f : 0.2f) << 24);
			case "textures/gui/book.png" -> {
				// The page inside the 192 x 192 art.
				Glass.glow(g, x + 20, y + 5, 146, 180, 10, 20, Anim.alpha(0.5f) << 24);
				Glass.fill(g, x + 20, y + 1, 146, 180, 10, Anim.alpha(0.95f) << 24 | 0x0D0D10);
				Glass.stroke(g, x + 20, y + 1, 146, 180, 10, white(0.16f));
			}
			case "textures/gui/menu_list_background.png", "textures/gui/inworld_menu_list_background.png",
				"textures/gui/tab_header_background.png" -> Glass.fill(g, x, y, w, h, 0, Anim.alpha(0.22f) << 24);
			case "textures/gui/header_separator.png", "textures/gui/inworld_header_separator.png",
				"textures/gui/footer_separator.png", "textures/gui/inworld_footer_separator.png" ->
				Glass.fill(g, x, y + h / 2f - 0.25f, w, 0.5f, 0, white(0.14f));
			default -> {
				return false;
			}
		}
		return true;
	}

	/** A glass panel with a rounded well under every slot, plus what the art used to carry. */
	private static void containerPanel(GuiGraphicsExtractor g, ContainerAccess c, String art) {
		int l = c.nyx$left(), t = c.nyx$top(), w = c.nyx$width(), h = c.nyx$height();
		Glass.glow(g, l, t + 4, w, h, 10, 20, Anim.alpha(0.5f) << 24);
		Glass.fill(g, l, t, w, h, 10, Anim.alpha(0.95f) << 24 | 0x0D0D10);
		Glass.stroke(g, l, t, w, h, 10, white(0.16f));
		boolean grid = container instanceof CreativeModeInventoryScreen cs && creativeGrid(cs);
		for (Slot s : container.getMenu().slots) {
			if (!s.isActive() || grid && isGridSlot(s)) continue;
			Glass.fill(g, l + s.x - 1, t + s.y - 1, 18, 18, 4, white(0.055f));
			Glass.stroke(g, l + s.x - 1, t + s.y - 1, 18, 18, 4, white(0.07f));
		}
		if (container instanceof InventoryScreen) {
			// The player preview frame and the 2x2 crafting arrow.
			Glass.fill(g, l + 26, t + 8, 51, 72, 6, Anim.alpha(0.55f) << 24);
			Glass.stroke(g, l + 26, t + 8, 51, 72, 6, white(0.08f));
			Text.icon(g, '\ue049', 9, l + 143, t + 36, white(0.45f));
		} else if (container instanceof CraftingScreen) {
			arrow(g, l + 101, t + 43);
		} else if (container instanceof AbstractFurnaceScreen<?>) {
			arrow(g, l + 91, t + 42);
			Text.icon(g, FLAME, 13, l + 63, t + 43, white(0.18f));
		} else if (container instanceof AnvilScreen) {
			Text.icon(g, PLUS, 12, l + 59.5f, t + 55, white(0.35f));
			arrow(g, l + 113, t + 55);
		} else if (container instanceof SmithingScreen) {
			arrow(g, l + 79, t + 56);
		} else if (container instanceof GrindstoneScreen) {
			arrow(g, l + 106, t + 41.5f);
		} else if (container instanceof CartographyTableScreen) {
			arrow(g, l + 49, t + 41.5f);
			well(g, l + 67, t + 13, 66, 66);
		} else if (container instanceof StonecutterScreen) {
			well(g, l + 51, t + 13, 66, 56);
			track(g, l + 125, t + 15, 56);
		} else if (container instanceof LoomScreen) {
			well(g, l + 59, t + 12, 58, 58);
			track(g, l + 125, t + 13, 56);
		} else if (container instanceof BrewingStandScreen) {
			Glass.fill(g, l + 60, t + 44, 18, 4, 2, white(0.08f));
			Glass.fill(g, l + 100, t + 16, 3, 28, 1.5f, white(0.08f));
		} else if (container instanceof MerchantScreen) {
			well(g, l + 4, t + 16, 98, 144);
		} else if (container instanceof AbstractMountInventoryScreen<?>) {
			well(g, l + 26, t + 18, 52, 52);
		} else if (container instanceof CreativeModeInventoryScreen) {
			track(g, l + 181, t + 18, 112);
			if (art.endsWith("tab_item_search.png")) {
				Glass.fill(g, l + 80, t + 4, 89, 12, 4, Anim.alpha(0.4f) << 24);
				Glass.stroke(g, l + 80, t + 4, 89, 12, 4, white(0.14f));
			} else if (art.endsWith("tab_inventory.png")) {
				well(g, l + 73, t + 6, 32, 43);
			}
		}
	}

	private static final char ARROW = '\ue049', FLAME = '\ue0d2', PLUS = '\ue13d', CHECK = '\ue06c', CROSS = '\ue1b2';

	/** The empty "makes" arrow between inputs and output; progress fills it in white. */
	private static void arrow(GuiGraphicsExtractor g, float cx, float cy) {
		Text.icon(g, ARROW, 16, cx, cy, white(0.18f));
	}

	/** A darker sunken area (previews, recipe and trade lists). */
	private static void well(GuiGraphicsExtractor g, float x, float y, float w, float h) {
		Glass.fill(g, x, y, w, h, 6, Anim.alpha(0.5f) << 24);
		Glass.stroke(g, x, y, w, h, 6, white(0.08f));
	}

	/** A thin scrollbar groove, centred on cx. */
	private static void track(GuiGraphicsExtractor g, float cx, float y, float h) {
		Glass.fill(g, cx - 2, y, 4, h, 2, white(0.06f));
	}

	/** Sprites drawn partially (progress arrows, flames, gauges, xp bars). */
	public static boolean partial(GuiGraphicsExtractor g, Identifier id, int sw, int sh, int u, int v, int x, int y, int w, int h) {
		if (hud && id.getPath().equals("hud/experience_bar_progress")) {
			Glass.fill(g, x, y + 1, w, 3, 1.5f, white(0.9f));
			return true;
		}
		if (!active || container == null || !"minecraft".equals(id.getNamespace())) return false;
		String p = id.getPath();
		if (p.endsWith("/burn_progress")) {
			g.enableScissor(x, y, x + w, y + h);
			Text.icon(g, ARROW, 16, x + 12 - u, y + 8, white(0.95f));
			g.disableScissor();
		} else if (p.endsWith("/lit_progress")) {
			g.enableScissor(x, y, x + w, y + h);
			Text.icon(g, FLAME, 13, x + 7, y - v + 7, white(0.95f));
			g.disableScissor();
		} else if (p.equals("container/brewing_stand/fuel_length")) {
			Glass.fill(g, x, y, w, h, 2, white(0.9f));
		} else if (p.equals("container/brewing_stand/brew_progress")) {
			Glass.fill(g, x + 3, y, 3, h, 1.5f, white(0.9f));
		} else if (p.equals("container/villager/experience_bar_current")) {
			Glass.fill(g, x, y + 1, w, 3, 1.5f, white(0.9f));
		} else if (p.equals("container/villager/experience_bar_result")) {
			Glass.fill(g, x, y + 1, w, 3, 1.5f, white(0.4f));
		} else if (p.endsWith("/chest_slots")) {
			// The slot wells already cover these.
		} else {
			return false;
		}
		return true;
	}

	/**
	 * Draws a line of vanilla screen text in Inter. Letters are spaced so the line spans exactly
	 * the width vanilla measured, so centring, carets and selections still line up.
	 * False when the line has a character Inter lacks: vanilla draws it then.
	 */
	public static boolean text(GuiRenderState rs, GuiTextRenderState state) {
		if (!active) return false;
		TextStateAccess s = (TextStateAccess) (Object) state;
		if (s.nyx$backgroundColor() != 0) return false;
		IntArrayList cps = new IntArrayList();
		List<Style> styles = new ArrayList<>();
		boolean ok = s.nyx$text().accept((index, style, cp) -> {
			// Lines with icons or effects go the long way: vanilla places them, Letter swaps what Inter has.
			if (!Face.MEDIUM.has(cp) || style.isItalic() || style.isUnderlined() || style.isStrikethrough() || style.isObfuscated()
				|| !net.minecraft.network.chat.FontDescription.DEFAULT.equals(style.getFont())) return false;
			cps.add(cp);
			styles.add(style);
			return true;
		});
		if (!ok) return false;
		int n = cps.size();
		if (n == 0) return true;
		int[] arr = cps.toIntArray();

		float natural = 0;
		for (int i = 0; i < n; ) {
			int j = runEnd(styles, i);
			natural += Text.advance(face(styles.get(i)), textSize, arr, i, j);
			i = j;
		}
		Font font = s.nyx$font();
		float target = font.width(s.nyx$text()) - 1;
		float extra = n > 1 ? (target - natural) / (n - 1) : 0;
		// Past this the spacing would show; stay natural and centre on vanilla's box instead.
		float clamped = Math.max(-0.5f, Math.min(0.3f, extra));
		float size = textSize;
		// Still wider than vanilla's box: shrink the line instead of letting it spill over the edge.
		if (natural + clamped * (n - 1) > target + 0.5f && target > 0) {
			size = textSize * target / natural;
			natural = target;
			clamped = 0;
		}
		// Chat lines all start at the same place.
		float pen = s.nyx$x() + (NyxChat.drawing != null ? 0 : (target - natural - clamped * (n - 1)) / 2f);
		// A label wider than its clip is one vanilla slides back and forth (long button text):
		// fit it inside the clip with room on both sides, centred, instead.
		if (state.scissor != null && target > state.scissor.width() - 4 && state.pose.m00() == 1f) {
			float room = state.scissor.width() - 6;
			size = size * room / natural;
			natural = room;
			clamped = 0;
			pen = state.scissor.left() + 3;
		}
		float scale = (float) Minecraft.getInstance().getWindow().getGuiScale();
		float baseline = Math.round((s.nyx$y() + 7f) * scale) / scale;
		int base = s.nyx$color();
		for (int i = 0; i < n; ) {
			int j = runEnd(styles, i);
			Style st = styles.get(i);
			int argb = readable(st.getColor() != null ? (base & 0xFF000000) | st.getColor().getValue() : base);
			pen = Text.run(rs, state.pose, state.scissor, face(st), size, arr, i, j, pen, baseline, argb, clamped);
			i = j;
		}
		return true;
	}

	/** Text colours meant for vanilla's light panels would vanish on Nyx's dark glass: lift them. */
	private static int readable(int argb) {
		int r = argb >> 16 & 0xFF, gr = argb >> 8 & 0xFF, b = argb & 0xFF;
		return r * 299 + gr * 587 + b * 114 < 70_000 ? (argb & 0xFF000000) | 0xE8E8EC : argb;
	}

	private static int runEnd(List<Style> styles, int from) {
		Style st = styles.get(from);
		int j = from + 1;
		while (j < styles.size() && sameLook(styles.get(j), st)) j++;
		return j;
	}

	private static boolean sameLook(Style a, Style b) {
		return a.isBold() == b.isBold() && java.util.Objects.equals(a.getColor(), b.getColor());
	}

	private static Face face(Style style) {
		return style.isBold() ? Face.SEMIBOLD : Face.MEDIUM;
	}

	/** Three dots breathing in turn: Nyx's "working on it". */
	public static void dots(GuiGraphicsExtractor g, float cx, float cy, float size, float alpha) {
		float time = Sky.seconds();
		for (int i = 0; i < 3; i++) {
			float p = 0.5f + 0.5f * (float) Math.sin(time * 5f - i * 0.9f);
			float s = size * (0.7f + 0.3f * p);
			float x = cx + (i - 1) * size * 2.2f;
			Glass.fill(g, x - s / 2f, cy - s / 2f, s, s, s / 2f, white(alpha * (0.3f + 0.7f * p)));
		}
	}

	/** A slim rounded progress bar. */
	public static void bar(GuiGraphicsExtractor g, float x, float y, float w, float h, float progress, float alpha) {
		Glass.fill(g, x, y, w, h, h / 2f, white(alpha * 0.12f));
		float fw = Math.max(h, w * Anim.clamp01(progress));
		Glass.fill(g, x, y, fw, h, h / 2f, white(alpha * 0.9f));
	}
}
