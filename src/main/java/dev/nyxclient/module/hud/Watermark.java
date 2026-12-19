package dev.nyxclient.module.hud;

import dev.nyxclient.module.HudModule;
import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The client's name in a corner, with whatever else you want next to it. */
public final class Watermark extends HudModule {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
	private final Setting.Text text = add(new Setting.Text("text", "Text", "", "NYX", 24));
	private final Setting.Toggle name = add(new Setting.Toggle("name", "Your name", false));
	private final Setting.Toggle fps = add(new Setting.Toggle("fps", "FPS", true));
	private final Setting.Toggle time = add(new Setting.Toggle("time", "Time", true));

	public Watermark() {
		super("watermark", "Watermark", "NYX in a corner, with FPS and time if you like", 0.15f, 0.012f, false);
	}

	private String title() {
		return !text.get().isBlank() ? text.get().strip() : Modules.PLUS ? "NYX+" : "NYX";
	}

	private String rest() {
		Minecraft mc = Minecraft.getInstance();
		StringBuilder out = new StringBuilder();
		if (name.get()) out.append(mc.getUser().getName());
		if (fps.get()) out.append(out.isEmpty() ? "" : "   ").append(mc.getFps()).append(" fps");
		if (time.get()) out.append(out.isEmpty() ? "" : "   ").append(LocalTime.now().format(TIME));
		return out.toString();
	}

	@Override
	public float width() {
		String rest = rest();
		return 18 + Text.width(Face.DISPLAY_BOLD, 12, title(), 0.12f) + (rest.isEmpty() ? 0 : 17 + Text.width(Face.MEDIUM, 8, rest, 0));
	}

	@Override
	public float height() {
		return 20;
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		box(g, width(), 20);
		float w = Text.width(Face.DISPLAY_BOLD, 12, title(), 0.12f);
		Text.draw(g, Face.DISPLAY_BOLD, 12, title(), 9, 2.8f, Anim.white(1), 0.12f);
		String rest = rest();
		if (rest.isEmpty()) return;
		Glass.fill(g, 17 + w, 6, 0.75f, 8, 0, Anim.white(0.25f));
		Text.draw(g, Face.MEDIUM, 8, rest, 26 + w, 5.2f, Anim.white(0.7f), 0);
	}
}
