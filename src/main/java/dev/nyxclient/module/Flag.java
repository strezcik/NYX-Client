package dev.nyxclient.module;

/** A module that only holds a switch and settings; the code it controls reads it where it applies. */
public class Flag extends Module {
	public Flag(String id, Category category, String name, String description, boolean enabledByDefault) {
		super(id, category, name, description, enabledByDefault);
	}

	public final Setting.Toggle toggle(String id, String name, boolean value) {
		return add(new Setting.Toggle(id, name, value));
	}

	public final Setting.Action action(String id, String name, java.util.function.Supplier<String> button, Runnable run) {
		return add(new Setting.Action(id, name, button, run));
	}

	public final Setting.Slider slider(String id, String name, float value, float min, float max, float step, String suffix) {
		return add(new Setting.Slider(id, name, value, min, max, step, suffix));
	}

	public final Setting.Text text(String id, String name, String value, String hint, int maxLength) {
		return add(new Setting.Text(id, name, value, hint, maxLength));
	}

	public final Setting.Items items(String id, String name, String hint) {
		return add(new Setting.Items(id, name, hint));
	}

	public final Setting.Particles particles(String id, String name, String hint) {
		return add(new Setting.Particles(id, name, hint));
	}

	public final Setting.Key key(String id, String name, int key) {
		return add(new Setting.Key(id, name, key));
	}

	public final Setting.Choice choice(String id, String name, String... options) {
		return add(new Setting.Choice(id, name, options[0], java.util.List.of(options)));
	}
}
