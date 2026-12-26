package dev.nyxclient;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.module.Config;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Modules;
import dev.nyxclient.module.hud.Combat;
import dev.nyxclient.screen.ClickGui;
import dev.nyxclient.screen.HudEditor;
import dev.nyxclient.ui.ChatExtras;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.Previews;
import dev.nyxclient.ui.Sky;
import dev.nyxclient.ui.SlotTools;
import dev.nyxclient.ui.WorldTags;
import dev.nyxclient.ui.text.Text;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class Nyx implements ClientModInitializer {
	public static final String ID = "nyxclient";

	private static final KeyMapping.Category KEYS = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "nyx"));
	public static final KeyMapping OPEN_MENU = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.nyxclient.menu", InputConstants.KEY_RSHIFT, KEYS));
	public static final KeyMapping EDIT_HUD = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.nyxclient.hud", InputConstants.KEY_RCONTROL, KEYS));

	/** H is free in Minecraft. */
	public static final KeyMapping FRIENDS = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.nyxclient.friends", InputConstants.KEY_H, KEYS));

	private int ticks;

	@Override
	public void onInitializeClient() {
		Glass.init();
		Text.init();
		dev.nyxclient.ui.WorldSky.init();
		dev.nyxclient.ui.HandAura.init();
		dev.nyxclient.ui.Bloom.init();
		dev.nyxclient.ui.WorldFx.init();
		Sky.init();
		Previews.init();
		Config.load();
		Stats.load();
		dev.nyxclient.host.WorldHost.init();
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
		ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
			Text.warmUp();
			Config.started();
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			Config.saveNow();
			Stats.saveNow();
		});
	}

	/** A key went down while playing: the event itself, so even the shortest tap counts. */
	public static void keyPressed(int key) {
		if (key == 0 || debugKeyDown(key)) return;
		for (Module m : Modules.all()) {
			if (m.key() == key && !m.holds()) m.toggle();
		}
		if (Modules.QUICK_TEXTS.enabled()) Modules.QUICK_TEXTS.pressed(key);
		if (Modules.PROFILES.enabled()) Modules.PROFILES.pressed(key);
		if (Modules.SPOTIFY.enabled()) Modules.SPOTIFY.pressed(key);
	}

	/** What a key mapping is set to. */
	public static int key(KeyMapping k) {
		return ((dev.nyxclient.mixin.KeyMappingAccess) k).nyx$key().getValue();
	}

	/** F3 is held: what is pressed now belongs to one of Minecraft's F3 combinations. */
	private static boolean debugKeyDown(int pressed) {
		int f3 = key(Minecraft.getInstance().options.keyDebugModifier);
		return pressed != f3 && f3 > 0 && InputConstants.isKeyDown(f3);
	}

	private void tick(Minecraft mc) {
		while (OPEN_MENU.consumeClick()) {
			if (mc.gui.screen() == null) mc.gui.setScreen(new ClickGui());
		}
		while (EDIT_HUD.consumeClick()) {
			if (mc.gui.screen() == null && mc.player != null) mc.gui.setScreen(new HudEditor(null));
		}
		while (FRIENDS.consumeClick()) {
			if (mc.gui.screen() == null && dev.nyxclient.host.WorldHost.state() != dev.nyxclient.host.WorldHost.State.CLOSED) mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxHostScreen(null));
		}
		for (Module m : Modules.all()) {
			if (m.holds()) m.setHeld(m.enabled() && mc.player != null && mc.gui.screen() == null && m.key() != 0 && InputConstants.isKeyDown(m.key()) && (m.held() || !debugKeyDown(m.key())));
		}
		dev.nyxclient.host.WorldHost.tick(mc);
		dev.nyxclient.ui.Lang.tick(mc);
		Stats.tick(mc);
		Combat.track();
		ChatExtras.tick();
		SlotTools.tick();
		WorldTags.tick(mc);
		dev.nyxclient.ui.StreamGuard.tick(mc);
		dev.nyxclient.ui.BlockSwap.tick(mc);
		dev.nyxclient.ui.Savings.tick(mc);
		dev.nyxclient.ui.Potato.tick(mc);
		dev.nyxclient.ui.Instant.tick(mc);
		dev.nyxclient.ui.CoordSpoof.tick(mc);
		dev.nyxclient.ui.WorldFx.tick(mc);
		dev.nyxclient.ui.Glint.tick(mc);
		Modules.AUTO_RECONNECT.track(mc);
		Modules.HIT_COLOR.apply(mc);
		for (Module m : Modules.all()) {
			if (m.enabled()) m.tick();
		}
		if (++ticks % 200 == 0) Config.saveIfDirty();
	}
}
