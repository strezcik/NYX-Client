package dev.nyxclient.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Modules;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;

/** Plays each feature and checks what it did; pictures are for looking at how it looks. */
public final class Scenes implements FabricClientGameTest {
	ClientGameTestContext c;
	TestSingleplayerContext world;

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		// Out of the way: nobody needs to watch a robot play.
		client(mc -> org.lwjgl.sdl.SDLVideo.SDL_SetWindowPosition(mc.getWindow().handle(), -8000, -8000));
		Map<String, Runnable> scenes = new LinkedHashMap<>();
		// Loads every class a mixin goes into; one that no longer fits fails here instead of somewhere in a game.
		scenes.put("audit", () -> org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit());
		scenes.put("lock", this::lock);
		scenes.put("camera", this::camera);
		scenes.put("hand", this::hand);
		scenes.put("sort", this::sort);
		scenes.put("hotbar", this::hotbar);
		scenes.put("panic", this::panic);
		scenes.put("profiles", this::profiles);
		scenes.put("keybinds", this::keybinds);
		scenes.put("shots", this::shots);
		scenes.put("font", this::font);
		scenes.put("packfont", this::packfont);
		scenes.put("bars", this::bars);
		scenes.put("sky", this::sky);
		scenes.put("wear", this::wear);
		scenes.put("blocks", this::blocks);
		scenes.put("spoof", this::spoof);
		scenes.put("names", this::names);
		scenes.put("guard", this::guard);
		scenes.put("rest", this::rest);
		scenes.put("hud", this::hud);
		scenes.put("spotify", this::spotify);
		scenes.put("switches", this::switches);
		scenes.put("low", this::low);
		scenes.put("potato", this::potato);
		scenes.put("savings", this::savings);
		scenes.put("packs", this::packs);
		scenes.put("packmenu", this::packMenu);
		scenes.put("warn", this::warn);
		scenes.put("pie", this::pie);
		scenes.put("preview", this::preview);
		scenes.put("chat", this::chat);
		scenes.put("fx", this::fx);
		scenes.put("tweaks", this::tweaks);
		scenes.put("speed", this::speed);
		scenes.put("fire", this::fire);
		scenes.put("lang", this::lang);
		scenes.put("guide", this::guide);
		scenes.put("codes", this::codes);
		scenes.put("tool", this::tool);
		scenes.put("light", this::light);
		scenes.put("edge", this::edge);
		scenes.put("fog", this::fog);
		scenes.put("trail", this::trail);
		scenes.put("kill", this::kill);
		scenes.put("mine", this::mine);
		scenes.put("place", this::place);
		scenes.put("lyrics", this::lyrics);
		scenes.put("move", this::move);
		scenes.put("lookup", this::lookup);
		scenes.put("host", this::host);
		try {
			Class.forName("dev.nyxclient.test.PlusScenes").getDeclaredConstructor(Scenes.class, Map.class).newInstance(this, scenes);
		} catch (ClassNotFoundException e) {
			// Normal Nyx.
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		String only = System.getenv().getOrDefault("NYX_SCENE", "");
		StringBuilder failed = new StringBuilder();
		c.runOnClient(mc -> {
			mc.options.pauseOnLostFocus = false;
			mc.options.guiScale().set(2);
		});
		c.getInput().resizeWindow(1280, 720);
		try (TestSingleplayerContext w = c.worldBuilder().create()) {
			world = w;
			w.getConnection().waitForChunksRender();
			for (var e : scenes.entrySet()) {
				if (!only.isEmpty() && !List.of(only.split(",")).contains(e.getKey()) || e.getKey().equals("p-wild")) continue;
				try {
					fresh();
					e.getValue().run();
					System.out.println("SCENE ok " + e.getKey());
				} catch (Throwable t) {
					failed.append(e.getKey()).append(": ").append(t.getMessage()).append("; ");
					System.out.println("SCENE FAILED " + e.getKey());
					t.printStackTrace(System.out);
					c.takeScreenshot("failed-" + e.getKey());
				}
			}
			closeScreen();
		}
		// Makes a world of its own.
		if (List.of(only.split(",")).contains("p-wild")) scenes.get("p-wild").run();
		if (List.of(only.split(",")).contains("lag")) {
			try (TestSingleplayerContext w = c.worldBuilder().create()) {
				world = w;
				w.getConnection().waitForChunksRender();
				lag();
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		}
		if (List.of(only.split(",")).contains("leave")) {
			// The same kind of world twice: how long leaving takes with and without the lighter packing.
			int distance = c.computeOnClient(mc -> mc.options.renderDistance().get());
			for (boolean on : new boolean[] {false, true}) {
				client(mc -> Modules.QUICK_SAVE.set(on));
				net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
				long start;
				try (var world = c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> s.setSeed("nyx")).create()) {
					client(mc -> mc.options.renderDistance().set(16));
					c.waitTicks(400);
					world.getServer().runCommand("setworldspawn 0 100 0");
					world.getServer().runCommand("setblock 0 200 0 gold_block");
					save = world.getWorldSave();
					start = System.nanoTime();
				}
				System.out.println("LEAVE quick=" + on + " " + (System.nanoTime() - start) / 1000000 + "ms");
				try (var again = save.open()) {
					check(again.getServer().computeOnServer(s -> s.overworld().getBlockState(new net.minecraft.core.BlockPos(0, 200, 0)).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK)), "saved world lost a block");
				}
			}
			client(mc -> mc.options.renderDistance().set(distance));
			System.out.println("SCENE ok leave");
		}
		vanillaTitle();
		if (only.isEmpty() || List.of(only.split(",")).contains("server")) {
			try {
				server();
				System.out.println("SCENE ok server");
				vanillaTitle();
				order();
				System.out.println("SCENE ok order");
				vanillaTitle();
				worlds();
				System.out.println("SCENE ok worlds");
			} catch (Throwable t) {
				failed.append("server: ").append(t.getMessage());
				System.out.println("SCENE FAILED server");
				t.printStackTrace(System.out);
				c.takeScreenshot("failed-server");
			}
			vanillaTitle();
		}
		if (only.isEmpty() || List.of(only.split(",")).contains("account")) {
			try {
				account();
				System.out.println("SCENE ok account");
			} catch (Throwable t) {
				failed.append("account: ").append(t.getMessage());
				System.out.println("SCENE FAILED account");
				t.printStackTrace(System.out);
				c.takeScreenshot("failed-account");
			}
			vanillaTitle();
		}
		if (!failed.isEmpty()) throw new AssertionError(failed.toString());
	}

	/** The test system wants vanilla's title screen between worlds, and Nyx always swaps that for its own. */
	private void vanillaTitle() {
		client(mc -> {
			try {
				for (var f : mc.gui.getClass().getDeclaredFields()) {
					if (f.getType() != net.minecraft.client.gui.screens.Screen.class) continue;
					f.setAccessible(true);
					var title = new net.minecraft.client.gui.screens.TitleScreen();
					title.init(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
					f.set(mc.gui, title);
				}
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	// ---- helpers ----

	void cmd(String... commands) {
		for (String s : commands) world.getServer().runCommand("execute as @p at @s run " + s);
		c.waitTicks(3);
	}

	void client(Consumer<Minecraft> run) {
		c.runOnClient(run::accept);
	}

	void closeScreen() {
		client(mc -> {
			if (mc.player != null && mc.gui.screen() instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
			else mc.gui.setScreen(null);
		});
		c.waitTicks(2);
	}

	private void fresh() {
		client(mc -> {
			if (mc.player.isDeadOrDying()) mc.player.respawn();
		});
		c.waitTicks(5);
		closeScreen();
		cmd("gamemode survival @s", "clear @s", "kill @e[type=!player]", "fill -8 -60 -8 8 -50 8 air", "tp @s 0.5 -60 0.5 0 0", "effect clear @s", "effect give @s instant_health 1 10", "effect give @s saturation 1 10");
	}

	void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}

	String inv(int slot) {
		return c.computeOnClient(mc -> name(mc.player.getInventory().getItem(slot)));
	}

	private static String name(ItemStack s) {
		return s.isEmpty() ? "" : s.getItem().toString().replace("minecraft:", "") + " " + s.getCount();
	}

	/** Moves the mouse to a slot of the open screen. */
	void hover(int menuSlot) {
		double[] at = c.computeOnClient(mc -> {
			var s = (AbstractContainerScreen<?>) mc.gui.screen();
			var a = (dev.nyxclient.mixin.ContainerAccess) s;
			var slot = s.getMenu().slots.get(menuSlot);
			double k = mc.getWindow().getGuiScale();
			return new double[] {(a.nyx$left() + slot.x + 8) * k, (a.nyx$top() + slot.y + 8) * k};
		});
		c.getInput().setCursorPos(at[0], at[1]);
		c.waitTicks(2);
	}

	void inventory() {
		c.getInput().pressKey(o -> o.keyInventory);
		c.waitForScreen(InventoryScreen.class);
	}

	Module module(String id) {
		return Modules.all().stream().filter(m -> m.id.equals(id)).findFirst().orElseThrow(() -> new AssertionError("no module " + id));
	}

	// ---- scenes ----

	/** A picture without toasts and chat. */
	void shot(String name) {
		client(mc -> {
			mc.gui.toastManager().clear();
			mc.gui.hud.getChat().clearMessages(false);
		});
		c.waitTicks(2);
		c.takeScreenshot(name);
	}

	/** Everything modules show, for finding what has no translation yet. */
	private static java.util.SequencedSet<String> allWords() {
		var out = new java.util.LinkedHashSet<String>();
		for (Module m : Modules.all()) {
			out.add(m.name.getString());
			out.add(m.description.getString());
			for (var s : m.settings) {
				if (s.hidden && !(s instanceof dev.nyxclient.module.Setting.Action)) continue;
				out.add(s.name.getString());
				if (s instanceof dev.nyxclient.module.Setting.Choice ch) out.addAll(ch.options);
				if (s instanceof dev.nyxclient.module.Setting.Slider sl) out.add(sl.suffix);
			}
		}
		for (Module m : Modules.all()) out.addAll(List.of(m.category.label, m.category.section.label));
		out.remove("");
		return out;
	}

	/** Every module text has a translation in every language, and the menus are looked through for texts without one. */
	private void lang() {
		var L = Modules.INTERFACE.language;
		var I = Modules.INTERFACE;
		String only = System.getenv().getOrDefault("NYX_LANG", "");
		cmd("give @s diamond_sword[enchantments={sharpness:5}]", "effect give @s strength 90 1", "give @s totem_of_undying 2");
		for (String language : L.options.subList(2, L.options.size())) {
			if (!only.isEmpty() && !List.of(only.split(",")).contains(language)) continue;
			String code = language.substring(0, 2).toLowerCase(java.util.Locale.ROOT).replace("tü", "tr");
			client(mc -> L.set(language));
			c.waitTicks(3);
			client(mc -> {
				check(dev.nyxclient.ui.Lang.current().equals(language), "not speaking " + language);
				check(!net.minecraft.client.resources.language.I18n.get("menu.returnToGame").equals("Back to Game"), "Minecraft still speaks English");
				var missing = new java.util.ArrayList<String>();
				for (String s : allWords()) {
					// Suffixes are only ever seen behind a number.
					String t = s.startsWith(" ") ? "5" + s : s;
					if (!dev.nyxclient.ui.Lang.has(t) && t.chars().anyMatch(Character::isLetter)) missing.add(t);
				}
				check(missing.isEmpty(), language + " lacks " + missing);
				check(dev.nyxclient.ui.Lang.tr("12 modules · 3 on").matches("12 \\S+ · 3 \\S+") && !dev.nyxclient.ui.Lang.tr("12 modules · 3 on").contains(" on"), "numbers");
				check(dev.nyxclient.ui.Lang.tr("some server name 5").equals("some server name 5"), "unknown texts stay");
			});
			for (Module m : c.computeOnClient(mc -> List.copyOf(Modules.all()))) {
				client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.ClickGui().show(m)));
				c.waitTicks(1);
			}
			shotOf(new String[] {"interface", "stream_guard", "fog", "break_animation", "profiles"}, code);
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.ClickGui()));
			shot("lang-" + code + "-gui", 15);
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.NyxPauseScreen()));
			shot("lang-" + code + "-pause", 15);
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxServerScreen(null)));
			shot("lang-" + code + "-servers", 20);
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxShotScreen(null)));
			c.waitTicks(10);
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxLockScreen()));
			shot("lang-" + code + "-lock", 25);
			for (int tab = 0; tab < 5; tab++) {
				int n = tab;
				client(mc -> {
					try {
						var title = new dev.nyxclient.screen.menu.NyxTitleScreen();
						mc.gui.setScreen(title);
						var card = title.getClass().getDeclaredField("card");
						card.setAccessible(true);
						var at = dev.nyxclient.ui.ProfileCard.class.getDeclaredField("tab");
						at.setAccessible(true);
						at.setInt(card.get(title), n);
						((dev.nyxclient.ui.ProfileCard) card.get(title)).open = true;
					} catch (ReflectiveOperationException e) {
						throw new IllegalStateException(e);
					}
				});
				shot("lang-" + code + "-title" + tab, 25);
			}
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxGuideScreen()));
			for (int step = 1; step < 5; step++) {
				key(InputConstants.KEY_RETURN);
				shot("lang-" + code + "-guide" + step, 30);
			}
			closeScreen();
			client(mc -> {
				for (Module m : Modules.all()) if (m instanceof dev.nyxclient.module.HudModule) m.setEnabled(true);
			});
			shot("lang-" + code + "-hud", 20);
			client(mc -> {
				for (Module m : Modules.all()) if (m instanceof dev.nyxclient.module.HudModule) m.setEnabled(false);
				try {
					var known = dev.nyxclient.ui.Lang.class.getDeclaredField("KNOWN");
					known.setAccessible(true);
					var out = new java.util.TreeSet<String>();
					for (Object s : ((Map<?, ?>) known.get(null)).keySet()) if (!dev.nyxclient.ui.Lang.has((String) s) && ((String) s).matches(".*[A-Za-z]{2}.*")) out.add((String) s);
					System.out.println("UNTRANSLATED " + language + " " + out);
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
			});
		}
		client(mc -> {
			L.set("English");
			I.guided.set(true);
			for (Module m : Modules.all()) if (m instanceof dev.nyxclient.module.HudModule) m.setEnabled(List.of("coordinates", "effects", "scoreboard", "boss_bar").contains(m.id));
		});
	}

	private void shotOf(String[] ids, String code) {
		for (String id : ids) {
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.ClickGui().show(Modules.all().stream().filter(m -> m.id.equals(id)).findFirst().orElseThrow())));
			shot("lang-" + code + "-" + id, 12);
		}
	}

	private void guide() {
		String before = c.computeOnClient(mc -> dev.nyxclient.module.Codes.make(null));
		var I = Modules.INTERFACE;
		client(mc -> {
			I.guided.set(false);
			mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxGuideScreen());
		});
		shot("guide-1", 40);
		// Card positions follow from the 640 x 360 window: columns 80 to 560.
		client(mc -> {
			for (Module m : Modules.all()) if (List.of("keystrokes", "minimap").contains(m.id)) m.setEnabled(false);
		});
		client(mc -> I.language.set("Deutsch"));
		c.waitTicks(3);
		check(c.computeOnClient(mc -> dev.nyxclient.ui.Lang.current()).equals("Deutsch"), "language");
		client(mc -> I.language.set("English"));
		key(InputConstants.KEY_RETURN);
		c.waitTicks(4);
		c.takeScreenshot("guide-slide");
		c.waitTicks(30);
		check(!on("keystrokes") && !on("minimap"), "test needs these off");
		click(400, 330);
		check(on("keystrokes") && on("low_totem"), "pvp card");
		click(900, 330);
		check(on("minimap") && on("keystrokes"), "both cards");
		shot("guide-2", 20);
		click(400, 330);
		check(!on("keystrokes") && on("minimap"), "taking a card back");
		key(InputConstants.KEY_RETURN);
		shot("guide-3", 40);
		key(InputConstants.KEY_RETURN);
		c.waitTicks(40);
		click(640, 440);
		shot("guide-4", 6);
		key(InputConstants.KEY_H);
		check(c.computeOnClient(mc -> Modules.FREELOOK.key() == InputConstants.KEY_H && Modules.FREELOOK.enabled()), "a new key");
		shot("guide-4b", 6);
		key(InputConstants.KEY_RETURN);
		shot("guide-5", 50);
		check(c.computeOnClient(mc -> dev.nyxclient.screen.menu.NyxGuideScreen.due()), "done too early");
		key(InputConstants.KEY_RETURN);
		c.waitTicks(20);
		check(c.computeOnClient(mc -> mc.gui.screen() == null && !dev.nyxclient.screen.menu.NyxGuideScreen.due()), "the guide should close");
		client(mc -> {
			dev.nyxclient.module.Codes.use(dev.nyxclient.module.Codes.read(before));
		});
	}

	private boolean on(String id) {
		return c.computeOnClient(mc -> Modules.all().stream().anyMatch(m -> m.id.equals(id) && m.enabled()));
	}

	private void key(int key) {
		c.getInput().pressKey(key);
		c.waitTicks(2);
	}

	private void click(int x, int y) {
		c.getInput().setCursorPos(x, y);
		c.waitTicks(2);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
	}

	private void codes() {
		var share = Modules.SHARE;
		String before = c.computeOnClient(mc -> dev.nyxclient.module.Codes.make(null));
		String[] code = new String[2];
		client(mc -> {
			Modules.FOG.setEnabled(true);
			Modules.FOG.setKey(InputConstants.KEY_J);
			Modules.FOG_AIR.set(0.7f);
			Modules.TRAIL_COLOR.set("Purple");
			((dev.nyxclient.module.Setting.Text) Modules.QUICK_TEXTS.settings.getFirst()).set("/home secret");
			Modules.GG_TEXT.set("secret");
			code[0] = dev.nyxclient.module.Codes.make(null);
			code[1] = dev.nyxclient.module.Codes.make(Modules.TRAILS);
			System.out.println("CODE " + code[0].length() + " " + code[0] + " " + code[1]);
			check(!dev.nyxclient.module.Codes.read(code[0]).toString().contains("secret"), "a code gives away private texts");
			check(dev.nyxclient.module.Codes.read(code[0]).toString().contains("\"key\":13"), "J is key 13 in a code, whatever the version");
			Modules.FOG.setEnabled(false);
			Modules.FOG.setKey(0);
			Modules.FOG_AIR.set(3f);
			Modules.TRAIL_COLOR.set("Red");
			Modules.LIGHT_RANGE.set(30f);
			// One module's code leaves everything else alone.
			dev.nyxclient.module.Codes.use(dev.nyxclient.module.Codes.read("look: ```" + code[1] + "``` nice"));
			check(Modules.TRAIL_COLOR.get().equals("Purple") && Modules.FOG_AIR.get() == 3f && Modules.LIGHT_RANGE.get() == 30f, "module code");
			dev.nyxclient.module.Codes.use(dev.nyxclient.module.Codes.read(code[0]));
			check(Modules.FOG.enabled() && Modules.FOG.key() == InputConstants.KEY_J && Math.abs(Modules.FOG_AIR.get() - 0.7f) < 0.001 && Modules.LIGHT_RANGE.get() == 16f, "setup code");
			check(Modules.GG_TEXT.get().equals("secret"), "a code changed a private text");
			// The launcher left it there with a shared instance.
			var folder = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("nyxclient");
			dev.nyxclient.module.Codes.undo();
			try {
				java.nio.file.Files.writeString(folder.resolve("use-code.txt"), code[0]);
				dev.nyxclient.module.Config.started();
				check(Modules.FOG.enabled() && Modules.FOG.key() == InputConstants.KEY_J && !java.nio.file.Files.exists(folder.resolve("use-code.txt")), "the launcher's code");
				dev.nyxclient.module.Config.saveNow();
				check(java.nio.file.Files.readString(folder.resolve("setup-code.txt")).equals(code[0]), "the code for the launcher");
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
			dev.nyxclient.module.Codes.undo();
			check(!Modules.FOG.enabled() && Modules.LIGHT_RANGE.get() == 30f, "undo");
			for (String bad : new String[] {null, "", "NYX1-", "NYX1-abc", "NYX1-AAAAAAAAAAAA", code[0].substring(0, code[0].length() - 3), code[0].replace(code[0].charAt(40), 'x'), "hello"}) check(dev.nyxclient.module.Codes.read(bad) == null, "accepted " + bad);
			Modules.GG_TEXT.set("gg");
			((dev.nyxclient.module.Setting.Text) Modules.QUICK_TEXTS.settings.getFirst()).set("");
			dev.nyxclient.module.Codes.use(dev.nyxclient.module.Codes.read(before));
			check(dev.nyxclient.module.Codes.make(null).equals(before), "not the same after going round");
			// The HUD comes along: what shows, where and how large.
			var hud = Modules.COMPASS;
			boolean showed = hud.enabled();
			float wasX = hud.x.get(), wasY = hud.y.get(), wasScale = hud.scale.get();
			hud.setEnabled(!showed);
			hud.x.set(0.25f);
			hud.y.set(0.75f);
			hud.scale.set(1.5f);
			String moved = dev.nyxclient.module.Codes.make(null);
			dev.nyxclient.module.Codes.use(dev.nyxclient.module.Codes.read(before));
			check(hud.enabled() == showed && hud.x.get() == wasX && hud.y.get() == wasY && hud.scale.get() == wasScale, "the HUD went back");
			var paste = (dev.nyxclient.module.Setting.Action) share.settings.get(1);
			var undo = share.settings.get(2);
			String clipboard = mc.keyboardHandler.getClipboard();
			// Something else than text on it would be lost.
			if (!clipboard.isEmpty()) {
				mc.keyboardHandler.setClipboard("hello");
				paste.run.run();
				check(paste.button.get().equals("No code found") && undo.hidden, "no code");
				mc.keyboardHandler.setClipboard("my config " + moved);
				paste.run.run();
				check(paste.button.get().equals("Replace settings?") && hud.scale.get() == wasScale, "asks before it changes anything");
				paste.run.run();
				mc.keyboardHandler.setClipboard(clipboard);
				check(paste.button.get().equals("Done") && !undo.hidden, "used");
			} else dev.nyxclient.module.Codes.use(dev.nyxclient.module.Codes.read(moved));
			check(hud.enabled() != showed && Math.abs(hud.x.get() - 0.25f) < 0.001 && Math.abs(hud.y.get() - 0.75f) < 0.001 && hud.scale.get() == 1.5f, "a friend's HUD");
			dev.nyxclient.module.Codes.undo();
			check(hud.enabled() == showed && hud.scale.get() == wasScale, "undo brings the HUD back");
			// The longest a code gets: nothing is left at its default.
			for (var m : Modules.all()) for (var s : m.settings) {
				if (!dev.nyxclient.module.Codes.shares(m)) continue;
				if (s instanceof dev.nyxclient.module.Setting.Slider sl) sl.set(sl.get() > sl.min ? sl.min : sl.max);
				else if (s instanceof dev.nyxclient.module.Setting.Toggle t) t.set(!t.get());
				else if (s instanceof dev.nyxclient.module.Setting.Choice ch && m != Modules.INTERFACE) ch.cycle(1);
			}
			String full = dev.nyxclient.module.Codes.make(null);
			System.out.println("CODE longest " + full.length());
			dev.nyxclient.module.Codes.use(dev.nyxclient.module.Codes.read(before));
			dev.nyxclient.module.Codes.use(dev.nyxclient.module.Codes.read(full));
			check(dev.nyxclient.module.Codes.make(null).equals(full), "everything changed comes back the same");
			dev.nyxclient.module.Codes.use(dev.nyxclient.module.Codes.read(before));
			mc.gui.setScreen(new dev.nyxclient.screen.ClickGui().show(share));
		});
		shot("codes-menu", 20);
		client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.ClickGui().show(Modules.TRAILS)));
		shot("codes-module", 20);
		// The button at the top of every page.
		for (String language : new String[] {"Deutsch", "English"}) {
			client(mc -> {
				Modules.INTERFACE.language.set(language);
				new dev.nyxclient.screen.ClickGui().show(Modules.COMPASS);
				mc.gui.setScreen(new dev.nyxclient.screen.ClickGui());
			});
			shot("codes-share-" + language, 20);
		}
		client(mc -> Modules.INTERFACE.language.set("As Minecraft"));
		closeScreen();
	}

	private void tool() {
		check(dev.nyxclient.ui.Shots.times(4, 1920, 1080) == 4 && dev.nyxclient.ui.Shots.times(4, 3840, 2160) == 2 && dev.nyxclient.ui.Shots.times(2, 1280, 720) == 2, "how much larger");
		cmd("setblock 0 -60 5 oak_log", "item replace entity @s weapon.mainhand with diamond_sword");
		client(mc -> {
			Modules.SHOTS.setEnabled(true);
			// Not onto the clipboard of whoever runs the tests.
			Modules.SHOT_COPY.set(false);
		});
		var folder = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("screenshots");
		var seen = new java.util.HashSet<>(files(folder));
		for (String size : Modules.SHOT_SIZE.options) {
			for (boolean hide : new boolean[] {false, true}) {
				client(mc -> {
					Modules.SHOT_SIZE.set(size);
					Modules.SHOT_HIDE.set(hide);
					net.minecraft.client.Screenshot.grab(mc, false);
				});
				java.nio.file.Path made = null;
				for (int i = 0; i < 200 && made == null; i++) {
					c.waitTicks(2);
					for (var f : files(folder)) if (!seen.contains(f) && f.toFile().length() > 1000) made = f;
				}
				check(made != null, "no picture for " + size);
				c.waitTicks(10);
				seen.add(made);
				int n = size.equals("4x") ? 4 : size.equals("2x") ? 2 : 1;
				try {
					var to = folder.resolve("tool-" + n + (hide ? "-clean" : "") + ".png");
					java.nio.file.Files.move(made, to, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
					// Two pictures within a second get the same name once the first is moved.
					seen.remove(made);
					seen.add(to);
					var picture = javax.imageio.ImageIO.read(to.toFile());
					check(picture.getWidth() == 1280 * n && picture.getHeight() == 720 * n, size + " is " + picture.getWidth() + " x " + picture.getHeight());
				} catch (java.io.IOException e) {
					throw new AssertionError(e);
				}
				check(c.computeOnClient(mc -> mc.getWindow().getWidth() == 1280 && mc.gameRenderer.mainRenderTarget().width == 1280 && !mc.gui.hud.isHidden() && mc.getWindow().getGuiScaledWidth() == 640), "not back to normal after " + size);
			}
		}
		shot("tool-after", 5);
		client(mc -> {
			Modules.SHOTS.setEnabled(false);
			Modules.SHOT_SIZE.set("As the window");
			Modules.SHOT_HIDE.set(false);
			Modules.SHOT_COPY.set(true);
		});
	}

	private static List<java.nio.file.Path> files(java.nio.file.Path folder) {
		if (!java.nio.file.Files.isDirectory(folder)) return List.of();
		try (var all = java.nio.file.Files.list(folder)) {
			return all.toList();
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private void edge() {
		cmd("gamemode survival @s", "time set noon", "tp @s 0.5 -60 0.5 0 0", "effect clear @s", "gamerule natural_health_regeneration false");
		with(Modules.LOW_HEALTH, () -> {
			for (float hp : new float[] {20, 7, 2}) {
				client(mc -> Modules.LOW_HEALTH_PULSE.set(false));
				world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setHealth(hp));
				c.waitTicks(45);
				c.takeScreenshot("edge-" + (int) hp);
			}
			client(mc -> Modules.LOW_HEALTH_COLOR.set("Black"));
			c.waitTicks(5);
			c.takeScreenshot("edge-black");
			client(mc -> {
				Modules.LOW_HEALTH_COLOR.set("Red");
				Modules.LOW_HEALTH_PULSE.set(true);
			});
		});
		world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setHealth(20));
		cmd("gamerule natural_health_regeneration true");
	}

	private void light() {
		cmd("gamemode creative @s", "time set midnight", "fill -8 -61 -8 8 -61 20 stone", "setblock 0 -60 16 torch", "fill 4 -60 9 7 -57 13 stone hollow", "fill 4 -60 9 6 -58 9 air", "fill -7 -61 9 -3 -61 12 glass", "tp @s 0.5 -58 -3.5 0 25");
		with(Modules.LIGHT_LEVELS, () -> {
			for (String style : Modules.LIGHT_STYLE.options) {
				client(mc -> Modules.LIGHT_STYLE.set(style));
				c.waitTicks(20);
				shot("light-" + style.toLowerCase());
			}
			client(mc -> {
				Modules.LIGHT_STYLE.set("Numbers");
				Modules.LIGHT_ALL.set(true);
			});
			c.waitTicks(20);
			shot("light-all");
			cmd("tp @s 0.5 -56 7.5 90 60");
			c.waitTicks(20);
			shot("light-turned");
			client(mc -> Modules.LIGHT_ALL.set(false));
		});
		cmd("fill -8 -60 -8 8 -50 20 air", "fill -8 -61 -8 8 -61 20 grass_block", "time set noon");
	}

	private void fog() {
		cmd("gamemode spectator @s", "time set noon", "tp @s 0.5 -50 0.5 0 8");
		c.waitTicks(10);
		shot("fog-off");
		with(Modules.FOG, () -> {
			client(mc -> Modules.FOG_AIR.set(0.2f));
			shot("fog-close");
			client(mc -> {
				Modules.FOG_AIR_ALPHA.set(50f);
				Modules.FOG_COLOR.set("White");
			});
			shot("fog-white-half");
			client(mc -> {
				Modules.FOG_COLOR.set("Minecraft's");
				Modules.FOG_AIR.set(1f);
				Modules.FOG_AIR_ALPHA.set(0f);
			});
			shot("fog-none");
			client(mc -> Modules.FOG_AIR_ALPHA.set(100f));
		});
		cmd("fill -6 -60 -2 6 -54 14 lava", "setblock 0 -58 8 stone", "tp @s 0.5 -58 2.5 0 5");
		c.waitTicks(10);
		shot("fog-lava-off");
		with(Modules.FOG, () -> {
			client(mc -> Modules.FOG_LAVA.set(20f));
			shot("fog-lava");
			client(mc -> Modules.FOG_LAVA_ALPHA.set(0f));
			shot("fog-lava-none");
			client(mc -> {
				Modules.FOG_LAVA.set(2f);
				Modules.FOG_LAVA_ALPHA.set(100f);
			});
		});
		cmd("fill -6 -60 -2 6 -54 14 air", "gamemode survival @s");
	}

	private void trail() {
		cmd("gamemode creative @s", "time set midnight", "tp @s 0.5 -60 0.5 0 -12");
		with(Modules.TRAILS, () -> {
			cmd("summon ender_pearl -6 -57 9 {Motion:[1.1d,0.35d,0.0d]}", "summon arrow 6 -57 12 {Motion:[-1.4d,0.45d,0.1d]}");
			c.waitTicks(4);
			c.takeScreenshot("trail-both");
			client(mc -> Modules.TRAIL_ARROWS.set(false));
			c.waitTicks(40);
			cmd("item replace entity @s weapon.mainhand with ender_pearl 16");
			c.getInput().holdKeyFor(o -> o.keyUse, 1);
			c.waitTicks(6);
			c.takeScreenshot("trail-own");
			client(mc -> Modules.TRAIL_ARROWS.set(true));
		});
		c.waitTicks(40);
		cmd("time set noon");
	}

	private void kill() {
		cmd("gamemode creative @s", "time set midnight", "tp @s 0.5 -60 0.5 0 5");
		with(Modules.KILL_FX, () -> {
			client(mc -> Modules.KILL_WHO.set("Everything"));
			for (String style : Modules.KILL_STYLE.options) {
				client(mc -> Modules.KILL_STYLE.set(style));
				cmd("summon zombie 0.5 -60 6.5 {NoAI:1b,Tags:[k]}");
				c.waitTicks(5);
				world.getServer().runCommand("kill @e[tag=k]");
				c.waitTicks(4);
				c.takeScreenshot("kill-" + style.toLowerCase() + "-1");
				c.waitTicks(6);
				c.takeScreenshot("kill-" + style.toLowerCase() + "-2");
				c.waitTicks(30);
			}
			client(mc -> {
				Modules.KILL_STYLE.set("Burst");
				Modules.KILL_WHO.set("Players");
			});
		});
		cmd("time set noon");
	}

	private void mine() {
		client(mc -> mc.player.getInventory().setSelectedSlot(0));
		c.waitTicks(3);
		cmd("gamemode survival @s", "setblock 0 -59 3 stone", "setblock 1 -60 3 oak_slab", "item replace entity @s weapon.mainhand with wooden_pickaxe", "tp @s 0.5 -60 0.5 0 0");
		var pos = new net.minecraft.core.BlockPos(0, -59, 3);
		with(Modules.BREAK_FX, () -> {
			for (String style : Modules.BREAK_STYLE.options) {
				client(mc -> Modules.BREAK_STYLE.set(style));
				cmd("setblock 0 -59 3 stone");
				c.waitTicks(8);
				c.getInput().holdKey(o -> o.keyAttack);
				c.waitTicks(14);
				c.takeScreenshot("mine-" + style.toLowerCase().replace(' ', '-'));
				c.waitTicks(20);
				c.getInput().releaseKey(o -> o.keyAttack);
				check(c.computeOnClient(mc -> mc.level.getBlockState(pos).isAir()), "block not mined");
			}
			client(mc -> Modules.BREAK_STYLE.set("Fill up"));
			// Creative breaks at once: the shrinking alone.
			client(mc -> Modules.BREAK_TIME.set(0.6f));
			cmd("gamemode creative @s", "clear @s", "setblock 0 -59 3 stone");
			c.waitTicks(5);
			c.getInput().holdKeyFor(o -> o.keyAttack, 1);
			c.waitTicks(4);
			c.takeScreenshot("mine-shrink");
			client(mc -> Modules.BREAK_TIME.set(0.2f));
		});
	}

	/** Asks lrclib.net for real songs and listens to what plays here; only when named, and it never prints a word of them. */
	private void lookup() {
		if (!System.getenv().getOrDefault("NYX_SCENE", "").contains("lookup")) return;
		String[][] songs = {{"Never Gonna Give You Up", "Rick Astley", "213000", "FOUND"}, {"Rick Astley - Never Gonna Give You Up (Official Video) (4K Remaster)", "Rick Astley", "213000", "FOUND"}, {"Bohemian Rhapsody - Remastered 2011", "Queen", "354000", "FOUND"},
			{"Idol", "YOASOBI", "213000", "FOUND"}, {"99 Luftballons", "NENA", "233000", "FOUND"}, {"\u015e\u0131mar\u0131k", "Tarkan", "0", "FOUND"}, {"Never Gonna Give You Up", "Rick Astley", "900000", "NONE"}, {"zxqv words nobody sang", "zxqv", "100000", "NONE"}};
		StringBuilder wrong = new StringBuilder();
		try {
			var find = dev.nyxclient.ui.Lyrics.class.getDeclaredMethod("find", String.class, String.class, String.class, long.class);
			find.setAccessible(true);
			for (String[] x : songs) {
				long from = System.nanoTime();
				Object o = find.invoke(null, "", x[0], x[1], Long.parseLong(x[2]));
				String state = String.valueOf(field(o.getClass(), "state").get(o));
				System.out.println("LOOKUP " + state + " " + ((List<?>) field(o.getClass(), "lines").get(o)).size() + " lines, " + (System.nanoTime() - from) / 1_000_000 + " ms: " + x[0]);
				if (!state.equals(x[3])) wrong.append(x[0]).append(" is ").append(state).append("; ");
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		client(mc -> {
			Modules.LYRICS.from.set("Browsers too");
			Modules.LYRICS.setEnabled(true);
		});
		cmd("time set 18000", "tp @s 0.5 -60 0.5 0 -8");
		c.waitTicks(260);
		System.out.println("LOOKUP helper: " + (song() == null ? "nothing plays" : "playing " + song().playing() + ", spotify " + song().spotify() + ", at " + song().elapsed() + " of " + song().length()) + ", " + c.computeOnClient(mc -> dev.nyxclient.ui.Lyrics.state()));
		client(mc -> Modules.LYRICS.from.set("Music apps"));
		c.waitTicks(60);
		System.out.println("LOOKUP music apps only: " + (song() == null ? "nothing" : "spotify " + song().spotify()));
		client(mc -> Modules.LYRICS.setEnabled(false));
		check(song() == null, "the helper still runs");
		check(wrong.isEmpty(), wrong.toString());
	}

	/** Middle of an element of the HUD in Minecraft's units, and its size there. */
	private double[] spot(dev.nyxclient.module.HudModule m) {
		return c.computeOnClient(mc -> {
			float k = dev.nyxclient.ui.Ui.k(), s = m.scale.get(), w = m.width() * s, h = m.height() * s;
			return new double[] {(m.left(dev.nyxclient.ui.Ui.width()) + w / 2) * k, (m.top(dev.nyxclient.ui.Ui.height()) + h / 2) * k, w * k, h * k};
		});
	}

	/** The scoreboard and the boss bars can be dragged and scrolled like every other element. */
	private void move() {
		cmd("gamemode creative @s", "time set noon", "tp @s 0.5 -60 0.5 0 0");
		c.waitTicks(10);
		c.getInput().pressKey(InputConstants.KEY_RCONTROL);
		c.waitForScreen(dev.nyxclient.screen.HudEditor.class);
		c.waitTicks(10);
		c.takeScreenshot("move-examples");
		closeScreen();
		cmd("scoreboard objectives add t dummy {text:\"SERVER\",bold:true}", "scoreboard objectives setdisplay sidebar t", "bossbar add a \"A Boss\"", "bossbar set a players @s", "bossbar set a value 60", "bossbar add b \"Another Boss\"", "bossbar set b players @s", "bossbar set b value 30");
		for (int i = 0; i < 6; i++) cmd("scoreboard players set r" + i + " t " + (9 - i), "scoreboard players display name r" + i + " t \"A row number " + i + "\"");
		c.waitTicks(20);
		c.takeScreenshot("move-before");
		c.getInput().pressKey(InputConstants.KEY_RCONTROL);
		c.waitForScreen(dev.nyxclient.screen.HudEditor.class);
		c.waitTicks(10);
		double gui = c.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		for (var m : List.of(Modules.SCOREBOARD, Modules.BOSS_BAR)) {
			double[] from = spot(m);
			double x = from[0] + (m == Modules.SCOREBOARD ? -330 : 90), y = from[1] + (m == Modules.SCOREBOARD ? -60 : 190);
			c.getInput().setCursorPos(from[0] * gui, from[1] * gui);
			c.waitTicks(2);
			c.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(2);
			c.getInput().setCursorPos(x * gui, y * gui);
			c.waitTicks(2);
			c.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(2);
			double[] to = spot(m);
			check(Math.abs(to[0] - x) < 8 && Math.abs(to[1] - y) < 8 && Math.abs(to[2] - from[2]) < 1, m.id + " is at " + java.util.Arrays.toString(to) + ", wanted " + x + " " + y);
			for (int i = 0; i < 8; i++) c.getInput().scroll(m == Modules.SCOREBOARD ? 1 : -1);
			c.waitTicks(3);
			check(Math.abs(spot(m)[2] / from[2] - (m == Modules.SCOREBOARD ? 1.4 : 0.6)) < 0.02, m.id + " kept its size: " + spot(m)[2] / from[2]);
		}
		c.waitTicks(10);
		c.takeScreenshot("move-editor");
		closeScreen();
		c.waitTicks(5);
		c.takeScreenshot("move-after");
		String code = c.computeOnClient(mc -> dev.nyxclient.module.Codes.make(Modules.SCOREBOARD));
		client(mc -> {
			for (var m : List.of(Modules.SCOREBOARD, Modules.BOSS_BAR)) {
				for (var set : m.settings) if (set instanceof dev.nyxclient.module.Setting.Action a) a.run.run();
				check(!m.moved() && m.scale.get() == 1, m.id + " doesn't go back");
				m.scale.set(1.5f);
			}
		});
		c.waitTicks(5);
		c.takeScreenshot("move-usual-large");
		client(mc -> {
			dev.nyxclient.module.Codes.use(dev.nyxclient.module.Codes.read(code));
			check(Modules.SCOREBOARD.moved() && Math.abs(Modules.SCOREBOARD.scale.get() - 1.4) < 0.01, "a code brings the place along");
			for (var m : List.of(Modules.SCOREBOARD, Modules.BOSS_BAR)) {
				for (var set : m.settings) if (set instanceof dev.nyxclient.module.Setting.Action a) a.run.run();
			}
		});
		c.waitTicks(5);
		c.takeScreenshot("move-back");
		cmd("bossbar remove a", "bossbar remove b", "scoreboard objectives remove t");
	}

	private static java.lang.reflect.Field field(Class<?> of, String name) throws ReflectiveOperationException {
		var f = of.getDeclaredField(name);
		f.setAccessible(true);
		return f;
	}

	/** Plays a made up song without a sound: the words are the test's own. */
	private void sing(String title, String artist, long at, boolean playing, String lrc) {
		client(mc -> {
			try {
				var P = dev.nyxclient.ui.Player.class;
				var L = dev.nyxclient.ui.Lyrics.class;
				// No helper meanwhile, or somebody's real music would come in.
				dev.nyxclient.ui.Player.stop();
				field(P, "retry").setLong(null, Long.MAX_VALUE);
				var helper = (Process) field(P, "helper").get(null);
				if (helper != null) helper.destroy();
				field(P, "helper").set(null, null);
				field(P, "track").set(null, new dev.nyxclient.ui.Player.Track(title, artist, at, 200_000, playing, false, null, System.nanoTime()));
				if (lrc == null) return;
				Class<?> song = Class.forName("dev.nyxclient.ui.Lyrics$Song"), state = Class.forName("dev.nyxclient.ui.Lyrics$State");
				var make = song.getDeclaredConstructors()[0];
				make.setAccessible(true);
				var lines = dev.nyxclient.ui.Lrc.parse(lrc);
				dev.nyxclient.ui.text.Letters.prepare(lrc);
				Object made = make.newInstance(title + "\n" + artist, title, artist, lines, state.getEnumConstants()[lines.isEmpty() ? 1 : 0]);
				field(L, "wanted").set(null, title + "\n" + artist);
				field(L, "song").set(null, made);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private void lyrics() {
		String lrc = "[00:10.00]Small lights are walking over the hill tonight\n[00:14.00]and every window knows my name\n[00:18.00]\n[00:22.00]\u591c\u7a7a\u306b\u624b\u7d19\u3092\u66f8\u304f \ubc24\ud558\ub298\uc5d0 \ud3b8\uc9c0\ub97c\n[00:26.00]Tek ba\u015f\u0131ma y\u00fcr\u00fcd\u00fcm \u015fehre\n[01:00.00]End";
		cmd("gamemode creative @s", "weather clear", "time set 18000", "tp @s 0.5 -60 0.5 0 -8", "fill -14 -60 24 -4 -48 26 oak_log");
		c.waitTicks(20);
		var L = Modules.LYRICS;
		var before = c.takeScreenshot("lyrics-off");
		client(mc -> L.setEnabled(true));
		sing("A Letter to the Sky", "Nyx Test", 0, true, lrc);
		c.waitTicks(30);
		c.takeScreenshot("lyrics-title");
		sing("A Letter to the Sky", "Nyx Test", 9_800, true, null);
		c.waitTicks(28);
		c.takeScreenshot("lyrics-writing");
		sing("A Letter to the Sky", "Nyx Test", 13_000, true, null);
		c.waitTicks(10);
		var full = c.takeScreenshot("lyrics-line");
		check(changed(before, full) > 0.03, "nothing on the sky: " + changed(before, full));
		sing("A Letter to the Sky", "Nyx Test", 13_950, true, null);
		c.waitTicks(7);
		c.takeScreenshot("lyrics-change");
		sing("A Letter to the Sky", "Nyx Test", 19_800, true, null);
		c.waitTicks(20);
		var pause = c.takeScreenshot("lyrics-gap");
		check(changed(before, pause) < 0.02, "something is left in the pause: " + changed(before, pause));
		sing("A Letter to the Sky", "Nyx Test", 25_000, true, null);
		c.waitTicks(10);
		c.takeScreenshot("lyrics-asia");
		cmd("time set 6000");
		client(mc -> L.next.set(true));
		sing("A Letter to the Sky", "Nyx Test", 12_800, true, null);
		c.waitTicks(10);
		c.takeScreenshot("lyrics-day-next");
		for (String style : new String[] {"Light up", "Fade in"}) {
			client(mc -> {
				L.next.set(false);
				L.style.set(style);
			});
			sing("A Letter to the Sky", "Nyx Test", 9_900, true, null);
			c.waitTicks(style.equals("Fade in") ? 7 : 26);
			c.takeScreenshot("lyrics-" + style.toLowerCase().replace(' ', '-'));
		}
		cmd("time set 18000");
		client(mc -> {
			L.style.set("Write");
			L.through.set(true);
			L.size.set(1.6f);
			L.weight.set("Bold");
		});
		sing("A Letter to the Sky", "Nyx Test", 13_000, true, null);
		c.waitTicks(10);
		c.takeScreenshot("lyrics-through-big");
		// Looking away: the words come after you.
		cmd("tp @s 0.5 -60 0.5 120 -8");
		sing("A Letter to the Sky", "Nyx Test", 27_500, true, null);
		c.waitTicks(50);
		var turned = c.takeScreenshot("lyrics-turned");
		sing("A Letter to the Sky", "Nyx Test", 30_000, false, null);
		c.waitTicks(25);
		var paused = c.takeScreenshot("lyrics-paused");
		check(changed(turned, paused) > 0.03, "still there while paused");
		sing("No Words", "Nyx Test", 3_000, true, "");
		c.waitTicks(30);
		c.takeScreenshot("lyrics-none");
		check(c.computeOnClient(mc -> dev.nyxclient.ui.Lyrics.state()).equals("No lyrics"), "state");
		client(mc -> {
			L.through.set(false);
			L.size.set(1f);
			L.weight.set("Medium");
			L.setEnabled(false);
			try {
				field(dev.nyxclient.ui.Player.class, "retry").setLong(null, 0);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
		check(song() == null, "the helper still runs");
		cmd("fill -14 -60 24 -4 -48 26 air", "time set noon");
	}

	/** How much of the middle of two pictures is different, 0 to 1. */
	private static double changed(java.nio.file.Path a, java.nio.file.Path b) {
		try {
			var x = javax.imageio.ImageIO.read(a.toFile());
			var y = javax.imageio.ImageIO.read(b.toFile());
			int w = x.getWidth() / 3, h = x.getHeight() / 3, n = 0;
			for (int i = w; i < 2 * w; i++) for (int j = h; j < 2 * h; j++) {
				int p = x.getRGB(i, j), q = y.getRGB(i, j);
				if (Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255)) > 24) n++;
			}
			return (double) n / (w * h);
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private void place() {
		cmd("gamemode creative @s", "tp @s 0.5 -60 0.5 0 45", "item replace entity @s weapon.mainhand with diamond_block 64");
		client(mc -> mc.player.getInventory().setSelectedSlot(0));
		c.waitTicks(5);
		with(Modules.PLACE_FX, () -> {
			client(mc -> Modules.PLACE_TIME.set(0.5f));
			for (String style : Modules.PLACE_STYLE.options) {
				client(mc -> Modules.PLACE_STYLE.set(style));
				cmd("fill -3 -60 1 3 -58 4 air");
				c.waitTicks(10);
				c.getInput().holdKeyFor(o -> o.keyUse, 1);
				c.waitTicks(2);
				c.takeScreenshot("place-" + style.toLowerCase() + "-1");
				c.waitTicks(30);
				c.takeScreenshot("place-" + style.toLowerCase() + "-2");
				check(c.computeOnClient(mc -> java.util.stream.IntStream.range(0, 4).anyMatch(z -> mc.level.getBlockState(new net.minecraft.core.BlockPos(0, -60, z)).is(net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK))), "nothing placed");
			}
			client(mc -> {
				Modules.PLACE_STYLE.set("Grow");
				Modules.PLACE_TIME.set(0.18f);
			});
		});
		// Blocks that Minecraft draws apart from the chunk move too: something is on the screen before the chunk has them.
		with(Modules.PLACE_FX, () -> {
			client(mc -> {
				Modules.PLACE_TIME.set(1f);
				Modules.PLACE_STYLE.set("Grow");
			});
			for (String item : new String[] {"chest", "ender_chest", "shulker_box", "white_bed", "white_banner", "player_head", "decorated_pot", "enchanting_table"}) {
				cmd("fill -3 -60 1 3 -58 4 air", "item replace entity @s weapon.mainhand with " + item);
				c.waitTicks(15);
				var before = c.takeScreenshot("placed-" + item + "-0");
				c.getInput().holdKeyFor(o -> o.keyUse, 1);
				c.waitTicks(1);
				var during = c.takeScreenshot("placed-" + item + "-1");
				client(mc -> {
					if (mc.gui.screen() != null) mc.gui.setScreen(null);
				});
				c.waitTicks(25);
				var after = c.takeScreenshot("placed-" + item + "-2");
				System.out.println("PLACED " + item + " " + changed(before, during) + " " + changed(during, after));
				check(changed(before, during) > 0.015, item + " can't be seen while it moves");
				check(changed(during, after) > 0.02, item + " doesn't move");
			}
			client(mc -> Modules.PLACE_TIME.set(0.18f));
		});
		cmd("item replace entity @s weapon.mainhand with diamond_block 64");
		// Even when the chunk is drawn again meanwhile, the real block only shows up at the end.
		with(Modules.PLACE_FX, () -> {
			var spot = new net.minecraft.core.BlockPos(0, -60, 1);
			client(mc -> {
				Modules.PLACE_TIME.set(0.5f);
				Modules.PLACE_STYLE.set("Rise");
			});
			cmd("fill -3 -60 1 3 -58 4 air");
			c.waitTicks(10);
			c.getInput().holdKeyFor(o -> o.keyUse, 1);
			String[] seen = new String[2];
			for (int i = 0; i < 2; i++) {
				int n = i;
				client(mc -> {
					var at = java.util.stream.IntStream.range(0, 5).mapToObj(z -> new net.minecraft.core.BlockPos(0, -60, z)).filter(p -> mc.level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK)).findFirst().orElse(spot);
					var chunk = mc.level.getChunkAt(at);
					seen[n] = new net.minecraft.client.renderer.chunk.SectionCopy(chunk, chunk.getSectionIndex(at.getY())).getBlockState(at).getBlock().toString() + " " + mc.level.getBlockState(at).getBlock();
					mc.levelExtractor.setSectionDirtyWithNeighbors(0, -4, 0);
				});
				c.waitTicks(3);
				c.takeScreenshot("place-again-" + i);
				c.waitTicks(n == 0 ? 20 : 1);
			}
			check(seen[0].contains("air") && seen[0].contains("diamond") && seen[1].matches(".*diamond.*diamond.*"), "early or never: " + seen[0] + ", then " + seen[1]);
			client(mc -> {
				Modules.PLACE_STYLE.set("Grow");
				Modules.PLACE_TIME.set(0.18f);
			});
		});
		cmd("fill -3 -60 1 3 -58 4 air");
	}

	private void fx() {
		cmd("gamemode creative @s", "weather rain", "time set noon", "tp @s 0.5 -60 0.5 0 25", "setblock 3 -60 6 glowstone", "setblock -3 -60 7 lantern", "setblock -1 -60 8 sea_lantern");
		client(mc -> Modules.PUDDLES.setEnabled(true));
		c.waitTicks(130);
		shot("fx-puddles");
		cmd("tp @s 0.5 -60 0.5 0 50");
		c.waitTicks(5);
		shot("fx-puddles-close");
		client(mc -> mc.options.improvedTransparency().set(true));
		c.waitTicks(5);
		shot("fx-puddles-improved");
		client(mc -> mc.options.improvedTransparency().set(false));
		client(mc -> Modules.PUDDLES.setEnabled(false));
		cmd("weather clear", "time set midnight", "tp @s 0.5 -60 0.5 0 5");
		c.waitTicks(130);
		shot("fx-off");
		client(mc -> Modules.BLOOM.setEnabled(true));
		shot("fx-bloom");
		client(mc -> Modules.BLOOM.setEnabled(false));
		client(mc -> Modules.MOTES.setEnabled(true));
		for (String kind : Modules.MOTE_KIND.options) {
			client(mc -> Modules.MOTE_KIND.set(kind));
			shot("fx-motes-" + kind.toLowerCase());
		}
		client(mc -> {
			Modules.MOTE_KIND.set("Dust");
			Modules.MOTES.setEnabled(false);
			Modules.JUMPS.setEnabled(true);
			mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
		});
		cmd("tp @s 0.5 -60 0.5 0 25");
		for (String style : Modules.JUMP_STYLE.options) {
			client(mc -> Modules.JUMP_STYLE.set(style));
			c.waitTicks(22);
			c.getInput().holdKeyFor(o -> o.keyJump, 2);
			c.waitTicks(2);
			shot("fx-jump-" + style.toLowerCase().replace(' ', '-'));
		}
		client(mc -> {
			Modules.JUMP_STYLE.set("Ring");
			Modules.JUMPS.setEnabled(false);
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		});
		cmd("time set noon");
	}

	private void tweaks() {
		cmd("time set noon", "gamemode survival @s", "effect give @s resistance infinite 5 true", "tp @s 0.5 -60 0.5 180 10", "item replace entity @s hotbar.0 with netherite_sword[enchantments={sharpness:1}]",
			"item replace entity @s armor.head with netherite_helmet[enchantments={protection:1}]", "item replace entity @s armor.chest with diamond_chestplate[trim={pattern:\"silence\",material:\"gold\"}]",
			"item replace entity @s armor.legs with netherite_leggings[enchantments={protection:1}]", "item replace entity @s armor.feet with iron_boots");
		client(mc -> {
			mc.player.getInventory().setSelectedSlot(0);
			mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
		});
		c.waitTicks(15);
		shot("tweak-vanilla");
		client(mc -> Modules.GLINT.setEnabled(true));
		for (String style : Modules.GLINT_STYLE.options) {
			client(mc -> Modules.GLINT_STYLE.set(style));
			c.waitTicks(3);
			shot("tweak-glint-" + style.toLowerCase());
		}
		client(mc -> Modules.GLINT.setEnabled(false));
		c.waitTicks(3);
		shot("tweak-glint-back");
		for (float a : new float[] {50, 0}) {
			client(mc -> Modules.CLEAR_ARMOR_OWN.set(a));
			with(Modules.CLEAR_ARMOR, () -> {
				c.waitTicks(2);
				shot("tweak-armor-" + (int) a);
			});
		}
		client(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));

		// Fire and totem, as Minecraft does it and as Nyx does it.
		cmd("tp @s 0.5 -60 0.5 0 10", "item replace entity @s weapon.offhand with totem_of_undying", "setblock 0 -60 0 fire");
		c.waitTicks(10);
		shot("tweak-fire");
		with(Modules.LOW_FIRE, () -> shot("tweak-fire-low"));
		cmd("setblock 0 -60 0 air", "effect clear @s", "gamemode survival @s");
		for (boolean on : new boolean[] {false, true}) {
			client(mc -> {
				Modules.TOTEM_POP.setEnabled(on);
				Modules.POP_COLOR.set("White");
			});
			cmd("item replace entity @s weapon.offhand with totem_of_undying", "damage @s 100");
			c.waitTicks(12);
			c.takeScreenshot("tweak-totem-" + (on ? "nyx" : "vanilla"));
			c.waitTicks(40);
		}
		client(mc -> Modules.TOTEM_POP.setEnabled(false));
		cmd("gamemode creative @s", "effect clear @s");

		// Particles one by one.
		client(mc -> Modules.PARTICLES_OFF.toggle(net.minecraft.core.particles.ParticleTypes.FLAME));
		check(Modules.PARTICLES_OFF.get().equals("minecraft:flame"), "the particle isn't in the list");
		with(Modules.PARTICLES, () -> {
			client(mc -> {
				var flame = mc.particleEngine.createParticle(net.minecraft.core.particles.ParticleTypes.FLAME, 0, -59, 2, 0, 0, 0);
				var smoke = mc.particleEngine.createParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, 0, -59, 2, 0, 0, 0);
				if (flame != null || smoke == null) throw new AssertionError("the switch of one particle does not work");
			});
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.ClickGui().show(Modules.PARTICLES)));
			c.waitTicks(15);
			c.takeScreenshot("tweak-particles");
			closeScreen();
		});
		client(mc -> Modules.PARTICLES_OFF.set(""));

		// A block broken here stays until the server answers, and goes then.
		cmd("tp @s 0.5 -60 0.5 0 60", "setblock 0 -60 1 stone", "clear @s");
		c.waitTicks(5);
		with(Modules.NO_GHOSTS, () -> {
			client(mc -> {
				var at = new net.minecraft.core.BlockPos(0, -60, 1);
				mc.gameMode.startDestroyBlock(at, net.minecraft.core.Direction.UP);
				if (mc.level.getBlockState(at).isAir()) throw new AssertionError("the block is gone before the server said so");
			});
			c.waitTicks(10);
			client(mc -> {
				if (!mc.level.getBlockState(new net.minecraft.core.BlockPos(0, -60, 1)).isAir()) throw new AssertionError("the broken block stays");
			});
		});

		cmd("tp @s 0.5 -60 0.5 0 20", "fill -5 -60 3 5 -60 3 short_grass", "fill -5 -60 4 5 -60 4 poppy", "fill -5 -60 6 5 -60 6 oak_log");
		blocks("clutter-off", () -> { });
		blocks("clutter-on", () -> Modules.CLUTTER.setEnabled(true));
		client(mc -> Modules.CLUTTER.setEnabled(false));
		cmd("fill -5 -60 3 5 -60 6 air");
	}

	private void hud() {
		List<Module> all = java.util.stream.Stream.of("target", "inventory", "watermark", "address", "spotify").map(this::module).toList();
		client(mc -> all.forEach(m -> m.setEnabled(true)));
		cmd("item replace entity @s inventory.3 with diamond 12", "item replace entity @s inventory.11 with iron_pickaxe[damage=200]", "item replace entity @s inventory.20 with ender_pearl 16", "item replace entity @s hotbar.0 with diamond_sword",
			"summon zombie 0.5 -60 3 {NoAI:1b,equipment:{head:{id:\"golden_helmet\"},mainhand:{id:\"iron_axe\"}}}");
		c.waitTicks(60);
		c.getInput().pressKey(o -> o.keyAttack);
		c.waitTicks(20);
		shot("hud");
		c.getInput().pressKey(InputConstants.KEY_RCONTROL);
		c.waitForScreen(dev.nyxclient.screen.HudEditor.class);
		c.waitTicks(8);
		c.takeScreenshot("hud-editor");
		closeScreen();
		cmd("kill @e[type=zombie]");
		c.waitTicks(100);
		c.takeScreenshot("hud-after");
		client(mc -> all.forEach(m -> m.setEnabled(false)));
		check(dev.nyxclient.ui.Player.track() == null, "the Spotify helper still runs");
	}

	private static dev.nyxclient.ui.Player.Track song() {
		return dev.nyxclient.ui.Player.track();
	}

	private String screenName() {
		return c.computeOnClient(mc -> mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName());
	}

	private void open(java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> s) {
		client(mc -> mc.gui.setScreen(s.get()));
		c.waitTicks(10);
	}

	/** Every replaced screen has a switch, and off is Minecraft's own. */
	private void switches() {
		cmd("time set noon", "tp @s 0.5 -60 0.5 0 0", "item replace entity @s hotbar.0 with diamond_sword", "item replace entity @s hotbar.4 with golden_apple 12", "damage @s 6");
		java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> pause = () -> new net.minecraft.client.gui.screens.PauseScreen(true),
			worlds = () -> new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(null),
			servers = () -> new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(null);
		var parts = List.of(Modules.MENU_PAUSE, Modules.MENU_WORLDS, Modules.MENU_SERVERS);
		var screens = List.of(pause, worlds, servers);
		var ours = List.of("NyxPauseScreen", "NyxWorldScreen", "NyxServerScreen");
		for (int i = 0; i < 3; i++) {
			var part = parts.get(i);
			open(screens.get(i));
			check(screenName().equals(ours.get(i)), "on: " + screenName());
			closeScreen();
			client(mc -> part.set(false));
			open(screens.get(i));
			check(!screenName().startsWith("Nyx"), "off: " + screenName());
			c.takeScreenshot("switch-off-" + ours.get(i));
			closeScreen();
			client(mc -> part.set(true));
		}
		open(() -> new net.minecraft.client.gui.screens.options.OptionsScreen(null, Minecraft.getInstance().options));
		c.takeScreenshot("switch-options-nyx");
		client(mc -> Modules.FONT_MENUS.set(false));
		c.waitTicks(3);
		c.takeScreenshot("switch-options-pixel");
		client(mc -> Modules.MENU_OTHER.set(false));
		c.waitTicks(3);
		c.takeScreenshot("switch-options-off");
		closeScreen();
		client(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
		c.waitTicks(10);
		c.takeScreenshot("switch-inventory-pixel");
		client(mc -> {
			Modules.MENU_OTHER.set(true);
			Modules.FONT_MENUS.set(true);
		});
		for (int i = 0; i < 4; i++) {
			int n = i;
			client(mc -> {
				Modules.INV_PANEL.set(Modules.INV_PANEL.options.get(n));
				Modules.INV_SLOTS.set(Modules.INV_SLOTS.options.get(n));
			});
			c.waitTicks(3);
			c.takeScreenshot("switch-inventory-" + n);
		}
		client(mc -> Modules.INVENTORY.setEnabled(false));
		c.waitTicks(3);
		c.takeScreenshot("switch-inventory-off");
		closeScreen();
		client(mc -> {
			Modules.INVENTORY.setEnabled(true);
			Modules.INV_PANEL.set("Dark");
			Modules.INV_SLOTS.set("Rounded");
			mc.player.getInventory().setSelectedSlot(4);
		});
		for (int i = 0; i < 5; i++) {
			int n = i;
			client(mc -> {
				Modules.HOTBAR_STYLE.set(Modules.HOTBAR_STYLE.options.get(n));
				Modules.HOTBAR_SELECT.set(Modules.HOTBAR_SELECT.options.get(n % 4));
				Modules.HOTBAR_MOTION.set(Modules.HOTBAR_MOTION.options.get(n % 4));
				mc.player.getInventory().setSelectedSlot(n);
			});
			c.waitTicks(12);
			c.takeScreenshot("hotbar-" + n);
		}
		client(mc -> Modules.HOTBAR.setEnabled(false));
		c.waitTicks(3);
		c.takeScreenshot("hotbar-off");
		client(mc -> {
			Modules.HOTBAR.setEnabled(true);
			Modules.HOTBAR_STYLE.set("Glass");
			Modules.HOTBAR_SELECT.set("Frame");
			Modules.HOTBAR_MOTION.set("Glide");
		});
		// Animations off: nothing is ever halfway.
		check(c.computeOnClient(mc -> {
			Modules.ANIMATIONS.setEnabled(false);
			float now = new dev.nyxclient.ui.Anim(1f, 0f, dev.nyxclient.ui.Anim.Kind.OPEN).to(1f).get();
			Modules.ANIMATIONS.setEnabled(true);
			Modules.ANIM_HOVER.set(false);
			float hover = new dev.nyxclient.ui.Anim(1f, 0f, dev.nyxclient.ui.Anim.Kind.HOVER).to(1f).get(), open = new dev.nyxclient.ui.Anim(1f, 0f, dev.nyxclient.ui.Anim.Kind.OPEN).to(1f).get();
			Modules.ANIM_HOVER.set(true);
			return now == 1f && hover == 1f && open < 0.5f;
		}), "animation switches");
		client(mc -> Modules.ANIMATIONS.setEnabled(false));
		open(pause);
		check(screenName().equals("NyxPauseScreen"), "pause without animations");
		client(mc -> mc.gui.screen().onClose());
		c.waitTicks(3);
		check(screenName().equals("none"), "pause stays open without animations");
		client(mc -> Modules.ANIMATIONS.setEnabled(true));
	}

	private void preview() {
		client(mc -> Modules.CROSSHAIR.setEnabled(true));
		for (String style : List.of("Cross", "Circle + dot", "T shape", "Dot")) {
			client(mc -> {
				Modules.CROSSHAIR.style.set(style);
				Modules.CROSSHAIR.thickness.set(style.equals("Cross") ? 2f : 1.25f);
				mc.gui.setScreen(new dev.nyxclient.screen.ClickGui().show(Modules.CROSSHAIR));
			});
			c.waitTicks(12);
			c.takeScreenshot("preview-" + style.replace(" ", ""));
		}
		client(mc -> {
			Modules.CROSSHAIR.style.set("Circle");
			mc.gui.setScreen(null);
		});
		c.waitTicks(10);
		c.takeScreenshot("preview-world");
		client(mc -> {
			Modules.CROSSHAIR.setEnabled(false);
			mc.gui.setScreen(new dev.nyxclient.screen.ClickGui().show(Modules.COSMETICS));
		});
		c.waitTicks(12);
		c.takeScreenshot("preview-wear-a");
		c.waitTicks(90);
		c.takeScreenshot("preview-wear-b");
		closeScreen();
	}

	private boolean loading() {
		return c.computeOnClient(mc -> mc.gui.overlay() != null);
	}

	private void loaded() {
		for (int i = 0; i < 40 && !loading(); i++) c.waitTicks(1);
		check(loading(), "textures did not load again");
		for (int i = 0; i < 400 && loading(); i++) c.waitTicks(1);
		check(!loading(), "textures never finished loading");
	}

	private void pie() {
		int own = c.computeOnClient(mc -> mc.options.renderDistance().get());
		client(mc -> mc.options.renderDistance().set(9));
		c.waitTicks(60);
		// Two of a kind, so what the scans have in common may be neither of them.
		cmd("setblock 85 -60 -44 ender_chest", "setblock -60 -60 70 ender_chest");
		client(mc -> Modules.PIE_FINDER.setEnabled(true));
		try {
			pieFinds(0, List.of("[5, -3]", "[-4, 4]"));
			// The marks from a little away, over open land and behind a wall, with and without the switch.
			cmd("setblock -56 -53 40 stone", "tp @s -55.5 -52 40.5 0 12");
			shot("pie-marks", 15);
			cmd("fill -62 -60 50 -50 -48 50 stone");
			shot("pie-wall-through", 15);
			client(mc -> Modules.PIE_FINDER.walls.set(false));
			shot("pie-wall", 15);
			client(mc -> Modules.PIE_FINDER.walls.set(true));
			cmd("fill -62 -60 50 -50 -48 50 air");
			// It goes on by itself once that one is out of sight.
			cmd("tp @s 648 -60 8");
			c.waitTicks(80);
			check(c.computeOnClient(mc -> Modules.PIE_FINDER.state()).startsWith("LOOK [] null"), "still busy: " + c.computeOnClient(mc -> Modules.PIE_FINDER.state()));
			cmd("setblock 600 -60 60 ender_chest");
			pieFinds(1, List.of("[37, 3]"));
		} finally {
			client(mc -> {
				Modules.PIE_FINDER.setEnabled(false);
				mc.options.renderDistance().set(own);
			});
			cmd("setblock 600 -60 60 air", "tp @s 0.5 -60 0.5");
			c.waitTicks(40);
			cmd("setblock 85 -60 -44 air", "setblock -60 -60 70 air");
		}
	}

	private void pieFinds(int before, List<String> right) {
		for (int scan = 0; scan < 8; scan++) {
			c.waitFor(mc -> Modules.PIE_FINDER.state().startsWith("SCAN"), 400);
			c.waitTicks(100);
			if (scan == 0) shot("pie-scan-" + before, 1);
			c.waitFor(mc -> !Modules.PIE_FINDER.state().startsWith("SCAN"), 1000);
			String s = c.computeOnClient(mc -> Modules.PIE_FINDER.state()), found = c.computeOnClient(mc -> Modules.PIE_FINDER.found().toString());
			System.out.println("PIE " + c.computeOnClient(mc -> mc.player.chunkPosition()) + " " + s + " found " + found);
			shot("pie-" + before + "-" + scan, 10);
			if (c.computeOnClient(mc -> Modules.PIE_FINDER.found().size()) > before) {
				check(right.stream().anyMatch(found::contains), "wrong chunk: " + found);
				return;
			}
			check(s.startsWith("WALK"), s);
			String[] to = s.substring(s.lastIndexOf('[') + 1, s.lastIndexOf(']')).split(", ");
			cmd("tp @s " + (Integer.parseInt(to[0]) * 16 + 8) + " -60 " + (Integer.parseInt(to[1]) * 16 + 8));
			c.waitTicks(20);
		}
		check(false, "not found in eight scans");
	}

	private void potato() {
		cmd("fill ~-6 ~ ~6 ~6 ~5 ~9 oak_planks");
		cmd("fill ~-5 ~1 ~6 ~-3 ~3 ~6 glass");
		cmd("fill ~-1 ~ ~5 ~1 ~3 ~7 diamond_ore");
		cmd("fill ~3 ~ ~4 ~5 ~3 ~7 oak_leaves[persistent=true]");
		cmd("setblock ~-4 ~ ~4 poppy");
		client(mc -> mc.player.setYRot(0));
		shot("potato-off", 20);
		client(mc -> Modules.POTATO.setEnabled(true));
		for (String q : List.of("8 pixels", "4 pixels", "2 pixels", "One color")) {
			client(mc -> Modules.POTATO_BLOCKS.set(q));
			loaded();
			shot("potato-" + q.replace(" ", ""), 15);
		}
		client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.ClickGui()));
		c.waitTicks(3);
		c.takeScreenshot("potato-menu");
		client(mc -> {
			Modules.POTATO.setEnabled(false);
			mc.gui.setScreen(null);
		});
		loaded();
		cmd("fill ~-8 ~ ~3 ~8 ~6 ~10 air");
	}

	private void fire() {
		cmd("gamerule fire_spread_radius_around_player 0", "fill ~-4 ~-1 ~3 ~-1 ~-1 ~5 netherrack", "fill ~1 ~-1 ~3 ~4 ~-1 ~5 soul_sand", "fill ~-4 ~ ~3 ~-1 ~ ~5 fire", "fill ~1 ~ ~3 ~4 ~ ~5 soul_fire");
		client(mc -> mc.player.setYRot(0));
		shot("fire-off", 20);
		check(flames() > 1.2f, "flames are not Minecraft's");
		client(mc -> Modules.LOW_FIRE.setEnabled(true));
		for (String q : List.of("Half", "Low", "Flat", "Normal")) {
			client(mc -> Modules.FIRE_BLOCKS.set(q));
			shot("fire-" + q, 20);
			float high = flames();
			check(q.equals("Normal") ? high > 1.2f : high < 0.75f, q + " flames are " + high + " high");
		}
		client(mc -> {
			Modules.LOW_FIRE.setEnabled(false);
			Modules.FIRE_BLOCKS.set("Low");
			Modules.POTATO.setEnabled(true);
		});
		for (String q : List.of("8 pixels", "4 pixels", "2 pixels", "One color")) {
			client(mc -> Modules.POTATO_BLOCKS.set(q));
			loaded();
			shot("fire-potato-" + q.replace(" ", ""), 15);
		}
		check(flames() < 0.5f, "Potato Mode leaves the flames high");
		client(mc -> Modules.POTATO.setEnabled(false));
		loaded();
		c.waitTicks(5);
		check(flames() > 1.2f, "flames stay low after switching off");
		cmd("fill ~-4 ~ ~3 ~4 ~ ~5 air", "fill ~-4 ~-1 ~3 ~4 ~-1 ~5 grass_block");
	}

	/** The highest point of the fire model as the game draws it now, in blocks. */
	private float flames() {
		return c.computeOnClient(mc -> {
			var state = net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState();
			var parts = new java.util.ArrayList<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart>();
			mc.getModelManager().getBlockStateModelSet().get(state).collectParts(net.minecraft.util.RandomSource.create(0), parts);
			float high = 0;
			for (var p : parts) for (var q : p.getQuads(null)) for (int i = 0; i < 4; i++) high = Math.max(high, q.position(i).y());
			return high;
		});
	}

	private void savings() {
		client(mc -> Modules.PERFORMANCE.setEnabled(true));
		cmd("fill ~-6 ~ ~12 ~6 ~5 ~12 stone");
		cmd("summon pig ~ ~ ~16 {NoAI:1b,Tags:[\"nyx\"]}");
		cmd("setblock ~2 ~ ~16 chest");
		c.waitTicks(20);
		check(pig(true), "pig behind the wall is still drawn");
		check(c.computeOnClient(mc -> dev.nyxclient.ui.Savings.hidden(mc.player.blockPosition().offset(2, 0, 16))), "chest behind the wall is still drawn");
		cmd("fill ~-6 ~ ~12 ~6 ~5 ~12 air");
		c.waitTicks(10);
		check(pig(false), "pig in the open is hidden");
		check(!c.computeOnClient(mc -> dev.nyxclient.ui.Savings.hidden(mc.player.blockPosition().offset(2, 0, 16))), "chest in the open is hidden");
		var lamp = net.minecraft.world.level.block.Blocks.REDSTONE_LAMP.defaultBlockState();
		var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
		check(c.computeOnClient(mc -> dev.nyxclient.ui.Savings.later(mc.player.blockPosition().offset(60, 0, 0), lamp, lamp)), "far lamp redrawn at once");
		check(!c.computeOnClient(mc -> dev.nyxclient.ui.Savings.later(mc.player.blockPosition().offset(5, 0, 0), lamp, lamp)), "near lamp waits");
		check(!c.computeOnClient(mc -> dev.nyxclient.ui.Savings.later(mc.player.blockPosition().offset(60, 0, 0), stone, stone)), "plain block waits");
		// A far lamp still ends up lit.
		cmd("fill ~ ~ ~40 ~4 ~4 ~40 redstone_lamp");
		c.waitTicks(20);
		cmd("fill ~ ~ ~41 ~4 ~4 ~41 redstone_block");
		client(mc -> mc.player.setYRot(0));
		shot("savings-lamps", 30);
		cmd("fill ~ ~ ~40 ~4 ~4 ~41 air");
		cmd("setblock ~2 ~ ~16 air");
		cmd("kill @e[tag=nyx]");
		client(mc -> Modules.PERFORMANCE.setEnabled(false));
	}

	private boolean pig(boolean hidden) {
		return c.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.animal.pig.Pig) return dev.nyxclient.ui.Savings.hidden(e) == hidden;
			return false;
		});
	}

	/** A server's textures survive leaving, are not loaded twice, and go once another world does not want them. */
	private void packs() {
		try {
			var bytes = new java.io.ByteArrayOutputStream();
			try (var zip = new java.util.zip.ZipOutputStream(bytes)) {
				zip.putNextEntry(new java.util.zip.ZipEntry("pack.mcmeta"));
				zip.write("{\"pack\":{\"description\":\"test\",\"min_format\":15,\"max_format\":9999,\"pack_format\":15,\"supported_formats\":[15,9999]}}".getBytes());
				zip.closeEntry();
			}
			byte[] data = bytes.toByteArray();
			String hash = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-1").digest(data));
			var http = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
			http.createContext("/", x -> {
				x.sendResponseHeaders(200, data.length);
				x.getResponseBody().write(data);
				x.close();
			});
			http.start();
			try {
				var url = java.net.URI.create("http://127.0.0.1:" + http.getAddress().getPort() + "/p.zip").toURL();
				var id = java.util.UUID.randomUUID();
				Runnable push = () -> client(mc -> {
					mc.getDownloadedPackSource().allowServerPacks();
					mc.getDownloadedPackSource().pushPack(id, url, hash);
				});
				push.run();
				loaded();
				client(mc -> mc.getDownloadedPackSource().cleanupAfterDisconnect());
				c.waitTicks(20);
				check(!loading(), "leaving loads all textures");
				push.run();
				c.waitTicks(20);
				check(!loading(), "coming back loads all textures");
				client(mc -> mc.getDownloadedPackSource().cleanupAfterDisconnect());
				client(mc -> dev.nyxclient.ui.KeptPacks.settle());
				loaded();
			} finally {
				http.stop(0);
			}
		} catch (java.io.IOException | java.security.GeneralSecurityException e) {
			throw new AssertionError(e);
		}
	}

	private void low() {
		cmd("time set noon", "tp @s 0.5 -60 0.5 0 0", "item replace entity @s weapon.mainhand with totem_of_undying", "item replace entity @s weapon.offhand with shield");
		for (boolean on : new boolean[] {false, true}) {
			client(mc -> {
				Modules.LOW_TOTEM.setEnabled(on);
				Modules.LOW_SHIELD.setEnabled(on);
				Modules.LOW_POP.setEnabled(on);
			});
			c.waitTicks(20);
			c.takeScreenshot("low-held-" + on);
			c.getInput().holdKey(o -> o.keyUse);
			c.waitTicks(10);
			c.takeScreenshot("low-blocking-" + on);
			c.getInput().releaseKey(o -> o.keyUse);
			cmd("item replace entity @s weapon.mainhand with totem_of_undying");
			client(mc -> mc.player.displayItemActivation(new ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)));
			c.waitTicks(17);
			c.takeScreenshot("low-pop-" + on);
			c.waitTicks(30);
		}
		client(mc -> List.of(Modules.LOW_TOTEM, Modules.LOW_SHIELD, Modules.LOW_POP).forEach(m -> m.setEnabled(false)));
	}

	private void openChat(String typed) {
		client(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen(typed, false)));
		c.waitTicks(15);
	}

	private void chatPicture(String name) {
		client(mc -> mc.gui.hud.getChat().clearMessages(true));
		cmd("tellraw @s {text:\"Hello Steve 123\",color:aqua}", "tellraw @s \"Same\"", "tellraw @s \"Same\"");
		c.waitTicks(10);
		openChat("some words");
		c.takeScreenshot("chat-" + name);
		closeScreen();
		openChat("/gamem");
		c.takeScreenshot("chat-" + name + "-command");
		closeScreen();
	}

	private String chatLines() {
		return c.computeOnClient(mc -> String.join("|", ((dev.nyxclient.mixin.ChatAccess) mc.gui.hud.getChat()).nyx$all().stream().map(m -> m.content().getString()).toList()));
	}

	private void chat() {
		cmd("time set noon");
		chatPicture("nyx");
		check(chatLines().matches("\\d\\d:\\d\\d  Same  x2\\|.*"), "times and repeats: " + chatLines());
		check("2+2 = 4".equals(c.computeOnClient(mc -> dev.nyxclient.ui.ChatExtras.answer("=2+2"))), "calculator");
		// A tab that hides lines must not outlive the tabs.
		openChat("");
		double[] at = c.computeOnClient(mc -> new double[] {45.0 * mc.getWindow().getGuiScale(), (mc.getWindow().getGuiScaledHeight() - 24.0) * mc.getWindow().getGuiScale()});
		c.getInput().setCursorPos(at[0], at[1]);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(2);
		int hidden = c.computeOnClient(mc -> ((dev.nyxclient.mixin.ChatAccess) mc.gui.hud.getChat()).nyx$lines().size());
		check(hidden == 0, "the Players tab should hide these, it shows " + hidden);
		closeScreen();
		client(mc -> Modules.CHAT.setEnabled(false));
		c.waitTicks(3);
		check(c.computeOnClient(mc -> ((dev.nyxclient.mixin.ChatAccess) mc.gui.hud.getChat()).nyx$lines().size()) == 2, "lines stay hidden");
		check(c.computeOnClient(mc -> dev.nyxclient.ui.ChatExtras.answer("=2+2")) == null, "calculator still on");
		chatPicture("vanilla");
		check(chatLines().equals("Same|Same|Hello Steve 123"), "not vanilla: " + chatLines());
		client(mc -> {
			Modules.CHAT.setEnabled(true);
			Modules.CHAT_LOOK.set(false);
		});
		chatPicture("no-look");
		client(mc -> {
			Modules.CHAT_LOOK.set(true);
			Modules.CHAT_FONT.set(false);
			Modules.CHAT_MOVE.set(false);
			Modules.CHAT_TIME.set(false);
			Modules.CHAT_TABS.set(false);
			Modules.CHAT_STACK.set(false);
		});
		chatPicture("no-font");
		check(chatLines().equals("Same|Same|Hello Steve 123"), "parts still on: " + chatLines());
		client(mc -> List.of(Modules.CHAT_FONT, Modules.CHAT_MOVE, Modules.CHAT_TIME, Modules.CHAT_TABS, Modules.CHAT_STACK).forEach(t -> t.set(true)));
	}

	/** Needs Spotify with a song in it; its buttons are only tried on the silent "Nyx test" songs, never on somebody's music. */
	private void spotify() {
		if (ProcessHandle.allProcesses().noneMatch(p -> p.info().command().orElse("").endsWith("Spotify.exe"))) {
			System.out.println("SCENE note: no Spotify here");
			return;
		}
		client(mc -> Modules.SPOTIFY.setEnabled(true));
		c.waitFor(mc -> song() != null, 300);
		c.waitTicks(30);
		shot("spotify");
		if (song().title().startsWith("Nyx test")) {
			int[] keys = {InputConstants.KEY_J, InputConstants.KEY_K, InputConstants.KEY_H};
			client(mc -> {
				for (var s : Modules.SPOTIFY.settings) {
					if (s instanceof dev.nyxclient.module.Setting.Key k) k.set(keys[List.of("play_key", "next_key", "previous_key").indexOf(k.id)]);
				}
			});
			c.getInput().pressKey(keys[0]);
			c.waitFor(mc -> !song().playing(), 100);
			shot("spotify-paused");
			c.getInput().pressKey(keys[0]);
			c.waitFor(mc -> song().playing(), 100);
			c.getInput().pressKey(keys[1]);
			c.waitFor(mc -> song().title().endsWith("Two"), 100);
			c.getInput().pressKey(keys[2]);
			c.waitFor(mc -> song().title().endsWith("One"), 100);
			c.getInput().pressKey(o -> o.keyChat);
			c.waitForScreen(net.minecraft.client.gui.screens.ChatScreen.class);
			double[] at = c.computeOnClient(mc -> {
				var m = Modules.SPOTIFY;
				float s = m.scale.get(), k = dev.nyxclient.ui.Ui.k() * (float) mc.getWindow().getGuiScale();
				float x = dev.nyxclient.ui.HudLayer.clamp(m.x.get() * dev.nyxclient.ui.Ui.width(), dev.nyxclient.ui.Ui.width() - m.width() * s);
				float y = dev.nyxclient.ui.HudLayer.clamp(m.y.get() * dev.nyxclient.ui.Ui.height(), dev.nyxclient.ui.Ui.height() - m.height() * s);
				return new double[] {(x + (m.width() - 27) * s) * k, (y + 31.5f * s) * k};
			});
			c.getInput().setCursorPos(at[0], at[1]);
			c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			c.waitFor(mc -> !song().playing(), 100);
			closeScreen();
		}
		client(mc -> Modules.SPOTIFY.setEnabled(false));
		check(song() == null, "the Spotify helper still runs");
	}

	private void drop() {
		c.getInput().pressKey(o -> o.keyDrop);
		c.waitTicks(2);
	}

	private void lock() {
		client(mc -> {
			Modules.ITEM_LOCK.setEnabled(true);
			Modules.LOCKED_ITEMS.set("");
			Modules.LOCK_DROP.set("Never");
		});
		cmd("item replace entity @s hotbar.0 with diamond_sword", "item replace entity @s hotbar.1 with stone 5");
		inventory();
		hover(36);
		c.getInput().pressKey(InputConstants.KEY_L);
		c.waitTicks(1);
		check(Modules.LOCKED_ITEMS.get().equals("minecraft:diamond_sword"), "the sword should be locked, got '" + Modules.LOCKED_ITEMS.get() + "'");
		drop();
		drop();
		check(inv(0).equals("diamond_sword 1"), "drop in the inventory");
		// Moving it around is fine, throwing it out of the window is not.
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		check(inv(0).isEmpty(), "a locked item can be picked up");
		c.getInput().setCursorPos(20, 20);
		c.waitTicks(2);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		check(c.computeOnClient(mc -> mc.player.containerMenu.getCarried().is(net.minecraft.world.item.Items.DIAMOND_SWORD)), "thrown out of the window");
		hover(36);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		c.takeScreenshot("lock");
		closeScreen();
		client(mc -> mc.player.getInventory().setSelectedSlot(0));
		drop();
		drop();
		check(inv(0).equals("diamond_sword 1"), "drop in game");
		client(mc -> Modules.LOCK_DROP.set("Press twice"));
		c.waitTicks(20);
		drop();
		c.takeScreenshot("lock-again");
		check(inv(0).equals("diamond_sword 1"), "the first press must not drop it");
		c.waitTicks(20);
		drop();
		check(inv(0).equals("diamond_sword 1"), "two slow presses must not drop it");
		c.waitTicks(20);
		c.getInput().holdKeyFor(o -> o.keyDrop, 10);
		c.waitTicks(2);
		check(inv(0).equals("diamond_sword 1"), "holding the key must not drop it");
		c.waitTicks(20);
		drop();
		drop();
		check(inv(0).isEmpty(), "two quick presses drop it");
		client(mc -> mc.player.getInventory().setSelectedSlot(1));
		drop();
		check(inv(1).equals("stone 4"), "other items still drop");

		client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.ClickGui().show(Modules.ITEM_LOCK)));
		c.waitTicks(15);
		c.takeScreenshot("lock-menu");
		// The search field, right of "Locked items"; the menu of Nyx+ is taller.
		c.getInput().setCursorPos(846, Modules.PLUS ? 250 : 276);
		c.waitTicks(2);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(2);
		c.getInput().typeChars("totem");
		c.getInput().pressKey(InputConstants.KEY_RETURN);
		c.waitTicks(15);
		c.takeScreenshot("lock-search");
		check(Modules.LOCKED_ITEMS.get().contains("totem_of_undying"), "search and Enter lock a totem, got " + Modules.LOCKED_ITEMS.get());
		client(mc -> Modules.LOCKED_ITEMS.set(""));
	}

	private void camera() {
		cmd("tp @s 0.5 -60 0.5 0 10");
		client(mc -> Modules.CAMERA_TIME.set(1f));
		String[] views = {"back", "front", "first"};
		for (String view : views) {
			c.getInput().pressKey(o -> o.keyTogglePerspective);
			double half = onTheWay();
			c.takeScreenshot("camera-to-" + view);
			c.waitTicks(26);
			double end = away();
			System.out.println("SCENE camera " + view + " halfway " + half + " then " + end);
			check(view.equals("first") ? half > 0.5 && half < 3.8 && end < 0.01 : end > 3.5, "view " + view + " " + half + " " + end);
			if (view.equals("back")) check(half > 0.5 && half < 3.5, "should be on its way: " + half);
		}
		client(mc -> Modules.FREELOOK.setEnabled(true));
		c.getInput().holdKey(InputConstants.KEY_LALT);
		c.waitTicks(25);
		client(mc -> Modules.FREELOOK.yaw = 90);
		c.waitTicks(3);
		check(away() > 3.5, "freelook goes behind you " + away());
		c.getInput().releaseKey(InputConstants.KEY_LALT);
		double back = onTheWay();
		c.takeScreenshot("freelook-return");
		c.waitTicks(26);
		check(back > 0.3 && back < 3.8 && away() < 0.01, "freelook glides back " + back + " " + away());
		client(mc -> Modules.FREELOOK.setEnabled(false));
		client(mc -> Modules.CAMERA_TIME.set(0.4f));
		cmd("gamemode spectator @s", "setblock ~ ~ ~3 stone", "tp @s 0.5 -60 0.5 0 30");
		client(mc -> Modules.OUTLINE.setEnabled(true));
		c.waitTicks(5);
		c.takeScreenshot("spectator");
		client(mc -> {
			Modules.OUTLINE.setEnabled(false);
			Modules.FULLBRIGHT.setEnabled(false);
			Modules.FULLBRIGHT.setKey(InputConstants.KEY_B);
		});
		c.getInput().holdKey(InputConstants.KEY_F3);
		c.getInput().pressKey(InputConstants.KEY_B);
		c.waitTicks(2);
		c.getInput().releaseKey(InputConstants.KEY_F3);
		c.waitTicks(1);
		check(!Modules.FULLBRIGHT.enabled(), "F3+B must not switch a module");
		c.getInput().pressKey(InputConstants.KEY_B);
		c.waitTicks(2);
		check(Modules.FULLBRIGHT.enabled(), "B alone does");
		client(mc -> {
			Modules.FULLBRIGHT.setEnabled(false);
			Modules.FULLBRIGHT.setKey(0);
			mc.debugEntries.toggleStatus(net.minecraft.client.gui.components.debug.DebugScreenEntries.ENTITY_HITBOXES);
		});
	}

	private void hand() {
		cmd("time set midnight", "item replace entity @s hotbar.0 with diamond_sword", "item replace entity @s weapon.offhand with shield");
		client(mc -> {
			mc.player.getInventory().setSelectedSlot(0);
			Modules.AURA.setEnabled(true);
		});
		c.waitTicks(20);
		c.takeScreenshot("hand-aura");
		cmd("item replace entity @s weapon.offhand with air");
		client(mc -> mc.player.getInventory().setSelectedSlot(4));
		c.waitTicks(20);
		c.takeScreenshot("hand-aura-empty");
		client(mc -> {
			Modules.AURA.setEnabled(false);
			mc.player.getInventory().setSelectedSlot(0);
		});
		cmd("item replace entity @s weapon.offhand with torch");
		c.waitTicks(20);
		c.takeScreenshot("hand-plain");
		client(mc -> {
			Modules.HAND.setEnabled(true);
			Modules.HAND_SIZE.set(0.6f);
			Modules.HAND_X.set(-0.15f);
			Modules.HAND_ROLL.set(30f);
		});
		c.waitTicks(3);
		c.takeScreenshot("hand-view");
		cmd("item replace entity @s weapon.offhand with air");
		client(mc -> mc.player.getInventory().setSelectedSlot(4));
		c.waitTicks(20);
		c.takeScreenshot("hand-view-empty");
		client(mc -> {
			Modules.HAND.setEnabled(false);
			Modules.HAND_SIZE.set(1f);
			Modules.HAND_X.set(0f);
			Modules.HAND_ROLL.set(0f);
		});
		cmd("time set noon");
	}

	/** Waits for a moment in the middle of the glide: it goes by the clock, and ticks can be slow. */
	private double onTheWay() {
		double now = away();
		for (int i = 0; i < 20 && !(now > 0.5 && now < 3.5); i++) {
			c.waitTick();
			now = away();
		}
		return now;
	}

	private double away() {
		return c.computeOnClient(mc -> mc.gameRenderer.mainCamera().position().distanceTo(mc.player.getEyePosition()));
	}

	private void sort() {
		client(mc -> Modules.SORT.setEnabled(true));
		cmd("setblock ~ ~ ~2 chest{Items:[{Slot:3b,id:\"dirt\",count:20},{Slot:5b,id:\"stone\",count:64},{Slot:9b,id:\"dirt\",count:50},{Slot:13b,id:\"diamond_sword\",count:1},{Slot:20b,id:\"apple\",count:3},{Slot:24b,id:\"bundle\",count:1},{Slot:26b,id:\"stone\",count:10}]}",
			"item replace entity @s inventory.1 with dirt 5", "item replace entity @s inventory.10 with apple 5", "item replace entity @s inventory.25 with dirt 9",
			"tp @s 0.5 -60 0.5 0 45");
		c.getInput().pressKey(o -> o.keyUse);
		c.waitFor(mc -> mc.gui.screen() instanceof AbstractContainerScreen<?>);
		hover(0);
		c.takeScreenshot("sort-before");
		c.getInput().pressKey(InputConstants.KEY_R);
		c.waitTicks(30);
		c.takeScreenshot("sort-after");
		String chest = world.getServer().computeOnServer(s -> {
			StringBuilder b = new StringBuilder();
			var menu = s.getPlayerList().getPlayers().getFirst().containerMenu;
			for (int i = 0; i < 27; i++) b.append(name(menu.slots.get(i).getItem())).append(',');
			return b.toString();
		});
		check(chest.startsWith("stone 64,stone 10,dirt 64,dirt 6,apple 3,diamond_sword 1,,"), "chest on the server: " + chest);
		check(chest.contains("bundle 1"), "the bundle stays: " + chest);
		hover(30);
		c.getInput().pressKey(InputConstants.KEY_R);
		c.waitTicks(20);
		check((inv(9) + inv(10)).equals("dirt 14apple 5"), "inventory: " + inv(9) + " " + inv(10));
	}

	private void hotbar() {
		client(mc -> {
			Modules.HOTBAR_SCROLL.setEnabled(true);
			mc.player.getInventory().setSelectedSlot(2);
		});
		cmd("item replace entity @s hotbar.2 with stone", "item replace entity @s inventory.2 with dirt", "item replace entity @s inventory.11 with apple", "item replace entity @s inventory.20 with bread");
		c.getInput().holdKey(InputConstants.KEY_X);
		c.waitTicks(2);
		c.getInput().scroll(1);
		c.waitTicks(4);
		check((inv(2) + inv(11) + inv(20) + inv(29)).equals("bread 1stone 1dirt 1apple 1"), "up: " + inv(2) + inv(11) + inv(20) + inv(29));
		c.getInput().scroll(-1);
		c.waitTicks(4);
		check((inv(2) + inv(11) + inv(20) + inv(29)).equals("stone 1dirt 1apple 1bread 1"), "down: " + inv(2) + inv(11) + inv(20) + inv(29));
		c.getInput().releaseKey(InputConstants.KEY_X);
	}

	private static String on() {
		return String.join(",", Modules.all().stream().filter(m -> m.canToggle() && m != Modules.PANIC && m.enabled()).map(m -> m.id).toList());
	}

	private void panic() {
		client(mc -> Modules.PANIC.setKey(InputConstants.KEY_K));
		String before = c.computeOnClient(mc -> on());
		c.getInput().pressKey(InputConstants.KEY_K);
		c.waitTicks(5);
		c.takeScreenshot("panic");
		check(c.computeOnClient(mc -> on()).isEmpty(), "everything off, still on: " + on());
		c.getInput().pressKey(InputConstants.KEY_K);
		c.waitTicks(2);
		check(before.equals(c.computeOnClient(mc -> on())), "the same modules come back");
		client(mc -> Modules.PANIC.setKey(0));
	}

	private void profiles() {
		// Saved on another thread: it still has to arrive.
		client(mc -> {
			Modules.MOTE_COUNT.set(340f);
			dev.nyxclient.module.Config.markDirty();
			dev.nyxclient.module.Config.saveIfDirty();
			dev.nyxclient.Stats.save();
		});
		c.waitTicks(20);
		var saved = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("nyxclient");
		try {
			check(java.nio.file.Files.readString(saved.resolve("config.json")).contains("340"), "the settings were not saved");
			check(java.nio.file.Files.readString(saved.resolve("stats.json")).contains("launches"), "the stats were not saved");
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		client(mc -> {
			Modules.PROFILES.setEnabled(true);
			Modules.FULLBRIGHT.setEnabled(false);
		});
		c.waitTicks(2);
		profile("2");
		client(mc -> Modules.FULLBRIGHT.setEnabled(true));
		profile("1");
		check(!Modules.FULLBRIGHT.enabled(), "profile 1 had it off");
		check(Modules.PROFILES.enabled(), "profiles itself stays on");
		profile("2");
		check(Modules.FULLBRIGHT.enabled(), "profile 2 had it on");
		profile("1");
	}

	@SuppressWarnings("unchecked")
	private void profile(String n) {
		client(mc -> ((dev.nyxclient.module.Setting<String>) Modules.PROFILES.settings.getFirst()).set(n));
		c.waitTicks(2);
	}

	private void keybinds() {
		client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.ClickGui()));
		c.waitTicks(15);
		client(mc -> Modules.SMOOTH_F5.setKey(Modules.ZOOM.key()));
		// "Keybinds" in the sidebar, under HUD.
		double[] at = c.computeOnClient(mc -> {
			float k = dev.nyxclient.ui.Ui.k() * (float) mc.getWindow().getGuiScale();
			float wx = (dev.nyxclient.ui.Ui.width() - 560) / 2f, wy = (dev.nyxclient.ui.Ui.height() - 360) / 2f;
			return new double[] {(wx + 50) * k, (wy + 112) * k};
		});
		c.getInput().setCursorPos(at[0], at[1]);
		c.waitTicks(2);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(15);
		c.takeScreenshot("keybinds");
		client(mc -> {
			Modules.SMOOTH_F5.setKey(0);
			for (Module m : Modules.all()) if (m.id.equals("module_list")) m.setEnabled(true);
		});
		closeScreen();
		c.waitTicks(15);
		c.takeScreenshot("module-list");
	}

	private void shots() {
		client(mc -> {
			mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxShotScreen(null));
		});
		c.waitTicks(40);
		c.takeScreenshot("gallery");
		c.getInput().setCursorPos(400, 300);
		c.waitTicks(2);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(40);
		c.takeScreenshot("gallery-large");
	}

	private void font() {
		cmd("time set noon", "scoreboard objectives add t dummy {text:\"JUMBO SMP\",color:yellow,bold:true}", "scoreboard objectives setdisplay sidebar t",
			"bossbar add a {text:\"☠ Join our Discord and submit an application! (/apply)\",color:red,shadow_color:-16777216}", "bossbar set a players @s",
			"give @s stone 48", "give @s dirt 25", "xp set @s 9 levels", "title @s actionbar {text:\"☠ ᴛʜɪs ɪs ᴀɴ ᴇxᴀᴍᴘʟᴇ ᴛᴇxᴛ\"}");
		String[] rows = {"☠ strezcik | 45", "☠ Rank: JUMBO+", "❤ Money: 168M", "⚡ ᴋɪʟʟs: 0", "ᴊᴜᴍʙᴏsᴍᴘ.ɴᴇᴛ"};
		for (int i = 0; i < rows.length; i++) {
			cmd("scoreboard players set r" + i + " t " + (9 - i), "scoreboard players display name r" + i + " t {text:\"" + rows[i] + "\",color:" + (i % 2 == 0 ? "green" : "gold") + "}");
		}
		cmd("summon text_display ~-1.5 ~1.2 ~4 {billboard:center,shadow:1b,background:0,text:[{text:\"☠ ᴄᴏᴍᴍᴀɴᴅ: /shop\\n\",color:blue},{text:\"Browse and buy items\\nfrom our server shop\\n\",color:white},{text:\"▶ CLICK To View ◀\",color:yellow,underlined:true,bold:true}]}",
			"summon text_display ~1.8 ~1.6 ~4 {billboard:center,see_through:1b,text:[{text:\"See-through 0123456789\\n\"},{text:\"italic\",italic:true}]}",
			"setblock ~ ~ ~4 oak_sign[rotation=8]{front_text:{messages:[\"Sign text\",\"line 2\",\"❤ heart\",\"1234\"],has_glowing_text:1b,color:\"red\"}}");
		client(mc -> mc.gui.hud.getChat().clearMessages(true));
		cmd("tellraw @s {text:\"▶ discord.gg/test [Server] 12345\",color:aqua,shadow_color:-16777216}", "tellraw @s {text:\"plain line, same start?\"}");
		c.waitTicks(20);
		c.takeScreenshot("font");
		c.getInput().holdKey(o -> o.keyPlayerList);
		c.waitTicks(10);
		c.takeScreenshot("font-tab");
		c.getInput().releaseKey(o -> o.keyPlayerList);
		// A server's colours are never changed, not even the nearly black ends of a gradient.
		int[] colors = {0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF, 0, 0x14001F, 0x2A0A3C, 0x1E1E1E, 0x3C3C3C, 0x000050};
		client(mc -> {
			var all = net.minecraft.network.chat.Component.empty();
			for (int rgb : colors) all.append(net.minecraft.network.chat.Component.literal(String.format("%06X\n", rgb)).withColor(rgb));
			check(dev.nyxclient.ui.VanillaStyle.readable(0xFF404040) == 0xFFE8E8EC, "vanilla's dark labels stay dark");
			mc.gui.hud.getTabList().setFooter(all);
		});
		cmd("scoreboard objectives setdisplay list t");
		c.getInput().holdKey(o -> o.keyPlayerList);
		c.waitTicks(10);
		try {
			var image = javax.imageio.ImageIO.read(c.takeScreenshot("font-colors").toFile());
			for (int rgb : colors) {
				int found = 0;
				for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) if ((image.getRGB(x, y) & 0xFFFFFF) == rgb) found++;
				check(found > 40, String.format("%06X is drawn in another colour, %d pixels", rgb, found));
			}
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		client(mc -> Modules.FONT.setEnabled(false));
		c.waitTicks(10);
		c.takeScreenshot("font-colors-vanilla");
		client(mc -> {
			Modules.FONT.setEnabled(true);
			mc.gui.hud.getTabList().setFooter(null);
		});
		c.getInput().releaseKey(o -> o.keyPlayerList);
		cmd("bossbar remove a", "scoreboard objectives remove t", "kill @e[type=text_display]", "setblock ~ ~ ~4 air", "title @s subtitle {text:\"Second line, 123\",color:gray}", "title @s title {text:\"Victory\",color:gold,bold:true}", "title @s actionbar {text:\"Action bar line\"}");
		c.waitTicks(25);
		c.takeScreenshot("font-title");
		cmd("title @s clear");
	}

	/** Letters a server's pack changes are the pack's, the others and unchanged copies stay Nyx's. */
	private void packfont() {
		cmd("time set noon", "tellraw @s {text:\"ABC abc 123 \u00e9 plain line\",color:gold}", "title @s times 0 2000 0", "title @s title {text:\"ABC abc 123\"}",
			"summon text_display ~ ~1.2 ~4 {billboard:center,text:\"ABC abc 123\"}");
		try {
			var ascii = c.computeOnClient(mc -> {
				try (var in = mc.getResourceManager().open(net.minecraft.resources.Identifier.withDefaultNamespace("textures/font/ascii.png"))) {
					return in.readAllBytes();
				} catch (java.io.IOException e) {
					throw new java.io.UncheckedIOException(e);
				}
			});
			// The same picture upside down: every letter in it is another one.
			var image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(ascii));
			var turned = new java.awt.image.BufferedImage(image.getWidth(), image.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
			for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) turned.setRGB(x, y / 8 * 8 + 7 - y % 8, image.getRGB(x, y));
			var out = new java.io.ByteArrayOutputStream();
			javax.imageio.ImageIO.write(turned, "png", out);
			String some = "{\"providers\":[{\"type\":\"bitmap\",\"file\":\"test:mine.png\",\"height\":8,\"ascent\":7,\"chars\":[\"AB\"]}]}";

			shot("packfont-none", 10);
			pack("assets/minecraft/textures/font/ascii.png", ascii);
			changed("", "ABCabc123\u00e9");
			pack("assets/minecraft/font/default.json", some.getBytes(java.nio.charset.StandardCharsets.UTF_8), "assets/test/textures/mine.png", part(turned));
			shot("packfont-some", 10);
			changed("AB", "Cabc123\u00e9");
			pack("assets/minecraft/textures/font/ascii.png", out.toByteArray());
			shot("packfont-all", 10);
			changed("ABCabc123", "\u00e9");
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		client(mc -> mc.getDownloadedPackSource().popAll());
		c.waitTicks(10);
		c.waitFor(mc -> mc.gui.overlay() == null);
		changed("", "ABCabc123\u00e9");
		cmd("title @s reset", "title @s clear", "kill @e[type=text_display]");
	}

	/** The letters A and B of the letter picture. */
	private static byte[] part(java.awt.image.BufferedImage letters) throws java.io.IOException {
		var out = new java.io.ByteArrayOutputStream();
		javax.imageio.ImageIO.write(letters.getSubimage(8, 32, 16, 8), "png", out);
		return out.toByteArray();
	}

	private void changed(String theirs, String ours) {
		client(mc -> {
			theirs.chars().forEach(cp -> check(dev.nyxclient.ui.text.PackFonts.changes(cp), Character.toString(cp) + " should be the pack's"));
			ours.chars().forEach(cp -> check(!dev.nyxclient.ui.text.PackFonts.changes(cp), Character.toString(cp) + " should be Nyx's"));
		});
	}

	/** Loads a pack the way a server's is; names and contents take turns. */
	private void pack(Object... files) throws java.io.IOException {
		var id = java.util.UUID.randomUUID();
		var zip = java.nio.file.Files.createTempFile("nyx-pack", ".zip");
		try (var z = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(zip))) {
			z.putNextEntry(new java.util.zip.ZipEntry("pack.mcmeta"));
			z.write("{\"pack\":{\"description\":\"test\",\"pack_format\":34,\"supported_formats\":[34,999],\"min_format\":34,\"max_format\":999}}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
			for (int i = 0; i < files.length; i += 2) {
				z.putNextEntry(new java.util.zip.ZipEntry((String) files[i]));
				z.write((byte[]) files[i + 1]);
			}
		}
		client(mc -> {
			mc.getDownloadedPackSource().allowServerPacks();
			mc.getDownloadedPackSource().popAll();
			mc.getDownloadedPackSource().pushLocalPack(id, zip);
		});
		c.waitFor(mc -> mc.getResourceManager().listPacks().anyMatch(p -> p.packId().endsWith(id.toString())));
		c.waitTicks(5);
		c.waitFor(mc -> mc.gui.overlay() == null);
	}

	private void bars() {
		cmd("gamerule natural_health_regeneration false", "gamemode survival", "effect give @s absorption 60 1");
		c.waitTicks(10);
		c.takeScreenshot("bars-full");
		cmd("effect clear @s", "damage @s 9 generic");
		c.waitTicks(4);
		c.takeScreenshot("bars-hit");
		cmd("effect give @s hunger 60 255");
		c.waitTicks(60);
		cmd("damage @s 6 generic");
		c.waitTicks(40);
		c.takeScreenshot("bars-low");
		check(c.computeOnClient(mc -> mc.player.getHealth() <= 8), "health is low");
		cmd("gamemode creative", "effect clear @s", "effect give @s instant_health 1 5");
	}

	private void sky() {
		cmd("time set noon", "gamerule advance_time false");
		client(mc -> {
			mc.player.setXRot(-26);
			mc.player.setYRot(40);
			Modules.SKY_SPEED.set(0f);
		});
		for (String style : Modules.SKY_STYLE.options) {
			client(mc -> {
				Modules.SKY_STYLE.set(style);
				Modules.SKY.setEnabled(true);
			});
			long start = System.currentTimeMillis();
			c.waitTicks(4);
			c.waitFor(mc -> dev.nyxclient.ui.WorldSky.settled());
			System.out.println("SCENE sky " + style + " painted in " + (System.currentTimeMillis() - start) + " ms");
			c.waitTicks(4);
			c.takeScreenshot("sky-" + style.toLowerCase().replace(' ', '-'));
		}
		client(mc -> {
			Modules.SKY_STYLE.set("Star river");
			mc.player.setXRot(-35);
			mc.player.setYRot(-60);
		});
		c.waitTicks(40);
		c.takeScreenshot("sky-band");
		client(mc -> mc.player.setYRot(30));
		cmd("execute in minecraft:the_end run tp @s 0 80 0");
		world.getConnection().waitForChunksRender();
		c.waitTicks(10);
		c.takeScreenshot("sky-end");
		cmd("execute in minecraft:overworld run tp @s 0 -60 0");
		client(mc -> {
			Modules.SKY.setEnabled(false);
		});
	}

	private void wear() {
		cmd("time set noon", "gamerule advance_time false", "tp @s 0 -60 0 0 0");
		String[][] looks = {{"Demon horns", "Oni mask", "Off"}, {"Devil horns", "Skull mask", "Dragon"}, {"Ram horns", "Gas mask", "Off"}, {"Spiked crown", "Respirator", "Angel"},
			{"Halo", "Visor", "Dragon"}};
		client(mc -> {
			Modules.COSMETICS.setEnabled(true);
			Modules.CAMERA_TIME.set(0.1f);
			Modules.FREELOOK.setEnabled(true);
			mc.player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.CAMERA_DISTANCE).setBaseValue(1.8);
		});
		c.getInput().holdKey(InputConstants.KEY_LALT);
		c.waitTicks(3);
		for (int i = 0; i < looks.length * 2; i++) {
			int n = i / 2;
			String look = i % 2 == 0 ? "White" : "Black";
			client(mc -> {
				Modules.HEAD_WEAR.set(looks[n][0]);
				Modules.FACE_WEAR.set(looks[n][1]);
				Modules.WING_STYLE.set(looks[n][2]);
				Modules.WING_LOOK.set(look);
				Modules.HEAD_LOOK.set(look);
				Modules.FACE_LOOK.set(look);
			});
			float[][] from = {{180, 5}, {130, 12}, {-100, 0}, {-30, -20}, {160, -35}, {200, 50}};
			for (int v = 0; v < from.length; v++) {
				float yaw = from[v][0], pitch = from[v][1];
				if (look.equals("Black") && v > 1) continue;
				client(mc -> {
					Modules.FREELOOK.yaw = yaw;
					Modules.FREELOOK.pitch = pitch;
				});
				c.waitTicks(2);
				c.takeScreenshot("wear-" + n + look.charAt(0) + v);
			}
		}
		client(mc -> {
			Modules.HEAD_WEAR.set("Off");
			Modules.FACE_WEAR.set("Off");
			Modules.WING_STYLE.set("Off");
			Modules.FREELOOK.yaw = 20;
			Modules.FREELOOK.pitch = 12;
		});
		for (String cape : List.of("Smoke", "Black sun", "Black hole", "Starfall", "Storm", "Liquid", "Contours")) {
			client(mc -> {
				Modules.CAPE.set(cape);
				Modules.WING_STYLE.set(cape.equals("Storm") ? "Angel" : cape.equals("Liquid") ? "Dragon" : "Off");
			});
			c.waitTicks(12);
			c.takeScreenshot("cape-" + cape.toLowerCase().replace(' ', '-') + "-a");
			c.waitTicks(14);
			c.takeScreenshot("cape-" + cape.toLowerCase().replace(' ', '-') + "-b");
		}
		// Clear parts with water behind them, and in front of them.
		cmd("fill -30 -61 -30 30 -61 30 water", "setblock 0 -61 0 stone");
		client(mc -> {
			Modules.HEAD_WEAR.set("Demon horns");
			Modules.FACE_WEAR.set("Oni mask");
			Modules.WING_STYLE.set("Dragon");
			Modules.CAPE.set("Off");
			for (var look : List.of(Modules.HEAD_LOOK, Modules.FACE_LOOK, Modules.WING_LOOK)) look.set("Clear");
			Modules.FREELOOK.yaw = 160;
			Modules.FREELOOK.pitch = 42;
		});
		c.waitTicks(20);
		c.takeScreenshot("clear-over-water");
		cmd("setblock 0 -61 0 water", "fill -3 -63 -3 3 -62 3 water");
		c.waitTicks(25);
		c.takeScreenshot("clear-in-water");
		cmd("fill -30 -61 -30 30 -61 30 grass_block", "fill -3 -63 -3 3 -62 3 dirt", "tp @s 0 -60 0 0 0");
		c.getInput().releaseKey(InputConstants.KEY_LALT);
		c.waitTicks(5);
		client(mc -> {
			Modules.FREELOOK.setEnabled(false);
			Modules.CAMERA_TIME.set(0.4f);
			mc.player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.CAMERA_DISTANCE).setBaseValue(4);
		});
		client(mc -> {
			Modules.COSMETICS.setEnabled(false);
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		});
	}

	private void blocks() {
		cmd("time set noon", "gamerule advance_time false", "tp @s 0 -60 0 0 10");
		String[] row = {"stone", "andesite", "deepslate", "diamond_ore", "deepslate_iron_ore", "bedrock", "netherrack", "ancient_debris", "soul_sand", "end_stone", "stone_stairs", "oak_planks"};
		for (int i = 0; i < row.length; i++) cmd("fill ~" + (6 - i) + " ~ ~7 ~" + (6 - i) + " ~2 ~7 " + row[i]);
		cmd("fill ~3 ~3 ~7 ~-3 ~4 ~7 ancient_debris");
		blocks("vanilla", () -> { });
		blocks("antileak", () -> Modules.ANTI_LEAK.setEnabled(true));
		blocks("debris", () -> Modules.DEBRIS.setEnabled(true));
		client(mc -> Modules.ANTI_LEAK.setEnabled(false));
		cmd("time set midnight");
		blocks("glow", () -> { });
		cmd("time set noon");
		blocks("saturated", () -> Modules.SATURATION.setEnabled(true));
		blocks("grey", () -> Modules.SATURATION_AMOUNT.set(0f));
		client(mc -> {
			Modules.SATURATION.setEnabled(false);
			Modules.DEBRIS.setEnabled(false);
		});
		cmd("fill ~6 ~ ~7 ~-6 ~4 ~7 air");
	}

	private void blocks(String name, Runnable change) {
		client(mc -> change.run());
		c.waitTicks(5);
		world.getConnection().waitForChunksRender();
		c.waitTicks(3);
		c.takeScreenshot("blocks-" + name);
	}

	/** What a screen recorder gets, taken by a program outside the game. */
	private void recorded(String name) {
		String cap = System.getenv("NYX_CAPTURE");
		if (cap == null) return;
		int[] at = new int[2];
		client(mc -> {
			org.lwjgl.sdl.SDLVideo.SDL_SetWindowPosition(mc.getWindow().handle(), 60, 60);
			org.lwjgl.sdl.SDLVideo.SDL_SetWindowAlwaysOnTop(mc.getWindow().handle(), true);
		});
		c.waitTicks(10);
		c.runOnClient(mc -> {
			try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
				var x = stack.mallocInt(1);
				var y = stack.mallocInt(1);
				org.lwjgl.sdl.SDLVideo.SDL_GetWindowPosition(mc.getWindow().handle(), x, y);
				at[0] = x.get(0);
				at[1] = y.get(0);
			}
		});
		try {
			new ProcessBuilder("python", "-I", cap, name, "" + at[0], "" + at[1], "" + ProcessHandle.current().pid()).inheritIO().start().waitFor();
		} catch (java.io.IOException | InterruptedException e) {
			throw new AssertionError(e);
		}
		client(mc -> {
			org.lwjgl.sdl.SDLVideo.SDL_SetWindowAlwaysOnTop(mc.getWindow().handle(), false);
			org.lwjgl.sdl.SDLVideo.SDL_SetWindowPosition(mc.getWindow().handle(), -8000, -8000);
		});
	}

	/** Lets captures see the private window, to check what it shows. */
	private void uncover(boolean seen) {
		client(mc -> {
			try {
				var f = dev.nyxclient.ui.StreamGuard.class.getDeclaredField("window");
				f.setAccessible(true);
				org.lwjgl.system.JNI.callPI(f.getLong(null), seen ? 0 : 0x11, org.lwjgl.system.windows.User32.getLibrary().getFunctionAddress("SetWindowDisplayAffinity"));
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	/** In fullscreen too, the private window lies exactly above the game, whichever was first. */
	private void guardFullscreen() {
		for (boolean exclusive : new boolean[] {false, true}) for (boolean first : new boolean[] {true, false}) {
			client(mc -> {
				Modules.STREAM_GUARD.setEnabled(!first);
				mc.options.exclusiveFullscreen().set(exclusive);
			});
			c.waitTicks(5);
			client(mc -> mc.getWindow().setFullscreen(true));
			c.waitTicks(10);
			client(mc -> Modules.STREAM_GUARD.setEnabled(true));
			c.waitTicks(20);
			String name = (exclusive ? "exclusive" : "borderless") + (first ? "-on-inside" : "-on-before");
			uncover(true);
			c.waitTicks(3);
			String got = c.computeOnClient(mc -> windows(mc));
			System.out.println("SCENE guard " + name + " " + got);
			String cap = System.getenv("NYX_FULLCAP");
			if (cap != null) try {
				new ProcessBuilder("python", "-I", cap, name, "" + ProcessHandle.current().pid()).inheritIO().start().waitFor();
			} catch (java.io.IOException | InterruptedException e) {
				throw new AssertionError(e);
			}
			uncover(false);
			check(got.contains("above=1 ") && got.contains("real=false"), "you can't see your own picture in " + name + ": " + got);
			client(mc -> Modules.STREAM_GUARD.setEnabled(false));
			c.waitTicks(10);
			check(c.computeOnClient(mc -> mc.getWindow().isExclusiveFullscreen()) == exclusive, "the fullscreen setting is not back after " + name);
			client(mc -> {
				mc.getWindow().setFullscreen(false);
				Modules.STREAM_GUARD.setEnabled(true);
			});
			c.waitTicks(10);
		}
		client(mc -> mc.options.exclusiveFullscreen().set(false));
	}

	private static String windows(Minecraft mc) {
		try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
			var f = dev.nyxclient.ui.StreamGuard.class.getDeclaredField("window");
			f.setAccessible(true);
			long mine = f.getLong(null), game = org.lwjgl.sdl.SDLProperties.SDL_GetPointerProperty(org.lwjgl.sdl.SDLVideo.SDL_GetWindowProperties(mc.getWindow().handle()), org.lwjgl.sdl.SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0L);
			var a = org.lwjgl.system.windows.RECT.calloc(stack);
			var b = org.lwjgl.system.windows.RECT.calloc(stack);
			org.lwjgl.system.windows.User32.GetWindowRect(null, mine, a);
			org.lwjgl.system.windows.User32.GetWindowRect(null, game, b);
			long next = org.lwjgl.system.windows.User32.getLibrary().getFunctionAddress("GetWindow");
			int above = 0;
			long at = game;
			while (at != 0 && at != mine) {
				at = org.lwjgl.system.JNI.callPP(at, 3, next);
				above++;
			}
			return "above=" + (at == mine ? above : "NO") + " mine=" + a.left() + "," + a.top() + "," + a.right() + "," + a.bottom() + " game=" + b.left() + "," + b.top() + "," + b.right() + "," + b.bottom()
				+ " size=" + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight() + " real=" + mc.getWindow().isExclusiveFullscreen()
				+ " front=" + ((org.lwjgl.sdl.SDLVideo.SDL_GetWindowFlags(mc.getWindow().handle()) & 0x200L) != 0) + " ex=" + Long.toHexString(org.lwjgl.system.windows.User32.GetWindowLongPtr(null, mine, -20)) + "/" + Long.toHexString(org.lwjgl.system.windows.User32.GetWindowLongPtr(null, game, -20));
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private void guard() {
		cmd("time set noon", "tp @s 0.5 -60 0.5 0 5", "item replace entity @s hotbar.0 with diamond_sword");
		List<Module> all = java.util.stream.Stream.of("watermark", "inventory", "saturation", "hand_aura", "bloom").map(this::module).toList();
		client(mc -> {
			all.forEach(m -> m.setEnabled(true));
			Modules.SATURATION_AMOUNT.set(0f);
			Modules.GLINT.setEnabled(true);
			Modules.STREAM_GUARD.setEnabled(true);
		});
		c.waitTicks(10);
		check(Modules.STREAM_GUARD.enabled(), "switched itself off");
		check(!Modules.GLINT.enabled(), "the glint shows in both pictures");
		guardFullscreen();
		recorded("world");
		uncover(true);
		recorded("world-yours");
		uncover(false);
		client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.ClickGui()));
		c.waitTicks(10);
		recorded("menu");
		client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.NyxPauseScreen()));
		c.waitTicks(10);
		recorded("pause");
		client(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
		c.waitTicks(10);
		recorded("inventory");
		closeScreen();
		cmd("time set midnight", "effect clear @s");
		client(mc -> Modules.FULLBRIGHT.setEnabled(true));
		c.waitTicks(30);
		recorded("night");
		client(mc -> Modules.FULLBRIGHT.setEnabled(false));
		cmd("time set noon");
		// Panic in the middle of it: what the guard had paused must not come back by itself.
		client(mc -> Modules.PANIC.setEnabled(true));
		c.waitTicks(3);
		check(!Modules.GLINT.enabled() && !Modules.STREAM_GUARD.enabled(), "back on in spite of panic");
		client(mc -> Modules.PANIC.setEnabled(false));
		c.waitTicks(3);
		check(Modules.STREAM_GUARD.enabled(), "gone after panic");
		shot("guard-yours");
		client(mc -> {
			Modules.STREAM_GUARD.setEnabled(false);
			all.forEach(m -> m.setEnabled(false));
		});
		c.waitTicks(5);
		check(Modules.GLINT.enabled(), "the glint is not back");
		client(mc -> Modules.GLINT.setEnabled(false));
	}

	private void names() {
		String me = c.computeOnClient(mc -> mc.getUser().getName());
		client(mc -> {
			Modules.NAME_HIDE_AS.set("Someone " + me + "!");
			Modules.NAME_HIDE.setEnabled(true);
		});
		java.util.function.UnaryOperator<String> hide = s -> c.computeOnClient(mc -> dev.nyxclient.ui.NameHide.text(s));
		check(hide.apply(hide.apply("<" + me + "> hi")).equals("<Someone " + me + "!> hi"), "a name inside its replacement");
		client(mc -> Modules.NAME_HIDE_AS.set("Nobody"));
		for (String s : new String[] {me, "<" + me + "> hi", me.toLowerCase() + " and " + me, "\u00a7a" + me + "'s house"}) {
			check(!hide.apply(s).toLowerCase().contains(me.toLowerCase()) && hide.apply(s).contains("Nobody"), "leaked in " + hide.apply(s));
		}
		check(c.computeOnClient(mc -> {
			var line = new net.minecraft.client.renderer.state.gui.GuiTextRenderState(mc.font, net.minecraft.util.FormattedCharSequence.forward(me, net.minecraft.network.chat.Style.EMPTY), new org.joml.Matrix3x2f(), 0, 0, -1, 0, false, false, null);
			var out = new StringBuilder();
			((dev.nyxclient.mixin.TextStateAccess) (Object) line).nyx$text().accept((i, style, cp) -> {
				out.appendCodePoint(cp);
				return true;
			});
			return out.toString();
		}).equals("Nobody"), "leaked in menu text");
		for (String s : new String[] {me + "x", "x" + me, me + "_2", "hello", ""}) check(hide.apply(s).equals(s), "changed " + s);
		cmd("time set noon", "tp @s 0.5 -60 0.5 0 5", "tellraw @s {text:\"" + me + " joined\",color:\"yellow\"}", "title @s title {text:\"" + me + "\"}", "scoreboard objectives add n dummy \"Kills\"", "scoreboard objectives setdisplay sidebar n", "scoreboard players set @s n 5",
			"summon text_display 1.5 -58 5 {billboard:center,text:\"" + me + " was here\"}");
		module("watermark").setEnabled(true);
		c.getInput().holdKey(o -> o.keyPlayerList);
		c.waitTicks(20);
		c.takeScreenshot("name-hide");
		c.getInput().releaseKey(o -> o.keyPlayerList);
		client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.ClickGui().show(Modules.NAME_HIDE)));
		c.waitTicks(15);
		c.takeScreenshot("name-hide-menu");
		closeScreen();
		module("watermark").setEnabled(false);
		client(mc -> Modules.NAME_HIDE.setEnabled(false));
		cmd("scoreboard objectives remove n", "title @s clear", "kill @e[type=text_display]");
	}

	private void spoof() {
		cmd("time set noon", "tp @s 1234 -60 -777 0 20");
		client(mc -> {
			Modules.SPOOF.setEnabled(true);
			mc.gui.hud.getChat().clearMessages(true);
			mc.debugEntries.toggleDebugOverlay();
		});
		c.waitTicks(5);
		for (String s : new String[] {"1234 -60 -777", "X: 1234 Y: -60 Z: -777", "x: 1240", "Z: -780.5", "base [1300, 64, -800]!", "XYZ: 1234.500 / -60.00000 / -776.500",
			"Chunk: 77 -4 -49 [13 15 in r.2.-2.mca]", "Section-relative: 02 04 07"}) {
			String out = c.computeOnClient(mc -> dev.nyxclient.ui.CoordSpoof.text(s));
			System.out.println("SCENE spoof " + s + " -> " + out);
			// The made up chunk may be any number, also 1234.
			check(!out.matches(s.startsWith("Chunk") ? ".*(r\\.2\\.-2\\.|Chunk: 77 ).*" : ".*((?<![\\d-])(1234|1240|-777|-780|1300|-800|-776)(?!\\d)|r\\.2\\.-2\\.|Chunk: 77 ).*"), "leaked in " + out);
			check(!s.contains("-60") || out.contains("-60"), "Y changed in " + out);
		}
		for (String s : new String[] {"Kills: 45", "12:30:15", "18/12/2026", "1 64 99000", "Money: 168", "v1.2.3", "35 fps T: 120 (fifo) 60Hz", "2.3/50.0 ms, 24 tx"}) {
			check(c.computeOnClient(mc -> dev.nyxclient.ui.CoordSpoof.text(s)).equals(s), "changed " + s);
		}
		// At spawn nearly every small number is near you.
		cmd("tp @s 5 -60 8");
		c.waitTicks(5);
		for (String s : new String[] {"3x3x1", "3 x 3 x 1", "Hammer 3x3x1 (Tier 2)", "16x16x16", "3 x 3", "Diamond x 5", "100x50x100", "1, 2, 3", "1 64 9000", "x: 3000"}) {
			check(c.computeOnClient(mc -> dev.nyxclient.ui.CoordSpoof.text(s)).equals(s), "changed at spawn " + s);
		}
		for (String s : new String[] {"5 -60 8", "X: 5 Y: 3 Z: 8", "x: 5", "home 10 64 20", "5x-60x8", "died at 1234 -60 -777"}) {
			String out = c.computeOnClient(mc -> dev.nyxclient.ui.CoordSpoof.text(s));
			check(!out.equals(s) && !out.matches(".*(?<![\\d-])(5|10|8|20|1234|777)(?!\\d).*"), "leaked at spawn " + out);
		}
		cmd("tp @s 1234 -60 -777 0 20");
		c.waitTicks(5);
		cmd("summon text_display ~-1.5 ~1.5 ~4 {billboard:center,text:\"home 1234 -60 -777\"}", "tellraw @s \"You are at 1234 -60 -777\"");
		c.waitTicks(10);
		c.takeScreenshot("spoof");
		client(mc -> mc.debugEntries.toggleDebugOverlay());
		var xyz = (dev.nyxclient.module.hud.Coordinates) Modules.all().stream().filter(m -> m.id.equals("coordinates")).findFirst().orElseThrow();
		client(mc -> {
			xyz.setEnabled(true);
			xyz.showX.set(false);
			xyz.showZ.set(false);
		});
		c.waitTicks(10);
		c.takeScreenshot("spoof-y");
		client(mc -> {
			xyz.showX.set(true);
			xyz.showZ.set(true);
			Modules.SPOOF.setEnabled(false);
		});
		cmd("tp @s 0 -60 0");
	}

	private void shot(String name, int wait) {
		c.waitTicks(wait);
		c.takeScreenshot("rest-" + name);
	}

	private void with(Module m, Runnable run) {
		client(mc -> m.setEnabled(true));
		run.run();
		client(mc -> m.setEnabled(false));
	}

	private void rest() {
		cmd("time set noon", "tp @s 0.5 -60 0.5 0 15", "fill 0 -60 4 0 -60 4 oak_stairs", "summon cow 2.5 -60 5 {NoAI:1b}", "summon pig -2 -60 5 {NoAI:1b}");
		with(Modules.HITBOXES, () -> with(Modules.OUTLINE, () -> shot("boxes", 10)));
		with(Modules.CHUNKS, () -> shot("chunks", 5));
		cmd("item replace entity @s hotbar.0 with bow", "item replace entity @s hotbar.1 with arrow 5");
		client(mc -> mc.player.getInventory().setSelectedSlot(0));
		with(Modules.TRAJECTORY, () -> {
			c.getInput().holdKey(o -> o.keyUse);
			shot("bow", 25);
			client(mc -> mc.player.getInventory().setSelectedSlot(4));
			c.getInput().releaseKey(o -> o.keyUse);
		});
		client(mc -> mc.player.getInventory().setSelectedSlot(0));
		Module weather = Modules.all().stream().filter(m -> m.id.equals("clear_weather")).findFirst().orElseThrow();
		var kind = (dev.nyxclient.module.Setting.Choice) weather.settings.getFirst();
		String was = kind.get();
		client(mc -> kind.set("Thunder"));
		with(weather, () -> shot("thunder", 60));
		client(mc -> kind.set(was));
		with(Modules.SATURATION, () -> with(Modules.MOTION_BLUR, () -> {
			client(mc -> mc.player.turn(60, 0));
			shot("blur", 1);
		}));
		cmd("clear @s", "item replace entity @s armor.head with diamond_helmet", "item replace entity @s hotbar.0 with filled_map");
		client(mc -> {
			Modules.COSMETICS.setEnabled(true);
			Modules.HEAD_WEAR.set("Crown");
			Modules.WING_STYLE.set("Angel");
		});
		inventory();
		hover(36);
		shot("inventory", 10);
		closeScreen();
		client(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		c.getInput().holdKey(o -> o.keyShift);
		shot("sneak", 15);
		c.getInput().releaseKey(o -> o.keyShift);
		client(mc -> {
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
			Modules.COSMETICS.setEnabled(false);
		});
		Module sneak = Modules.all().stream().filter(m -> m.id.equals("toggle_sneak")).findFirst().orElseThrow();
		with(sneak, () -> {
			c.waitTicks(5);
			check(c.computeOnClient(mc -> mc.player.isShiftKeyDown()), "toggle sneak does not sneak");
		});
		c.waitTicks(3);
		check(!c.computeOnClient(mc -> mc.player.isShiftKeyDown()), "toggle sneak keeps sneaking");
		Module look = Modules.all().stream().filter(m -> m.id.equals("freelook")).findFirst().orElseThrow();
		float before = c.computeOnClient(mc -> mc.player.getYRot());
		client(mc -> look.setKey(InputConstants.KEY_K));
		with(look, () -> {
			c.getInput().holdKey(InputConstants.KEY_K);
			c.waitTicks(2);
			c.getInput().moveCursor(400, 0);
			shot("freelook", 5);
			check(c.computeOnClient(mc -> mc.player.getYRot()) == before, "freelook turned the player");
			c.getInput().releaseKey(InputConstants.KEY_K);
		});
		client(mc -> look.setKey(0));
	}

	/** Milliseconds a frame takes on the processor: the middle one of 150. */
	private double frame() {
		c.waitTicks(10);
		return c.computeOnClient(mc -> {
			long[] t = new long[150];
			for (int i = 0; i < t.length; i++) {
				long a = System.nanoTime();
				mc.renderFrame(true);
				t[i] = System.nanoTime() - a;
			}
			java.util.Arrays.sort(t);
			return t[t.length / 2] / 1e6;
		});
	}

	/** A busy server lobby with the settings in NYX_CONFIG: the usual frame, the worst ones and how much memory each one throws away. */
	private void lag() throws java.io.IOException {
		String config = System.getenv("NYX_CONFIG");
		if (config != null) {
			var file = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("nyxclient/config.json");
			java.nio.file.Files.createDirectories(file.getParent());
			java.nio.file.Files.copy(java.nio.file.Path.of(config), file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			client(mc -> dev.nyxclient.module.Config.load());
		}
		client(mc -> {
			mc.options.enableVsync().set(false);
			mc.options.framerateLimit().set(260);
		});
		String[] blocks = {"oak_fence[north=true,east=true,south=true,west=true]", "glass_pane[north=true,east=true]", "cobblestone_wall[up=true,north=low,south=tall]", "stone", "oak_stairs"};
		// One command block's worth: everything rides on one marker per row, so 300 of them take 15 commands.
		for (int row = 0; row < 15; row++) {
			StringBuilder ride = new StringBuilder();
			for (int i = 0; i < 20; i++) {
				ride.append(i == 0 ? "" : ",").append("{id:block_display,transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],scale:[1f,1f,1f],translation:[").append(i - 10).append("f,0f,0f]},").append(state(blocks[(row + i) % 5])).append('}');
			}
			cmd("summon block_display 0 " + (-59 + row / 5) + " " + (6 + row % 5 * 2) + " {Passengers:[" + ride + "]}");
		}
		for (int i = 0; i < 12; i++) cmd("summon text_display " + (i - 6) + " -56 8 {billboard:center,text:\"Lobby " + i + "\"}");
		cmd("give @s stone 640", "give @s iron_sword", "scoreboard objectives add t dummy {text:\"LOBBY\"}", "scoreboard objectives setdisplay sidebar t");
		for (int i = 0; i < 12; i++) cmd("scoreboard players set r" + i + " t " + i);
		c.waitTicks(60);
		for (int i = 0; i < 8; i++) {
			client(Scenes::awake);
			frame();
		}
		var threads = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
		long[] all = new long[250 * 40];
		long[] bytes = {0};
		for (int r = 0; r < 40; r++) {
			int from = r * 250;
			c.waitTicks(3);
			client(mc -> {
				awake(mc);
				long before = threads.getCurrentThreadAllocatedBytes();
				for (int i = 0; i < 250; i++) {
					long a = System.nanoTime();
					mc.renderFrame(true);
					all[from + i] = System.nanoTime() - a;
				}
				bytes[0] += threads.getCurrentThreadAllocatedBytes() - before;
			});
		}
		c.takeScreenshot("lag");
		java.util.Arrays.sort(all);
		System.out.printf("SCENE lag: usual %.2f ms, 1 in 100 %.2f, 1 in 1000 %.2f, worst %.2f %.2f %.2f, %d KB a frame%n", all[all.length / 2] / 1e6, all[all.length * 99 / 100] / 1e6,
			all[all.length * 999 / 1000] / 1e6, all[all.length - 3] / 1e6, all[all.length - 2] / 1e6, all[all.length - 1] / 1e6, bytes[0] / all.length / 1024);
	}

	/** The test's window is never in front and nobody touches the keys: both would slow the frames down on purpose. */
	private static void awake(net.minecraft.client.Minecraft mc) {
		try {
			var focused = com.mojang.blaze3d.platform.Window.class.getDeclaredField("focused");
			focused.setAccessible(true);
			focused.set(mc.getWindow(), true);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		mc.getFramerateLimitTracker().onInputReceived();
	}

	/** oak_fence[north=true] as a command writes it inside {}. */
	private static String state(String block) {
		int at = block.indexOf('[');
		if (at < 0) return "block_state:{id:\"" + block + "\"}";
		return "block_state:{id:\"" + block.substring(0, at) + "\",properties:{" + block.substring(at + 1, block.length() - 1).replace("=", ":\"").replace(",", "\",") + "\"}}";
	}

	private void speed() {
		boolean vsync = c.computeOnClient(mc -> mc.options.enableVsync().get());
		client(mc -> {
			mc.options.enableVsync().set(false);
			mc.options.framerateLimit().set(260);
			mc.gui.hud.getChat().clearMessages(true);
		});
		for (int i = 0; i < 5; i++) frame();
		double empty = frame();
		cmd("scoreboard objectives add t dummy {text:\"JUMBO SMP\",color:yellow}", "scoreboard objectives setdisplay sidebar t");
		for (int i = 0; i < 12; i++) cmd("scoreboard players set r" + i + " t " + i, "scoreboard players display name r" + i + " t {text:\"☠ ʀᴏᴡ " + i + ": 12345\",color:green}");
		for (int i = 0; i < 12; i++) cmd("tellraw @s {text:\"[Server] some longer chat line with words in it, number " + i + "\",color:aqua}");
		for (int i = 0; i < 12; i++) cmd("summon text_display " + (i - 6) + " -58 8 {billboard:center,text:\"☠ ᴄᴏᴍᴍᴀɴᴅ: /shop\\nBrowse and buy items\\nfrom our server shop " + i + "\"}");
		client(mc -> mc.gui.hud.getChat().clearMessages(false));
		for (int i = 0; i < 12; i++) cmd("tellraw @s {text:\"[Server] line " + i + " ᴡɪᴛʜ words and 12345 numbers in it\",color:aqua}");
		for (Module m : Modules.all()) if (m.category == dev.nyxclient.module.Category.HUD) client(mc -> m.setEnabled(true));
		for (int i = 0; i < 3; i++) frame();
		double full = frame();
		c.takeScreenshot("speed");
		client(mc -> Modules.FONT.setEnabled(false));
		double vanillaFont = frame();
		client(mc -> Modules.FONT.setEnabled(true));
		System.out.printf("SCENE speed: empty %.2f ms, everything on %.2f ms, with vanilla font %.2f ms%n", empty, full, vanillaFont);
		client(mc -> mc.options.enableVsync().set(vsync));
		cmd("scoreboard objectives remove t");
		check(full < 8, "a frame with everything on takes " + full + " ms");
	}

	/** Names on the list screen that is open, top to bottom. */
	private String rows() {
		return c.computeOnClient(mc -> {
			try {
				var m = dev.nyxclient.screen.menu.NyxListScreen.class.getDeclaredMethod("entries");
				m.setAccessible(true);
				StringBuilder b = new StringBuilder();
				for (Object o : (List<?>) m.invoke(mc.gui.screen())) {
					b.append(o instanceof net.minecraft.client.multiplayer.ServerData d ? d.name : ((net.minecraft.world.level.storage.LevelSummary) o).getLevelName()).append(' ');
				}
				return b.toString().trim();
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	/** Takes row a by its middle and lets go at row b; a picture on the way when named. */
	private void dragRow(double x, double a, double b, String name) {
		c.getInput().setCursorPos(x, 149 + a * 91);
		c.waitTicks(2);
		c.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		for (int i = 1; i <= 10; i++) {
			c.getInput().setCursorPos(x, 149 + (a + (b - a) * i / 10) * 91);
			c.waitTick();
			if (i == 6 && name != null) c.takeScreenshot("rest-" + name);
		}
		c.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(10);
	}

	/** Against a stand-in for Microsoft, Xbox and Minecraft: nobody signs in for real here. */
	private void account() throws Exception {
		var dir = java.nio.file.Files.createTempDirectory("nyx-accounts");
		String a = "11111111111111111111111111111111", b = "22222222222222222222222222222222", n = "33333333333333333333333333333333";
		java.nio.file.Files.writeString(dir.resolve("settings.json"), "{\"client_id\":\"test\",\"accounts\":[" +
			"{\"uuid\":\"" + a + "\",\"name\":\"Fresh\",\"access_token\":\"ta\",\"refresh_token\":\"ra\",\"xuid\":\"1\",\"expires_at\":9999999999}," +
			"{\"uuid\":\"" + b + "\",\"name\":\"Stale\",\"access_token\":\"tb\",\"refresh_token\":\"rb\",\"xuid\":\"2\",\"expires_at\":5}]}");
		var polls = new java.util.concurrent.atomic.AtomicInteger();
		var last = new java.util.concurrent.atomic.AtomicReference<>("");
		var http = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
		http.createContext("/", x -> {
			String in = new String(x.getRequestBody().readAllBytes()), path = x.getRequestURI().getPath(), out;
			int status = 200;
			if (path.endsWith("devicecode")) out = "{\"device_code\":\"dc\",\"user_code\":\"NYXTEST1\",\"verification_uri\":\"http://localhost\",\"interval\":1,\"expires_in\":900}";
			else if (path.endsWith("token") && in.contains("device_code") && polls.incrementAndGet() < 5) {
				status = 400;
				out = "{\"error\":\"authorization_pending\"}";
			} else if (path.endsWith("token")) {
				last.set(in.contains("refresh_token=rb") ? "b" : in.contains("device_code") ? "n" : "?");
				out = "{\"access_token\":\"ms\",\"refresh_token\":\"r2\"}";
			} else if (path.endsWith("authenticate")) out = "{\"Token\":\"xbl\",\"DisplayClaims\":{\"xui\":[{\"uhs\":\"u\"}]}}";
			else if (path.endsWith("authorize")) out = "{\"Token\":\"xsts\",\"DisplayClaims\":{\"xui\":[{\"uhs\":\"u\",\"xid\":\"77\"}]}}";
			else if (path.endsWith("login_with_xbox")) out = in.contains("XBL3.0 x=u;xsts") ? "{\"access_token\":\"mc-" + last.get() + "\",\"expires_in\":86400}" : "{}";
			else out = "{\"id\":\"" + (last.get().equals("b") ? b : n) + "\",\"name\":\"" + (last.get().equals("b") ? "Stale" : "Newcomer") + "\"}";
			byte[] data = out.getBytes();
			x.sendResponseHeaders(status, data.length);
			x.getResponseBody().write(data);
			x.close();
		});
		http.start();
		String clip = c.computeOnClient(mc -> mc.keyboardHandler.getClipboard());
		System.setProperty("nyx.launcher", dir.toString());
		dev.nyxclient.Accounts.route = u -> "http://127.0.0.1:" + http.getAddress().getPort() + java.net.URI.create(u).getPath();
		try {
			client(mc -> {
				dev.nyxclient.Accounts.load();
				var title = new dev.nyxclient.screen.menu.NyxTitleScreen();
				mc.gui.setScreen(title);
				try {
					var card = title.getClass().getDeclaredField("card");
					card.setAccessible(true);
					var tab = dev.nyxclient.ui.ProfileCard.class.getDeclaredField("tab");
					tab.setAccessible(true);
					tab.set(card.get(title), 4);
					((dev.nyxclient.ui.ProfileCard) card.get(title)).open = true;
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
			});
			c.waitTicks(40);
			c.takeScreenshot("account-list");
			for (String who : List.of("Fresh", "Stale")) {
				client(mc -> dev.nyxclient.Accounts.use(dev.nyxclient.Accounts.all().stream().filter(l -> l.name().equals(who)).findFirst().orElseThrow()));
				c.waitFor(mc -> !dev.nyxclient.Accounts.busy(), 600);
				check(c.computeOnClient(mc -> mc.getUser().getName()).equals(who), who + ": " + dev.nyxclient.Accounts.status());
			}
			check(c.computeOnClient(mc -> mc.getUser().getAccessToken()).equals("mc-b"), "the old token was not renewed");
			check(c.computeOnClient(mc -> mc.getGameProfile().id().toString()).startsWith("22222222-"), "profile stayed the old one");
			client(mc -> dev.nyxclient.Accounts.add());
			c.waitFor(mc -> !dev.nyxclient.Accounts.code().isEmpty(), 200);
			c.waitTicks(15);
			c.takeScreenshot("account-code");
			c.waitFor(mc -> !dev.nyxclient.Accounts.busy(), 600);
			check(c.computeOnClient(mc -> mc.getUser().getName()).equals("Newcomer"), "not added: " + dev.nyxclient.Accounts.status());
			String kept = java.nio.file.Files.readString(dir.resolve("game-accounts.json"));
			check(kept.contains("Newcomer") && kept.contains("mc-b"), "not kept for the launcher");
			check(c.computeOnClient(mc -> dev.nyxclient.Accounts.others().size()) == 2, "the others are gone from the list");
			c.waitTicks(20);
			c.takeScreenshot("account-after");
		} finally {
			http.stop(0);
			dev.nyxclient.Accounts.route = u -> u;
			System.clearProperty("nyx.launcher");
			client(mc -> mc.keyboardHandler.setClipboard(clip));
			for (String f : List.of("settings.json", "game-accounts.json")) java.nio.file.Files.deleteIfExists(dir.resolve(f));
			java.nio.file.Files.delete(dir);
		}
		// A world still opens under the new name.
		vanillaTitle();
		try (var w = c.worldBuilder().create()) {
			check(w.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getGameProfile().name()).equals("Newcomer"), "joined under another name");
		}
	}

	private void order() {
		client(mc -> {
			var list = new net.minecraft.client.multiplayer.ServerList(mc);
			list.load();
			while (list.size() > 0) list.remove(list.get(0));
			for (int i = 0; i < 9; i++) list.add(new net.minecraft.client.multiplayer.ServerData("ABCDEFGHI".substring(i, i + 1), "127.0.0.1:" + (i + 1), net.minecraft.client.multiplayer.ServerData.Type.OTHER), false);
			list.save();
			mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxServerScreen(null));
		});
		c.waitTicks(40);
		check(rows().equals("A B C D E F G H I"), "start " + rows());
		dragRow(640, 0, 2, "drag");
		check(rows().equals("B C A D E F G H I"), "down two " + rows());
		dragRow(216, 2, 1, null);
		check(rows().equals("B A C D E F G H I"), "by the icon " + rows());
		check(c.computeOnClient(mc -> mc.gui.screen() instanceof dev.nyxclient.screen.menu.NyxServerScreen), "dragging the icon joined");
		// Two favorites: C, then D. Each goes below the favorites there already are.
		for (int row : new int[] {2, 3}) {
			c.getInput().setCursorPos(640, 149 + row * 91);
			c.waitTicks(2);
			c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			c.getInput().setCursorPos(640, 669);
			c.waitTicks(2);
			c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(10);
		}
		check(rows().equals("C D B A E F G H I"), "favorites " + rows());
		dragRow(640, 3, 0, "drag-stopped");
		check(rows().equals("C D A B E F G H I"), "others stay below favorites " + rows());
		dragRow(640, 0, 4, null);
		check(rows().equals("D C A B E F G H I"), "favorites stay above the others " + rows());
		client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxServerScreen(null)));
		c.waitTicks(20);
		check(rows().equals("D C A B E F G H I"), "not saved " + rows());
		// Held at the lower edge the list scrolls along.
		c.getInput().setCursorPos(640, 149 + 2 * 91);
		c.waitTicks(2);
		c.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.getInput().setCursorPos(640, 500);
		c.waitTicks(2);
		c.getInput().setCursorPos(640, 625);
		c.waitTicks(60);
		c.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(5);
		check(rows().equals("D C B E F G H I A"), "scrolling along " + rows());
		client(mc -> mc.gui.setScreen(null));
	}

	private void worlds() {
		for (String name : List.of("One", "Two")) {
			try (TestSingleplayerContext w = c.worldBuilder().adjustSettings(u -> u.setName(name)).create()) {
				w.getConnection().waitForChunksRender();
			}
			vanillaTitle();
		}
		client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxWorldScreen(null)));
		c.waitTicks(40);
		String before = rows();
		check(before.startsWith("Two One"), "newest first " + before);
		dragRow(640, 0, 1, "drag-world");
		check(rows().startsWith("One Two"), "dragged " + rows());
		client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxWorldScreen(null)));
		c.waitTicks(40);
		check(rows().startsWith("One Two"), "not saved " + rows());
		shot("worlds", 1);
		c.getInput().setCursorPos(829, 669);
		c.waitTicks(2);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(10);
		check(rows().startsWith("Two One"), "newest first again " + rows());
		client(mc -> mc.gui.setScreen(null));
	}

	private void reconnect(net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext server) {
		String ip = c.computeOnClient(mc -> mc.getCurrentServer().ip);
		check(dev.nyxclient.module.impl.AutoReconnect.wait(5, true, 0) == 100 && dev.nyxclient.module.impl.AutoReconnect.wait(5, true, 2) == 400 && dev.nyxclient.module.impl.AutoReconnect.wait(5, true, 90) == 6000 && dev.nyxclient.module.impl.AutoReconnect.wait(5, false, 9) == 100, "waiting times");
		for (String no : new String[] {"You are banned from this server", "You are not white-listed on this server!", "You logged in from another location", "Kicked for spamming"}) check(dev.nyxclient.module.impl.AutoReconnect.pointless(no), no);
		for (String yes : new String[] {"Server closed", "Kicked: server is restarting", "Timed out", "Connection reset", "Internal Exception: urban legend"}) check(!dev.nyxclient.module.impl.AutoReconnect.pointless(yes), yes);
		// The row in the pause menu.
		client(mc -> dev.nyxclient.module.impl.AutoReconnect.rejoin(mc));
		playing("the reconnect button");
		client(mc -> {
			Modules.AUTO_RECONNECT.setEnabled(true);
			((dev.nyxclient.module.Setting.Slider) Modules.AUTO_RECONNECT.settings.getFirst()).set(2f);
		});
		server.runCommand("kick @a Server closed");
		c.waitFor(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.DisconnectedScreen);
		shot("reconnect-counts", 5);
		playing("auto reconnect");
		server.runCommand("kick @a You are banned");
		c.waitFor(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.DisconnectedScreen);
		c.waitTicks(80);
		shot("reconnect-banned", 1);
		check(c.computeOnClient(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.DisconnectedScreen), "came back after a ban");
		// Nobody answers: it keeps trying and waits longer.
		client(mc -> {
			Modules.AUTO_RECONNECT.stop();
			Modules.AUTO_RECONNECT.connecting(new net.minecraft.client.multiplayer.ServerData("x", "127.0.0.1:1", net.minecraft.client.multiplayer.ServerData.Type.OTHER));
			mc.gui.setScreen(new net.minecraft.client.gui.screens.DisconnectedScreen(new net.minecraft.client.gui.screens.TitleScreen(), net.minecraft.network.chat.Component.literal("Connection lost"), net.minecraft.network.chat.Component.literal("Timed out")));
		});
		int tries = 0;
		for (int i = 0; i < 60 && tries < 2; i++) {
			c.waitTicks(10);
			tries = c.computeOnClient(mc -> Modules.AUTO_RECONNECT.tries());
		}
		check(tries == 2, "tries: " + tries);
		client(mc -> Modules.AUTO_RECONNECT.setEnabled(false));
		client(mc -> dev.nyxclient.module.impl.AutoReconnect.join(new net.minecraft.client.multiplayer.ServerData("test", ip, net.minecraft.client.multiplayer.ServerData.Type.OTHER)));
		playing("joining again");
	}

	private void playing(String after) {
		for (int i = 0; i < 300; i++) {
			c.waitTicks(1);
			if (c.computeOnClient(mc -> mc.player != null && mc.level != null && mc.gui.screen() == null)) {
				c.waitTicks(20);
				return;
			}
		}
		c.takeScreenshot("not-back");
		throw new AssertionError("not back in the game after " + after);
	}

	/** A bare guest: goes through the tunnel and says a name. The answer is the packet that ends the login, or the HTTP status. */
	private java.util.concurrent.CompletableFuture<Integer> knock(java.net.URI to, String key, String name) {
		var got = new java.util.concurrent.CompletableFuture<Integer>();
		java.net.http.HttpClient.newHttpClient().newWebSocketBuilder().subprotocols("nyx-world-1", key).buildAsync(to, new java.net.http.WebSocket.Listener() {
			private final net.minecraft.network.FriendlyByteBuf all = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
			private boolean packed;

			@Override
			public java.util.concurrent.CompletionStage<?> onBinary(java.net.http.WebSocket w, java.nio.ByteBuffer data, boolean last) {
				all.writeBytes(data);
				while (all.isReadable()) {
					all.markReaderIndex();
					int length = all.readVarInt();
					if (all.readableBytes() < length) {
						all.resetReaderIndex();
						break;
					}
					var p = new net.minecraft.network.FriendlyByteBuf(all.readBytes(length));
					if (packed) p.readVarInt();
					int id = p.readVarInt();
					if (id == 3) packed = true;
					else if (id == 4) {
						// Fabric asks what mods there are: "I don't know".
						var a = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
						if (packed) a.writeVarInt(0);
						a.writeVarInt(2).writeVarInt(p.readVarInt()).writeBoolean(false);
						byte[] out = new byte[a.readableBytes() + 1];
						out[0] = (byte) a.readableBytes();
						a.readBytes(out, 1, out.length - 1);
						w.sendBinary(java.nio.ByteBuffer.wrap(out), true);
					} else {
						got.complete(id);
						w.abort();
						return null;
					}
				}
				w.request(1);
				return null;
			}
		}).whenComplete((w, e) -> {
			if (e != null) {
				var why = e instanceof java.util.concurrent.CompletionException c2 ? c2.getCause() : e;
				if (why instanceof java.net.http.WebSocketHandshakeException h) got.complete(h.getResponse().statusCode());
				else got.completeExceptionally(why);
				return;
			}
			var b = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
			var in = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
			in.writeVarInt(0).writeVarInt(net.minecraft.SharedConstants.getCurrentVersion().protocolVersion()).writeUtf("127.0.0.1").writeShort(1);
			in.writeVarInt(2);
			b.writeVarInt(in.readableBytes()).writeBytes(in);
			in.clear();
			in.writeVarInt(0).writeUtf(name).writeUUID(net.minecraft.core.UUIDUtil.createOfflinePlayerUUID(name));
			b.writeVarInt(in.readableBytes()).writeBytes(in);
			byte[] all = new byte[b.readableBytes()];
			b.readBytes(all);
			w.sendBinary(java.nio.ByteBuffer.wrap(all), true);
		});
		return got;
	}

	private dev.nyxclient.host.WorldHost.Guest guest(String name) {
		c.waitFor(mc -> dev.nyxclient.host.WorldHost.guests().stream().anyMatch(q -> q.name.equals(name)), 200);
		return dev.nyxclient.host.WorldHost.guests().stream().filter(q -> q.name.equals(name)).findFirst().orElseThrow();
	}

	/** Your world for friends: who gets in, who doesn't, and that nothing stays open. With NYX_REAL, the path of their program, it goes over Cloudflare. */
	private void host() {
		boolean real = System.getenv("NYX_REAL") != null;
		try {
			check(dev.nyxclient.host.TunnelGuest.valid("a-b-c.AAAAAAAAAAAAAAAAAAAAAA"), "a good code");
			for (String bad : List.of("", "evil.com/x.AAAAAAAAAAAAAAAAAAAAAA", "a.b.AAAAAAAAAAAAAAAAAAAAAA", "a@b.AAAAAAAAAAAAAAAAAAAAAA", "abc.short")) check(!dev.nyxclient.host.TunnelGuest.valid(bad), "took " + bad);
			if (real) {
				var program = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("nyxclient/cloudflared/cloudflared.exe");
				java.nio.file.Files.createDirectories(program.getParent());
				java.nio.file.Files.copy(java.nio.file.Path.of(System.getenv("NYX_REAL")), program);
			}
			dev.nyxclient.host.WorldHost.local = !real;
			client(mc -> {
				mc.getSingleplayerServer().getPlayerList().getPlayers();
				mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxHostScreen(null));
			});
			c.waitFor(mc -> dev.nyxclient.host.WorldHost.ready() != null, 200);
			shot("host-closed", 30);
			check(Boolean.TRUE.equals(dev.nyxclient.host.WorldHost.ready()), "Cloudflare's program isn't there");
			client(mc -> dev.nyxclient.host.WorldHost.open(mc, false));
			shot("host-opening", 3);
			c.waitFor(mc -> dev.nyxclient.host.WorldHost.state() == dev.nyxclient.host.WorldHost.State.OPEN, 1800);
			shot("host-open", 30);
			String[] code = dev.nyxclient.host.WorldHost.code().split("\\.");
			var to = java.net.URI.create(real ? "wss://" + code[0] + ".trycloudflare.com/" : "ws://127.0.0.1:" + dev.nyxclient.host.WorldHost.port() + "/");
			check(knock(to, "AAAAAAAAAAAAAAAAAAAAAA", "Wrong").join() == 403, "a wrong key got through");
			// Mojang can't know these guests, so the first check is that they are turned away while it is asked.
			var profile = new com.mojang.authlib.GameProfile(net.minecraft.core.UUIDUtil.createOfflinePlayerUUID("Faker"), "Faker");
			check(world.getServer().computeOnServer(s -> dev.nyxclient.host.WorldHost.refusal(profile)).getString().contains("confirmed"), "an account nobody confirmed got in");
			world.getServer().runOnServer(s -> s.setUsesAuthentication(false));
			// That screen shows guests itself, the card is for everywhere else.
			closeScreen();
			var yes = knock(to, code[1], "Anna");
			var anna = guest("Anna");
			c.waitTicks(20);
			check(anna.waiting() && !yes.isDone(), "the host wasn't asked: " + anna.word + anna.waiting() + yes);
			check(dev.nyxclient.ui.Notices.titles().stream().anyMatch(t -> t.contains("Anna")), "no card said so");
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxHostScreen(null)));
			var other = knock(to, code[1], "Bert");
			var bert = guest("Bert");
			shot("host-asked", 20);
			dev.nyxclient.host.WorldHost.answer(anna, true);
			dev.nyxclient.host.WorldHost.answer(bert, false);
			// 2 is "you are in", 0 the refusal.
			waitFor(yes);
			waitFor(other);
			check(yes.join() == 2 && other.join() == 0, "let in: " + yes.join() + ", refused: " + other.join());
			var again = knock(to, code[1], "Bert");
			waitFor(again);
			check(again.join() == 0, "the refused one came back in");
			dev.nyxclient.host.WorldHost.ban(anna);
			var banned = knock(to, code[1], "Anna");
			waitFor(banned);
			check(banned.join() == 0, "the banned one came in");
			var me = knock(to, code[1], c.computeOnClient(mc -> mc.getUser().getName()));
			waitFor(me);
			check(me.join() == 0, "someone came in as the host");
			shot("host-people", 20);
			dev.nyxclient.host.WorldHost.unban(anna.id);
			client(mc -> dev.nyxclient.host.WorldHost.renew());
			check(knock(to, code[1], "Old").join() == 403, "the old code still works");
			int port = c.computeOnClient(mc -> mc.getSingleplayerServer().getPort());
			client(mc -> dev.nyxclient.host.WorldHost.stop());
			c.waitTicks(5);
			for (int p : new int[] {port, to.getPort()}) {
				if (p <= 0) continue;
				try (var s = new java.net.Socket("127.0.0.1", p)) {
					throw new AssertionError("something still listens");
				} catch (java.io.IOException e) {
					// Closed, as it should be.
				}
			}
			check(!c.computeOnClient(mc -> mc.getSingleplayerServer().isPublished()), "the world stayed open");
			check(ProcessHandle.allProcesses().noneMatch(p -> p.info().command().orElse("").contains("nyxclient")), "cloudflared kept running");
			try (var zips = java.nio.file.Files.walk(dev.nyxclient.host.WorldHost.backups())) {
				var zip = zips.filter(p -> p.toString().endsWith(".zip")).max(java.util.Comparator.naturalOrder()).orElseThrow();
				try (var z = new java.util.zip.ZipFile(zip.toFile())) {
					check(z.stream().anyMatch(e -> e.getName().endsWith("/level.dat")) && z.stream().anyMatch(e -> e.getName().endsWith(".mca")), "the backup is not a world");
				}
			}
			check(world.getServer().computeOnServer(s -> !s.overworld().noSave), "saving stayed off");
			closeScreen();
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.NyxPauseScreen()));
			shot("host-pause", 25);
			client(mc -> mc.gui.setScreen(null));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		} finally {
			client(mc -> dev.nyxclient.host.WorldHost.stop());
			world.getServer().runOnServer(s -> s.setUsesAuthentication(true));
			dev.nyxclient.host.WorldHost.local = false;
		}
	}

	private void waitFor(java.util.concurrent.CompletableFuture<?> f) {
		c.waitFor(mc -> f.isDone(), 400);
	}

	/** The other end: a real client joins through the tunnel, twice, as after a lost connection. */
	private void guest(int port) {
		String key = "abcdefghijklmnopqrstuv";
		var route = dev.nyxclient.host.TunnelGuest.route;
		try (var end = new dev.nyxclient.host.TunnelHost(port, 2, key)) {
			dev.nyxclient.host.TunnelGuest.route = n -> "ws://127.0.0.1:" + end.port() + "/";
			var said = new java.util.concurrent.atomic.AtomicReference<>("");
			client(mc -> dev.nyxclient.host.TunnelGuest.join(mc, new dev.nyxclient.screen.menu.NyxServerScreen(null), "world.wrongwrongwrongwrongww", said::set));
			c.waitFor(mc -> !said.get().isEmpty(), 200);
			check(said.get().contains("no longer valid"), "wrong key said " + said);
			String clip = c.computeOnClient(mc -> mc.keyboardHandler.getClipboard());
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxServerScreen(null)));
			c.waitTicks(20);
			client(mc -> press(mc, "Code"));
			c.waitTicks(15);
			c.getInput().typeChars("world." + key);
			shot("guest-code", 15);
			c.getInput().pressKey(InputConstants.KEY_RETURN);
			c.waitFor(mc -> mc.player != null && mc.level != null, 600);
			c.waitTicks(40);
			String ip = c.computeOnClient(mc -> mc.getCurrentServer().ip);
			check(dev.nyxclient.host.TunnelGuest.is(ip), "not through the tunnel: " + ip);
			client(mc -> dev.nyxclient.module.impl.AutoReconnect.rejoin(mc));
			c.waitTicks(10);
			c.waitFor(mc -> mc.player != null && mc.level != null, 600);
			c.waitTicks(20);
			client(mc -> mc.keyboardHandler.setClipboard(clip));
			client(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		} finally {
			dev.nyxclient.host.TunnelGuest.route = route;
			client(mc -> dev.nyxclient.host.TunnelGuest.close());
		}
	}

	/** The launcher starts the game with a server to join: no lock screen, and the setup for that server. */
	private void straight(int port) {
		c.waitTicks(10);
		client(mc -> {
			Modules.PROFILES.setEnabled(true);
			((dev.nyxclient.module.Setting.Text) Modules.PROFILES.settings.stream().filter(x -> x.id.equals("server1")).findFirst().orElseThrow()).set("127.0.0.1:" + port);
			dev.nyxclient.screen.menu.NyxLockScreen.unlocked = false;
			net.minecraft.client.quickplay.QuickPlay.connect(mc, new net.minecraft.client.main.GameConfig.QuickPlayMultiplayerData("127.0.0.1:" + port), null);
		});
		c.waitFor(mc -> mc.player != null && mc.level != null, 600);
		c.waitTicks(10);
		check(c.computeOnClient(mc -> dev.nyxclient.screen.menu.NyxLockScreen.unlocked), "locked after joining");
		var active = (dev.nyxclient.module.Setting.Choice) Modules.PROFILES.settings.stream().filter(x -> x.id.equals("active")).findFirst().orElseThrow();
		check(active.get().equals("2"), "the server's setup is not in use: " + active.get());
		client(mc -> mc.disconnectFromWorld(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE));
		c.waitTicks(10);
		check(active.get().equals("1"), "not back to the setup from before: " + active.get());
		client(mc -> {
			((dev.nyxclient.module.Setting.Text) Modules.PROFILES.settings.stream().filter(x -> x.id.equals("server1")).findFirst().orElseThrow()).set("");
			Modules.PROFILES.setEnabled(false);
		});
	}

	/** A tool and a chestplate about to break. */
	private void warn() {
		cmd("gamemode survival @s", "item replace entity @s weapon.mainhand with diamond_pickaxe[damage=1500]", "item replace entity @s armor.chest with iron_chestplate[damage=230]");
		client(mc -> module("warnings").setEnabled(true));
		c.waitTicks(10);
		check(c.computeOnClient(mc -> ((dev.nyxclient.module.hud.Warnings) module("warnings")).visible()), "no warning");
		shot("warn", 5);
		cmd("item replace entity @s weapon.mainhand with diamond_pickaxe", "item replace entity @s armor.chest with iron_chestplate");
		c.waitTicks(10);
		check(!c.computeOnClient(mc -> ((dev.nyxclient.module.hud.Warnings) module("warnings")).visible()), "still a warning");
		client(mc -> module("warnings").setEnabled(false));
		cmd("clear @s", "gamemode creative @s");
	}

	private static void pack(java.nio.file.Path file, String about, String... textures) throws java.io.IOException {
		java.nio.file.Files.createDirectories(file.getParent());
		try (var zip = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(file))) {
			zip.putNextEntry(new java.util.zip.ZipEntry("pack.mcmeta"));
			zip.write(("{\"pack\":{\"description\":\"" + about + "\",\"min_format\":15,\"max_format\":9999,\"pack_format\":15,\"supported_formats\":[15,9999]}}").getBytes(java.nio.charset.StandardCharsets.UTF_8));
			for (String t : textures) {
				var image = new java.awt.image.BufferedImage(16, t.contains("stone") ? 64 : 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
				for (int i = 0; i < 256; i++) image.setRGB(i % 16, i / 16, (i % 16 + i / 16) % 4 < 2 ? 0xFFE0E0E0 : 0xFF505058);
				zip.putNextEntry(new java.util.zip.ZipEntry("assets/minecraft/textures/" + t + ".png"));
				javax.imageio.ImageIO.write(image, "png", zip);
			}
		}
	}

	private void packMenu() {
		var dir = c.computeOnClient(Minecraft::getResourcePackDirectory);
		var before = c.computeOnClient(mc -> List.copyOf(mc.options.resourcePacks));
		var files = List.of(dir.resolve("Nyx test plain.zip"), dir.resolve("Nyx test folder/Sharp sword.zip"), dir.resolve("Nyx test folder/Stripes.zip"));
		try {
			pack(files.get(0), "Nothing in here");
			pack(files.get(1), "\u00a7cA red sword", "item/diamond_sword");
			pack(files.get(2), "Striped stone", "block/stone", "block/cobblestone", "item/bow", "gui/sprites/hud/hotbar");
			java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> packs = () -> new net.minecraft.client.gui.screens.packs.PackSelectionScreen(Minecraft.getInstance().getResourcePackRepository(), r -> {
				Minecraft.getInstance().options.updateResourcePacks(r);
				Minecraft.getInstance().gui.setScreen(null);
			}, dir, net.minecraft.network.chat.Component.translatable("resourcePack.title"));
			open(packs);
			check(screenName().equals("NyxPackScreen"), "on: " + screenName());
			shot("packs-top", 15);
			// Search looks into folders.
			c.getInput().typeChars("striped");
			shot("packs-search", 10);
			c.getInput().pressKey(InputConstants.KEY_RETURN);
			c.waitTicks(3);
			client(mc -> press(mc, "Preview"));
			shot("packs-preview", 25);
			c.getInput().pressKey(InputConstants.KEY_ESCAPE);
			c.waitTicks(15);
			client(mc -> press(mc, "Use"));
			shot("packs-used", 10);
			c.getInput().pressKey(InputConstants.KEY_ESCAPE);
			loaded();
			check(c.computeOnClient(mc -> mc.options.resourcePacks.contains("file/Nyx test folder/Stripes.zip")), "not in use");
			check(c.computeOnClient(mc -> mc.getResourceManager().getResource(net.minecraft.resources.Identifier.withDefaultNamespace("textures/block/stone.png")).orElseThrow().sourcePackId()).contains("Stripes"), "the game doesn't use it");
			// Found again after a restart, where only the ids are left.
			check(c.computeOnClient(mc -> {
				mc.getResourcePackRepository().reload();
				return mc.getResourcePackRepository().getSelectedIds().contains("file/Nyx test folder/Stripes.zip");
			}), "lost by looking again");
			client(mc -> Modules.MENU_PACKS.set(false));
			open(packs);
			check(!screenName().startsWith("Nyx"), "off: " + screenName());
			closeScreen();
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		} finally {
			client(mc -> {
				Modules.MENU_PACKS.set(true);
				mc.gui.setScreen(null);
				mc.getResourcePackRepository().setSelected(java.util.stream.Stream.concat(java.util.stream.Stream.of("vanilla"), before.stream()).toList());
				mc.options.updateResourcePacks(mc.getResourcePackRepository());
			});
			loaded();
			for (var f : files) f.toFile().delete();
			dir.resolve("Nyx test folder").toFile().delete();
		}
	}

	/** Runs a button of the bar at the bottom by its name. */
	private void press(Minecraft mc, String label) {
		try {
			var actions = mc.gui.screen().getClass().getDeclaredMethod("actions");
			actions.setAccessible(true);
			for (Object a : (List<?>) actions.invoke(mc.gui.screen())) {
				var name = a.getClass().getDeclaredMethod("label");
				var run = a.getClass().getDeclaredMethod("run");
				name.setAccessible(true);
				run.setAccessible(true);
				if (name.invoke(a).equals(label)) ((Runnable) run.invoke(a)).run();
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private void server() {
		try (var server = c.worldBuilder().createServer()) {
			int port;
			try (var connection = server.connect()) {
				connection.waitForChunksRender();
				port = Integer.parseInt(c.computeOnClient(mc -> mc.getCurrentServer().ip).replaceAll(".*:", ""));
			}
			guest(port);
			straight(port);
			vanillaTitle();
		}
		try (var server = c.worldBuilder().createServer(); var connection = server.connect()) {
			connection.waitForChunksRender();
			client(mc -> {
				for (Module m : Modules.all()) if (List.of("ping", "server", "tps").contains(m.id)) m.setEnabled(true);
			});
			c.waitTicks(60);
			c.getInput().holdKey(o -> o.keyPlayerList);
			shot("server", 10);
			c.getInput().releaseKey(o -> o.keyPlayerList);
			String ip = c.computeOnClient(mc -> mc.getCurrentServer() == null ? "" : mc.getCurrentServer().ip);
			check(!ip.isEmpty(), "no current server");
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.NyxPauseScreen()));
			shot("pause-server", 20);
			reconnect(server);
			client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxServerScreen(null)));
			c.waitTicks(10);
			client(mc -> {
				var list = new net.minecraft.client.multiplayer.ServerList(mc);
				list.load();
				while (list.size() > 0) list.remove(list.get(0));
				list.add(new net.minecraft.client.multiplayer.ServerData("Offline server", "127.0.0.1:1", net.minecraft.client.multiplayer.ServerData.Type.OTHER), false);
				list.add(new net.minecraft.client.multiplayer.ServerData("Test server", ip, net.minecraft.client.multiplayer.ServerData.Type.OTHER), false);
				list.save();
				mc.gui.setScreen(new dev.nyxclient.screen.menu.NyxServerScreen(null));
			});
			shot("servers", 80);
			for (int[] at : new int[][] {{640, 240}, {640, 669}}) {
				c.getInput().setCursorPos(at[0], at[1]);
				c.waitTicks(2);
				c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
				c.waitTicks(5);
			}
			shot("favorite", 15);
			try {
				check(java.nio.file.Files.readString(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("nyxclient/servers.json")).contains("\"favorite\":true"), "favorite not saved");
			} catch (java.io.IOException e) {
				throw new AssertionError(e);
			}
			closeScreen();
		}
	}
}
