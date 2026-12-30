package dev.nyxclient.module;

import dev.nyxclient.ui.StreamGuard;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public abstract class Module {
	public final String id;
	public final Category category;
	public final Component name;
	public final Component description;
	public final List<Setting<?>> settings = new ArrayList<>();
	private boolean enabled;
	/** Key code as Minecraft's InputConstants uses it; 0 means none. */
	private int key;

	/** Works while its key is held instead of switching on and off with it. */
	private boolean holds;
	private boolean held;

	protected Module(String id, Category category, String name, String description, boolean enabledByDefault) {
		this.id = id;
		this.category = category;
		this.name = Component.literal(name);
		this.description = Component.literal(description);
		this.enabled = enabledByDefault;
	}

	protected final <S extends Setting<?>> S add(S setting) {
		settings.add(setting);
		return setting;
	}

	/** Modules that are part of the client itself, like Interface, can't be switched off. */
	public boolean canToggle() {
		return true;
	}

	public final boolean enabled() {
		return enabled && (!StreamGuard.clean() || StreamGuard.keeps(id));
	}

	public final void setEnabled(boolean on) {
		if (on == enabled || !canToggle()) return;
		enabled = on;
		if (on) onEnable();
		else onDisable();
		Config.markDirty();
	}

	/** Makes this a hold-to-use module with a default key. */
	protected final void holdKey(int defaultKey) {
		holds = true;
		key = defaultKey;
	}

	public final boolean holds() {
		return holds;
	}

	public final boolean held() {
		return held && !StreamGuard.clean();
	}

	public final void setHeld(boolean down) {
		if (down == held) return;
		held = down;
		onHold(down);
	}

	protected void onHold(boolean down) {
	}

	public final void toggle() {
		setEnabled(!enabled);
	}

	/** Room for a live picture above the settings; 0 is none. */
	public float previewHeight() {
		return 0;
	}

	/** Draws the module as it is set up right now, on or off. */
	public void preview(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
	}

	public int key() {
		return key;
	}

	public void setKey(int key) {
		this.key = key;
		Config.markDirty();
	}

	/** Used by the config loader: no events, no dirty flag. */
	final void restore(boolean on, int key) {
		this.enabled = on || !canToggle();
		this.key = key;
	}

	protected void onEnable() {
	}

	protected void onDisable() {
	}

	/** A key went down while playing and enabled, for modules with keys of their own. */
	public void pressed(int key) {
	}

	/** Runs at the end of each client tick while enabled. */
	public void tick() {
	}
}
