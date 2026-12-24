package dev.nyxclient.module;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/** A value a module exposes in its settings panel and saves to the config. */
public abstract sealed class Setting<T> permits Setting.Action, Setting.Toggle, Setting.Slider, Setting.Choice, Setting.Text, Setting.Key {
	public final String id;
	public final Component name;
	protected T value;
	/** Saved but not shown in the settings panel, like a HUD element's position. */
	public boolean hidden;

	protected Setting(String id, Component name, T value) {
		this.id = id;
		this.name = name;
		this.value = value;
	}

	public T get() {
		return value;
	}

	public void set(T value) {
		this.value = value;
		Config.markDirty();
	}

	abstract JsonElement save();

	/** Bad or missing values keep the default instead of failing the whole config. */
	abstract void load(JsonElement json);

	/** A button; there is nothing to save. */
	public static final class Action extends Setting<Boolean> {
		public final java.util.function.Supplier<String> button;
		public final Runnable run;

		public Action(String id, String name, java.util.function.Supplier<String> button, Runnable run) {
			super(id, Component.literal(name), false);
			this.button = button;
			this.run = run;
		}

		@Override
		JsonElement save() {
			return new JsonPrimitive(false);
		}

		@Override
		void load(JsonElement json) {
		}
	}

	public static final class Toggle extends Setting<Boolean> {
		public Toggle(String id, String name, boolean value) {
			super(id, Component.literal(name), value);
		}

		@Override
		JsonElement save() {
			return new JsonPrimitive(value);
		}

		@Override
		void load(JsonElement json) {
			if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean()) value = json.getAsBoolean();
		}
	}

	public static final class Slider extends Setting<Float> {
		public final float min, max, step;
		public final String suffix;

		public Slider(String id, String name, float value, float min, float max, float step, String suffix) {
			super(id, Component.literal(name), value);
			this.min = min;
			this.max = max;
			this.step = step;
			this.suffix = suffix;
		}

		@Override
		public void set(Float v) {
			float snapped = Math.round(v / step) * step;
			super.set(Math.max(min, Math.min(max, snapped)));
		}

		public String display() {
			boolean whole = step >= 1f;
			return (whole ? String.valueOf(Math.round(value)) : String.format(java.util.Locale.ROOT, "%.2f", value).replaceAll("0+$", "").replaceAll("\\.$", "")) + suffix;
		}

		@Override
		JsonElement save() {
			return new JsonPrimitive(value);
		}

		@Override
		void load(JsonElement json) {
			if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
				value = Math.max(min, Math.min(max, json.getAsFloat()));
			}
		}
	}

	/** Something the player types in. */
	public static sealed class Text extends Setting<String> {
		public final int maxLength;
		public final String hint;

		public Text(String id, String name, String value, String hint, int maxLength) {
			super(id, Component.literal(name), value);
			this.hint = hint;
			this.maxLength = maxLength;
		}

		/** The comma separated parts, lower case, without blanks. */
		public List<String> list() {
			return java.util.Arrays.stream(value.split(",")).map(s -> s.strip().toLowerCase(java.util.Locale.ROOT)).filter(s -> !s.isEmpty()).toList();
		}

		@Override
		JsonElement save() {
			return new JsonPrimitive(value);
		}

		@Override
		void load(JsonElement json) {
			if (json.isJsonPrimitive()) value = json.getAsString().substring(0, Math.min(maxLength, json.getAsString().length()));
		}
	}

	/** Item ids, picked from a searchable grid. */
	public static final class Items extends Text {
		public Items(String id, String name, String hint) {
			super(id, name, "", hint, 8000);
		}

		public boolean has(Item item) {
			return !value.isEmpty() && list().contains(id(item));
		}

		public void toggle(Item item) {
			List<String> ids = new java.util.ArrayList<>(list());
			if (!ids.remove(id(item))) ids.add(id(item));
			set(String.join(", ", ids));
		}

		private static String id(Item item) {
			return BuiltInRegistries.ITEM.getKey(item).toString();
		}

		public List<Item> items() {
			return list().stream().map(Identifier::tryParse).filter(java.util.Objects::nonNull).flatMap(i -> BuiltInRegistries.ITEM.getOptional(i).stream()).toList();
		}
	}

	/** Particles that are switched off, picked from a list of all of them. */
	public static final class Particles extends Text {
		private volatile java.util.Set<ParticleType<?>> off = java.util.Set.of();

		public Particles(String id, String name, String hint) {
			super(id, name, "", hint, 8000);
		}

		public boolean has(ParticleType<?> type) {
			return off.contains(type);
		}

		public void toggle(ParticleType<?> type) {
			List<String> ids = new java.util.ArrayList<>(list());
			String id = BuiltInRegistries.PARTICLE_TYPE.getKey(type).toString();
			if (!ids.remove(id)) ids.add(id);
			set(String.join(", ", ids));
		}

		@Override
		public void set(String value) {
			super.set(value);
			read();
		}

		@Override
		void load(JsonElement json) {
			super.load(json);
			read();
		}

		private void read() {
			java.util.Set<ParticleType<?>> now = new java.util.HashSet<>();
			for (String s : list()) {
				Identifier id = Identifier.tryParse(s);
				if (id != null) BuiltInRegistries.PARTICLE_TYPE.getOptional(id).ifPresent(now::add);
			}
			off = now;
		}
	}

	/** A key of its own, next to the module's; 0 means none. */
	public static final class Key extends Setting<Integer> {
		public Key(String id, String name, int key) {
			super(id, Component.literal(name), key);
		}

		@Override
		JsonElement save() {
			return new JsonPrimitive(value);
		}

		@Override
		void load(JsonElement json) {
			if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) value = json.getAsInt();
		}
	}

	public static final class Choice extends Setting<String> {
		public final List<String> options;

		public Choice(String id, String name, String value, List<String> options) {
			super(id, Component.literal(name), value);
			this.options = List.copyOf(options);
		}

		public int index() {
			return options.indexOf(value);
		}

		public void cycle(int dir) {
			set(options.get(Math.floorMod(index() + dir, options.size())));
		}

		@Override
		JsonElement save() {
			return new JsonPrimitive(value);
		}

		@Override
		void load(JsonElement json) {
			if (json.isJsonPrimitive() && options.contains(json.getAsString())) value = json.getAsString();
		}
	}
}
