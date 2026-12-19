package dev.nyxclient.module.impl;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Module;
import dev.nyxclient.ui.StreamGuard;
import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Setting;
import java.util.List;
import java.util.stream.Collectors;

/** Switches every module off at once, and brings the same ones back. */
public final class Panic extends Flag {
	/** Saved with the config, so they also come back after a restart. */
	private final Setting.Text off = text("off", "Switched off", "", "", 100_000);

	public Panic() {
		super("panic", Category.INTERFACE, "Panic", "Turns everything off with one key; again brings it back", false);
		off.hidden = true;
	}

	@Override
	protected void onEnable() {
		List<Module> on = Modules.all().stream().filter(m -> m != this && (m.enabled() || StreamGuard.paused(m)) && m.canToggle()).toList();
		StreamGuard.forget();
		off.set(on.stream().map(m -> m.id).collect(Collectors.joining(",")));
		on.forEach(m -> m.setEnabled(false));
	}

	@Override
	protected void onDisable() {
		List<String> ids = off.list();
		for (Module m : Modules.all()) if (ids.contains(m.id)) m.setEnabled(true);
		off.set("");
	}
}
