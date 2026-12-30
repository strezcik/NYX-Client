package dev.nyxclient.module.hud;

import dev.nyxclient.ui.Lang;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.nyxclient.Nyx;
import dev.nyxclient.module.HudModule;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.HudLayer;
import dev.nyxclient.ui.Player;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** What Spotify plays right now, with buttons you can click while the chat is open. */
public final class Spotify extends HudModule {
	private static final float W = 168, H = 46, PLAY = W - 27, Y = 29.5f;
	private static final Identifier COVER = Identifier.fromNamespaceAndPath(Nyx.ID, "cover");
	private final Setting.Toggle cover = add(new Setting.Toggle("cover", "Cover", true));
	private final Setting.Toggle buttons = add(new Setting.Toggle("buttons", "Buttons", true));
	private final Setting.Toggle paused = add(new Setting.Toggle("paused", "Hide while paused", false));
	private final Setting.Key play = add(new Setting.Key("play_key", "Pause or play", 0));
	private final Setting.Key next = add(new Setting.Key("next_key", "Next song", 0));
	private final Setting.Key previous = add(new Setting.Key("previous_key", "Previous song", 0));
	private byte @Nullable [] bytes;
	private boolean picture;
	private final Anim bar = new Anim(8f, 0f, Anim.Kind.HUD);

	public Spotify() {
		super("spotify", "Spotify", "The song that is playing; pause and skip by key, or click its buttons while the chat is open. Windows only", 0.79f, 0.012f, false);
	}

	@Override
	public void tick() {
		Player.start();
	}

	@Override
	protected void onDisable() {
		Player.stop();
	}

	/** The lyrics may listen to something else. */
	private static Player.@Nullable Track track() {
		var t = Player.track();
		return t != null && t.spotify() ? t : null;
	}

	@Override
	public boolean visible() {
		var t = track();
		return t != null && (t.playing() || !paused.get());
	}

	@Override
	public float width() {
		return W - (cover.get() ? 0 : 37);
	}

	@Override
	public float height() {
		return H;
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		var t = track();
		box(g, width(), H);
		float x = 8, right = width() - 8;
		if (cover.get()) {
			load(t == null ? null : t.cover());
			if (picture) Glass.image(g, COVER, 7, 7, 32, 32, 5, Anim.white(1));
			else {
				Glass.fill(g, 7, 7, 32, 32, 5, Anim.white(0.07f));
				Text.icon(g, '\ue122', 14, 23, 23, Anim.white(0.5f));
			}
			x = 45;
		}
		String title = t == null ? Lang.tr("Nothing playing") : t.title(), artist = t == null ? Lang.tr("Open Spotify to see it here") : t.artist();
		Text.draw(g, Face.SEMIBOLD, 8.5f, Text.fit(Face.SEMIBOLD, 8.5f, title, right - x), x, 6.5f, Anim.white(0.96f), 0);
		Text.draw(g, Face.MEDIUM, 7, Text.fit(Face.MEDIUM, 7, artist, right - x), x, 17.5f, Anim.white(0.55f), 0);
		if (buttons.get()) {
			float shift = width() - W;
			Text.icon(g, '\ue15f', 8, PLAY - 14 + shift, Y + 2, Anim.white(0.75f));
			Text.icon(g, t != null && t.playing() ? '\ue12e' : '\ue13c', 9, PLAY + shift, Y + 2, Anim.white(1));
			Text.icon(g, '\ue160', 8, PLAY + 14 + shift, Y + 2, Anim.white(0.75f));
			right -= 48;
		}
		long at = t == null ? 0 : t.elapsed(), all = t == null ? 0 : t.length();
		Text.draw(g, Face.MEDIUM, 6, clock(at) + " / " + clock(all), x, 27.5f, Anim.white(0.45f), 0);
		float w = width() - 8 - x, part = all <= 0 ? 0 : Anim.clamp01(at / (float) all);
		Glass.fill(g, x, 37, w, 2, 1, Anim.white(0.13f));
		float f = Math.abs(bar.get() - part) > 0.05f ? bar.snap(part).get() : bar.to(part).get();
		if (f > 0) Glass.fill(g, x, 37, Math.max(2, w * f), 2, 1, Anim.white(0.9f));
	}

	private static String clock(long ms) {
		return ms / 60000 + ":" + String.format("%02d", ms / 1000 % 60);
	}

	private void load(byte @Nullable [] now) {
		if (now == bytes) return;
		bytes = now;
		picture = false;
		if (now == null) return;
		try {
			// Brought to the size it has on the screen, or it looks grainy.
			int size = Math.max(16, Math.round(32 * scale.get() * Ui.k() * Minecraft.getInstance().getWindow().getGuiScale()));
			NativeImage image = new NativeImage(size, size, false);
			try (NativeImage full = NativeImage.read(now)) {
				full.resizeSubRectTo(0, 0, full.getWidth(), full.getHeight(), image);
			}
			Minecraft.getInstance().getTextureManager().register(COVER, new DynamicTexture(() -> "Nyx cover", image) {
				{
					sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
				}
			});
			picture = true;
		} catch (Exception e) {
			// No cover then.
		}
	}

	@Override
	public void pressed(int key) {
		if (track() == null) return;
		if (key == play.get()) Player.send("playpause");
		else if (key == next.get()) Player.send("next");
		else if (key == previous.get()) Player.send("previous");
	}

	/** A click at these screen coordinates while the chat is open; true when it hit a button. */
	public boolean clicked(double mx, double my) {
		if (!enabled() || !buttons.get() || !visible()) return false;
		float sw = Ui.width(), sh = Ui.height(), s = scale.get(), k = Ui.k();
		float x = ((float) mx / k - HudLayer.clamp(this.x.get() * sw, sw - width() * s)) / s - (width() - W), y = ((float) my / k - HudLayer.clamp(this.y.get() * sh, sh - H * s)) / s;
		if (Math.abs(y - Y - 2) > 8 || Math.abs(x - PLAY) > 21) return false;
		Player.send(x < PLAY - 7 ? "previous" : x > PLAY + 7 ? "next" : "playpause");
		return true;
	}
}
