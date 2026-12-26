package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Lyrics;
import dev.nyxclient.ui.Palette;
import dev.nyxclient.ui.Player;
import dev.nyxclient.ui.text.Face;

/** The words of the song that is playing, written on the sky. */
public final class SkyLyrics extends Flag {
	public final Setting.Choice from, style, place, weight, color;
	public final Setting.Slider height, size, alpha, glow, offset;
	public final Setting.Toggle next, title, through;

	public SkyLyrics() {
		super("sky_lyrics", Category.WORLD, "Sky Lyrics", "Writes the words of the song you hear on the sky, in time with the music. Looks them up by title and artist on lrclib.net. Windows only", false);
		action("song", "This song", Lyrics::state, Lyrics::again);
		from = choice("from", "Listen to", "Music apps", "Browsers too");
		style = choice("style", "Style", "Write", "Light up", "Fade in");
		place = choice("place", "Place", "Follows your view", "North", "East", "South", "West");
		height = slider("height", "Height in the sky", 24, 5, 75, 1, "°");
		size = slider("size", "Size", 1, 0.4f, 2.5f, 0.1f, "x");
		weight = choice("weight", "Letters", "Medium", "Light", "Bold");
		color = choice("color", "Color", Palette.NAMES);
		alpha = slider("alpha", "Brightness", 95, 10, 100, 5, "%");
		glow = slider("glow", "Glow", 50, 0, 100, 5, "%");
		next = toggle("next", "Show the next line", false);
		title = toggle("title", "Song title at the start", true);
		through = toggle("through", "In front of blocks and clouds", false);
		offset = slider("offset", "Earlier or later", 0, -3, 3, 0.1f, " s");
	}

	public Face face() {
		return switch (weight.get()) {
			case "Light" -> Face.DISPLAY_LIGHT;
			case "Bold" -> Face.DISPLAY_BOLD;
			default -> Face.DISPLAY_MEDIUM;
		};
	}

	@Override
	public void tick() {
		Lyrics.tick();
	}

	@Override
	protected void onDisable() {
		Lyrics.clear();
		Player.stop();
	}
}
