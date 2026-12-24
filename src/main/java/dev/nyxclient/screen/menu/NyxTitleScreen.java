package dev.nyxclient.screen.menu;

import dev.nyxclient.ui.Lang;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.realmsclient.RealmsMainScreen;
import dev.nyxclient.Nyx;
import dev.nyxclient.screen.ClickGui;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Sky;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Nyx's main menu: the wordmark, four destinations, and a small row of utilities. */
public final class NyxTitleScreen extends NyxMenu {
	private static final String WORDMARK = "NYX";
	private static final float MARK_SIZE = 104, MARK_TRACKING = 0.1f;
	private static final String VERSIONS = "Minecraft " + SharedConstants.getCurrentVersion().name() + "   Nyx "
		+ FabricLoader.getInstance().getModContainer(Nyx.ID).map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");

	private record Item(String label, char icon, boolean enabled, Runnable run) {
	}

	/** Item picked with the keyboard; -1 when the mouse is in charge. */
	private int focus = -1;
	private float lastMx = Float.NaN, lastMy;

	// Slide-to-quit dialog.
	private boolean quitOpen, dragging;
	private final Anim quitA = new Anim(14f, 0f, Anim.Kind.OPEN);
	private final Anim knobA = new Anim(16f, 0f, Anim.Kind.HOVER);
	private float trackX, trackY, trackW, dragFrom, dragValue;
	private static final float TRACK_H = 40, KNOB = 32;

	// Profile card.
	private final dev.nyxclient.ui.ProfileCard card = new dev.nyxclient.ui.ProfileCard();
	private float profileX, profileY;

	public NyxTitleScreen() {
		super(Component.translatable("narrator.screen.title"));
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	private List<Item> items() {
		boolean online = minecraft.allowsMultiplayer();
		return List.of(
			new Item("Singleplayer", '', true, () -> go(() -> new SelectWorldScreen(this))),
			new Item("Multiplayer", ICON_GLOBE, online, () -> go(() -> minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this))),
			new Item("Realms", '', online, () -> go(() -> new RealmsMainScreen(this))),
			new Item("Options", '', true, () -> go(() -> new OptionsScreen(this, minecraft.options)))
		);
	}

	@Override
	protected void content(GuiGraphicsExtractor g, float t) {
		float w = Ui.width(), h = Ui.height();
		float x0 = Math.max(56, w * 0.085f);
		float time = Sky.seconds();

		// Wordmark: each letter rises in on its own beat; a faint light drifts behind it.
		float markW = Text.width(Face.DISPLAY_BOLD, MARK_SIZE, WORDMARK, MARK_TRACKING);
		float markY = h * 0.5f - 170;
		float drift = (float) Math.sin(time * 0.35f) * 0.5f + 0.5f;
		Glass.glow(g, x0 + markW * (0.1f + 0.7f * drift), markY + MARK_SIZE * 0.35f, 2, MARK_SIZE * 0.5f, 1, 80, Anim.white(t * 0.06f));
		float pen = x0;
		for (int i = 0; i < WORDMARK.length(); i++) {
			String letter = WORDMARK.substring(i, i + 1);
			float f = stagger(i);
			float ease = 1f - (1f - f) * (1f - f);
			g.pose().pushMatrix();
			g.pose().translate(0, (1f - ease) * 18f);
			Text.draw(g, Face.DISPLAY_BOLD, MARK_SIZE, letter, pen, markY, Anim.white(f * 0.96f), 0);
			g.pose().popMatrix();
			pen += Text.width(Face.DISPLAY_BOLD, MARK_SIZE, letter, 0) + MARK_TRACKING * MARK_SIZE;
		}
		float ft = stagger(3);
		Text.draw(g, Face.MEDIUM, 7.5f, Lang.tr("VISUAL CLIENT"), x0 + 4, markY + MARK_SIZE * 1.04f, Anim.white(ft * 0.45f), 0.38f);

		// Menu.
		List<Item> items = items();
		float iy = markY + MARK_SIZE * 1.04f + 40;
		float iw = 250, ih = 38;
		int hovered = -1;
		for (int i = 0; i < items.size(); i++) {
			if (items.get(i).enabled && hover(x0 - 12, iy + i * (ih + 4), iw, ih)) hovered = i;
		}
		// Moving the mouse hands control back from the keyboard.
		if (mx != lastMx || my != lastMy) {
			if (!Float.isNaN(lastMx)) focus = -1;
			lastMx = mx;
			lastMy = my;
		}
		int active = focus >= 0 ? focus : hovered;
		for (int i = 0; i < items.size(); i++) {
			Item it = items.get(i);
			float y = iy + i * (ih + 4);
			float f = stagger(4 + i);
			boolean on = it.enabled && i == active;
			// Keyed by label: the Item records hold fresh lambdas each frame, so they never compare equal.
			float hv = anim(it.label, on, 5.5f);
			float bx = x0 - 12;
			// The background loads in from the left on hover and drains back to the left after.
			if (hv > 0.005f) {
				float e = hv * hv * (3f - 2f * hv);
				float pw = Math.max(2f, iw * e);
				float pa = f * Math.min(1f, hv * 5f);
				Glass.fill(g, bx, y, iw, ih, ih / 2f, Anim.white(pa * 0.035f));
				Glass.stroke(g, bx, y, iw, ih, ih / 2f, Anim.white(pa * 0.1f));
				Glass.fill(g, bx, y, pw, ih, Math.min(ih / 2f, pw / 2f), Anim.white(pa * (0.06f + 0.08f * e)));
				// A bright leading edge while it is still moving.
				float moving = 4f * e * (1f - e);
				Glass.glow(g, bx + pw - 1.5f, y + 6, 1.5f, ih - 12, 0.75f, 10, Anim.white(pa * 0.5f * moving));
			}
			float alpha = it.enabled ? 0.66f + 0.34f * hv : 0.25f;
			Text.icon(g, it.icon, 15, x0 + 8 + 2 * hv, y + ih / 2f, Anim.white(f * alpha * (0.55f + 0.45f * hv)));
			Text.draw(g, Face.DISPLAY_MEDIUM, 15, Lang.tr(it.label), x0 + 28 + 5 * hv, y + ih / 2f - 9.5f, Anim.white(f * alpha), 0);
			Text.icon(g, ICON_ARROW_RIGHT, 14, bx + iw - 22 - 6 * (1 - hv), y + ih / 2f, Anim.white(f * hv * 0.85f));
			if (it.enabled) hit(bx, y, iw, ih, it.run);
		}

		profile(g, w, t);
		utilities(g, x0, h);
		Component v = Type.SMALL.raw(VERSIONS);
		Ui.text(g, v, w - 32 - Ui.textWidth(v), h - 30, Anim.white(stagger(10) * 0.32f));
	}

	/** Who is playing, top right: a letter avatar and the name. */
	private void profile(GuiGraphicsExtractor g, float w, float t) {
		float f = stagger(8);
		String name = minecraft.getUser().getName();
		Component nc = Type.BODY.raw(name);
		float cw = 30 + 10 + Ui.textWidth(nc) + 16;
		float x = w - 32 - cw, y = 28, ch = 38;
		float hv = anim("profile", hover(x, y, cw, ch) || card.open, 10f);
		Glass.fill(g, x, y, cw, ch, ch / 2f, Anim.white(f * (0.055f + 0.06f * hv)));
		Glass.stroke(g, x, y, cw, ch, ch / 2f, Anim.white(f * (0.15f + 0.2f * hv)));
		hit(x, y, cw, ch, () -> {
			dev.nyxclient.Accounts.load();
			card.open = true;
		});
		profileX = w - 32 - dev.nyxclient.ui.ProfileCard.W;
		profileY = y + ch + 10;
		float a = 24;
		dev.nyxclient.ui.ProfileCard.face(g, x + 9, y + 7, a, f);
		Ui.text(g, nc, x + 5 + a + 10, y + ch / 2f - 5.5f, Anim.white(f));
	}

	/** Language, accessibility, Nyx settings, lock and quit, in one pill; the hovered one names itself. */
	private void utilities(GuiGraphicsExtractor g, float x0, float h) {
		float f = stagger(9);
		char[] icons = {'', '', '\ue5c4', '', '', ''};
		String[] labels = {"Language", "Accessibility", "Screenshots", "Nyx settings", "Lock", "Quit game"};
		Runnable[] actions = {
			() -> go(() -> new LanguageSelectScreen(this, minecraft.options, minecraft.getLanguageManager())),
			() -> go(() -> new AccessibilityOptionsScreen(this, minecraft.options)),
			() -> go(() -> new NyxShotScreen(this)),
			() -> minecraft.gui.setScreen(new ClickGui(this)),
			() -> {
				NyxLockScreen.unlocked = false;
				go(NyxLockScreen::new);
			},
			() -> quitOpen = true
		};
		float size = 34, pad = 4;
		float px = x0 - 12, py = h - 64;
		float pw = icons.length * size + pad * 2;
		Glass.fill(g, px, py, pw, size + pad * 2, (size + pad * 2) / 2f, Anim.white(f * 0.055f));
		Glass.stroke(g, px, py, pw, size + pad * 2, (size + pad * 2) / 2f, Anim.white(f * 0.15f));
		for (int i = 0; i < icons.length; i++) {
			float bx = px + pad + i * size, by = py + pad;
			float hv = anim(labels[i], hover(bx, by, size, size));
			if (hv > 0.01f) Glass.fill(g, bx, by, size, size, size / 2f, Anim.white(f * 0.12f * hv));
			Text.icon(g, icons[i], 15, bx + size / 2f, by + size / 2f, Anim.white(f * (0.62f + 0.38f * hv)));
			if (hv > 0.01f) Ui.text(g, Type.small(labels[i]), px + pw + 12 + 5 * (1 - hv), py + pad + size / 2f - 5, Anim.white(f * 0.7f * hv));
			hit(bx, by, size, size, actions[i]);
		}
	}

	@Override
	protected boolean contentInteractive() {
		return !quitOpen && !card.open;
	}

	@Override
	protected void extractOverlay(GuiGraphicsExtractor g) {
		card.draw(g, profileX, profileY, mx, my);
		float q = quitA.to(quitOpen ? 1f : 0f).get();
		if (q < 0.01f) return;
		float w = Ui.width(), h = Ui.height();
		Glass.fill(g, 0, 0, w, h, 0, Anim.alpha(q * 0.55f) << 24);
		float cw = 320, ch = 150;
		float cx = w / 2f - cw / 2f, cy = h / 2f - ch / 2f + (1f - q) * 12f;
		Glass.glow(g, cx, cy + 6, cw, ch, 18, 30, Anim.alpha(q * 0.6f) << 24);
		Glass.fill(g, cx, cy, cw, ch, 18, Anim.alpha(q * 0.95f) << 24 | 0x0D0D10);
		Glass.stroke(g, cx, cy, cw, ch, 18, Anim.white(q * 0.18f));
		Ui.text(g, Type.title(Component.literal("Quit Nyx?")), cx + 22, cy + 20, Anim.white(q));
		Ui.text(g, Type.small("Slide to close the game. Esc or click outside to stay."), cx + 22, cy + 40, Anim.white(q * 0.5f));

		trackW = cw - 44;
		trackX = cx + 22;
		trackY = cy + ch - 22 - TRACK_H;
		float travel = trackW - KNOB - 8;
		float v = dragging ? knobA.snap(dragValue).get() : knobA.to(0f).get();
		float kx = trackX + 4 + travel * v, ky = trackY + 4;
		Glass.fill(g, trackX, trackY, trackW, TRACK_H, TRACK_H / 2f, Anim.white(q * 0.06f));
		Glass.stroke(g, trackX, trackY, trackW, TRACK_H, TRACK_H / 2f, Anim.white(q * 0.16f));
		// The trail behind the knob fills as it goes.
		Glass.fill(g, trackX + 2, trackY + 2, kx - trackX + KNOB + 2, TRACK_H - 4, (TRACK_H - 4) / 2f, Anim.white(q * 0.1f * v));
		Component label = Type.body("Slide to quit");
		float shimmer = 0.4f + 0.15f * (float) Math.sin(Sky.seconds() * 3f);
		Ui.text(g, label, trackX + trackW / 2f - Ui.textWidth(label) / 2f + 12, trackY + TRACK_H / 2f - 5.5f, Anim.white(q * shimmer * (1f - v)));
		Glass.fill(g, kx, ky, KNOB, KNOB, KNOB / 2f, dev.nyxclient.ui.Palette.accent(q));
		Text.icon(g, ICON_ARROW_RIGHT, 15, kx + KNOB / 2f, ky + KNOB / 2f, Anim.alpha(q) << 24 | 0x0B0B0E);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (card.open) {
			// A click outside closes the card.
			float ck = Ui.k();
			if (!card.click((float) event.x() / ck, (float) event.y() / ck)) card.open = false;
			return true;
		}
		if (!quitOpen) return super.mouseClicked(event, doubleClick);
		float k = Ui.k(), x = (float) event.x() / k, y = (float) event.y() / k;
		float kx = trackX + 4 + (trackW - KNOB - 8) * knobA.get();
		if (Ui.inside(x, y, kx - 4, trackY, KNOB + 8, TRACK_H)) {
			dragging = true;
			dragFrom = x - (trackW - KNOB - 8) * knobA.get();
			dragValue = knobA.get();
		} else if (!Ui.inside(x, y, Ui.width() / 2f - 160, Ui.height() / 2f - 75, 320, 150)) {
			quitOpen = false;
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (card.drag(dx, dy)) return true;
		if (!dragging) return super.mouseDragged(event, dx, dy);
		dragValue = Anim.clamp01(((float) event.x() / Ui.k() - dragFrom) / (trackW - KNOB - 8));
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (card.release()) return true;
		// Quits only when let go at the end; let go early and the knob springs back.
		// The release can arrive before this frame's mouse movement, so read where the mouse is now.
		if (dragging) dragValue = Anim.clamp01(((float) event.x() / Ui.k() - dragFrom) / (trackW - KNOB - 8));
		if (dragging && dragValue >= 0.97f) {
			dragging = false;
			quitOpen = false;
			minecraft.gui.setScreen(new NyxQuitScreen());
			return true;
		}
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (quitOpen || card.open) {
			if (event.key() == InputConstants.KEY_ESCAPE) quitOpen = card.open = false;
			return true;
		}
		List<Item> items = items();
		int key = event.key();
		if (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_TAB || key == InputConstants.KEY_UP) {
			int dir = key == InputConstants.KEY_UP || (key == InputConstants.KEY_TAB && event.hasShiftDown()) ? -1 : 1;
			for (int n = 0; n < items.size(); n++) {
				focus = Math.floorMod((focus < 0 ? (dir > 0 ? -1 : 0) : focus) + dir, items.size());
				if (items.get(focus).enabled) break;
			}
			return true;
		}
		if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_SPACE) && focus >= 0 && items.get(focus).enabled) {
			items.get(focus).run.run();
			return true;
		}
		return super.keyPressed(event);
	}
}
