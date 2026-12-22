package dev.nyxclient.module.hud;

import dev.nyxclient.Clicks;
import dev.nyxclient.module.HudModule;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Movement keys, mouse buttons and jump; each lights up white while held. */
public final class Keystrokes extends HudModule {
	private static final float K = 22, GAP = 3, W = K * 3 + GAP * 2;
	public final Setting.Toggle mouse = add(new Setting.Toggle("mouse", "Mouse buttons", true));
	public final Setting.Toggle cps = add(new Setting.Toggle("cps", "Clicks per second", true));
	public final Setting.Toggle space = add(new Setting.Toggle("space", "Jump bar", true));
	private final Map<String, Anim> press = new HashMap<>();

	public Keystrokes() {
		super("keystrokes", "Keystrokes", "Shows the keys and mouse buttons you press", 0.008f, 0.54f, false);
	}

	@Override
	public float width() {
		return W;
	}

	@Override
	public float height() {
		return K * 2 + GAP + (mouse.get() ? GAP + K : 0) + (space.get() ? GAP + 12 : 0);
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		var o = Minecraft.getInstance().options;
		key(g, "up", o.keyUp, K + GAP, 0, K, K, null);
		key(g, "left", o.keyLeft, 0, K + GAP, K, K, null);
		key(g, "down", o.keyDown, K + GAP, K + GAP, K, K, null);
		key(g, "right", o.keyRight, (K + GAP) * 2, K + GAP, K, K, null);
		float y = (K + GAP) * 2;
		if (mouse.get()) {
			float mw = (W - GAP) / 2f;
			key(g, "attack", o.keyAttack, 0, y, mw, K, cps.get() ? Clicks.left() + " CPS" : null);
			key(g, "use", o.keyUse, mw + GAP, y, mw, K, cps.get() ? Clicks.right() + " CPS" : null);
			y += K + GAP;
		}
		if (space.get()) key(g, "jump", o.keyJump, 0, y, W, 12, null);
	}

	private void key(GuiGraphicsExtractor g, String id, KeyMapping km, float x, float y, float w, float h, String sub) {
		float p = press.computeIfAbsent(id, k -> new Anim(22f, 0f, Anim.Kind.HUD)).to(km.isDown() ? 1f : 0f).get();
		if (background.get() || p > 0.01f) {
			Glass.fill(g, x, y, w, h, 6, Anim.alpha(0.55f) << 24 | 0x0B0B0E);
			Glass.stroke(g, x, y, w, h, 6, Anim.white(0.09f + 0.3f * p));
		}
		if (p > 0.01f) Glass.fill(g, x, y, w, h, 6, Anim.white(0.92f * p));
		// Text fades from white to near black as the key fills.
		int c = Anim.alpha(0.95f) << 24 | mix(0xFFFFFF, 0x0B0B0E, p);
		if (id.equals("jump")) {
			Glass.fill(g, x + w / 2f - 12, y + h / 2f - 0.75f, 24, 1.5f, 0.75f, c);
			return;
		}
		String label = id.equals("attack") ? "LMB" : id.equals("use") ? "RMB" : km.getTranslatedKeyMessage().getString().toUpperCase();
		label = Text.fit(Face.SEMIBOLD, 8f, label, w - 6);
		float tw = Text.width(Face.SEMIBOLD, 8f, label, 0);
		float ty = sub == null ? y + h / 2f - 4.8f : y + 3.5f;
		Text.draw(g, Face.SEMIBOLD, 8f, label, x + w / 2f - tw / 2f, ty, c, 0);
		if (sub != null) {
			float sw = Text.width(Face.MEDIUM, 6f, sub, 0);
			Text.draw(g, Face.MEDIUM, 6f, sub, x + w / 2f - sw / 2f, y + 13f, c & 0x00FFFFFF | Anim.alpha(0.6f) << 24, 0);
		}
	}

	static int mix(int a, int b, float t) {
		int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
		int gr = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
		int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
		return r << 16 | gr << 8 | bl;
	}
}
