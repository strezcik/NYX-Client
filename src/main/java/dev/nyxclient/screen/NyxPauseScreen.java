package dev.nyxclient.screen;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Type;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The pause menu: the world blurs and darkens, the NYX wordmark sits over a frosted card. */
public final class NyxPauseScreen extends Screen {
	/** Set while opening the vanilla pause menu on purpose, so GuiMixin lets it through. */
	public static boolean openingVanilla;

	private static final int CARD_W = 172;
	private static final int ROW_H = 22;
	private static final int GAP = 5;
	private static final int PAD = 9;
	private static final int HEADER = 28;
	private static final float RADIUS = 10f;

	private final Anim open = new Anim(13f, 0f, Anim.Kind.OPEN).to(1f);
	private @Nullable Screen after;
	private boolean closing;
	private int cardX, cardY, cardH;
	private int rows;

	public NyxPauseScreen() {
		super(Component.translatable("menu.paused"));
	}

	@Override
	protected void init() {
		// Coming back from Options reuses this screen: clear the close that led there, or it reopens Options at once.
		closing = false;
		after = null;
		open.snap(0f).to(1f);
		rows = 0;
		boolean server = Modules.RECONNECT.enabled() && !minecraft.isLocalServer() && minecraft.getCurrentServer() != null && !minecraft.getCurrentServer().isRealm();
		boolean host = Modules.HOSTING.enabled() && minecraft.hasSingleplayerServer();
		int count = 5 + (server ? 1 : 0) + (host ? 1 : 0);
		cardH = HEADER + count * ROW_H + (count - 1) * GAP + PAD;
		cardX = (width - CARD_W) / 2;
		cardY = (height - cardH) / 2;
		row(Component.translatable("menu.returnToGame"), false, r -> close(null));
		row(Component.translatable("menu.options"), false, r -> close(new OptionsScreen(this, minecraft.options)));
		row(Component.literal("Screenshots"), false, r -> close(new dev.nyxclient.screen.menu.NyxShotScreen(this)));
		if (host) row(Component.literal(dev.nyxclient.host.WorldHost.state() == dev.nyxclient.host.WorldHost.State.OPEN ? "Open to friends: on" : "Open to friends"), false, r -> close(new dev.nyxclient.screen.menu.NyxHostScreen(this)));
		row(Component.translatable("menu.game"), false, r -> openVanilla());
		if (server) row(Component.literal("Reconnect"), false, r -> dev.nyxclient.module.impl.AutoReconnect.rejoin(minecraft));
		row(CommonComponents.disconnectButtonLabel(minecraft.isLocalServer()), true, r -> {
			r.active = false;
			minecraft.getReportingContext().draftReportHandled(minecraft, this, () -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true);
		});
	}

	private void row(Component label, boolean danger, java.util.function.Consumer<GlassRow> action) {
		int i = rows++;
		int y = cardY + HEADER + i * (ROW_H + GAP);
		addRenderableWidget(new GlassRow(cardX + PAD, y, CARD_W - PAD * 2, ROW_H, label, danger, () -> rowVisibility(i), action));
	}

	/** Rows arrive one after another as the card opens. */
	private float rowVisibility(int i) {
		return Anim.clamp01((open.get() * 1.35f - i * 0.09f));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		// Captures the blurred frame the backdrop below reads from.
		if (blurOn()) g.blurBeforeThisStratum();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		float t = open.get();
		if (closing && t <= 0.02f) {
			finishClose();
			return;
		}

		float scale = 0.94f + 0.06f * t;
		float cx = cardX + CARD_W / 2f, cy = cardY + cardH / 2f;
		float w = CARD_W * scale, h = cardH * scale;

		// The whole world goes soft and dark behind the menu.
		if (blurOn()) {
			Glass.backdrop(g, 0, 0, width, height, 0, 1f - t, g.guiWidth(), g.guiHeight());
			g.nextStratum();
		}
		Glass.fill(g, 0, 0, width, height, 0, Anim.alpha(t * (blurOn() ? 0.68f : 0.78f)) << 24 | 0x050507);

		float k = Ui.k();
		Ui.push(g);
		float size = 44, tracking = 0.16f;
		float mw = Text.width(Face.DISPLAY_BOLD, size, "NYX", tracking);
		float markY = (cy - h / 2f) / k - size * 1.45f + (1f - t) * 8f;
		Text.draw(g, Face.DISPLAY_BOLD, size, "NYX", cx / k - mw / 2f, markY, Anim.white(t * 0.95f), tracking);
		g.pose().popMatrix();

		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(scale, scale);
		g.pose().translate(-cx, -cy);

		Glass.fill(g, cardX, cardY, CARD_W, cardH, RADIUS, Anim.alpha(t * 0.62f) << 24 | 0x0A0A0C);
		Glass.stroke(g, cardX, cardY, CARD_W, cardH, RADIUS, Anim.alpha(t * 0.22f) << 24 | 0xFFFFFF);
		Ui.push(g);
		Ui.text(g, Type.body(title), (cardX + PAD + 1) / k, (cardY + 11) / k - 1, Anim.alpha(t) << 24 | 0xFFFFFF);
		g.pose().popMatrix();
		super.extractRenderState(g, mouseX, mouseY, a);

		g.pose().popMatrix();
	}

	private boolean blurOn() {
		return Modules.INTERFACE.blurs() && minecraft.options.getMenuBackgroundBlurriness() >= 1f;
	}

	@Override
	public void onClose() {
		close(null);
	}

	private void close(@Nullable Screen next) {
		if (closing) return;
		closing = true;
		after = next;
		open.to(0f);
	}

	private void finishClose() {
		if (after != null) {
			minecraft.gui.setScreen(after);
		} else {
			minecraft.gui.setScreen(null);
		}
	}

	private void openVanilla() {
		openingVanilla = true;
		try {
			minecraft.gui.setScreen(new PauseScreen(true));
		} finally {
			openingVanilla = false;
		}
	}
}
