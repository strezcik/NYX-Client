package dev.nyxclient.test;

import dev.nyxclient.module.Module;
import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Setting;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;

/** Nyx+ modules, each checked on what the server saw. */
public final class PlusScenes {
	private final Scenes s;

	public PlusScenes(Scenes s, Map<String, Runnable> scenes) {
		this.s = s;
		scenes.put("p-combat", scene(this::combat));
		scenes.put("p-items", scene(this::items));
		scenes.put("p-blasts", scene(this::blasts));
		scenes.put("p-see", scene(this::see));
		scenes.put("p-dig", scene(this::dig));
		scenes.put("p-build", scene(this::build));
		scenes.put("p-life", scene(this::life));
		scenes.put("p-move", scene(this::move));
		scenes.put("p-walk", scene(this::walk));
	}

	private volatile String weapon = "";

	/** One broken module does not hide the next ones. */
	private final java.util.List<String> broken = new java.util.ArrayList<>();

	private Runnable scene(Runnable r) {
		return () -> {
			broken.clear();
			r.run();
			s.check(broken.isEmpty(), String.join("; ", broken));
		};
	}

	// ---- helpers ----

	/** Module on with these settings ("id", value, ...), runs, then off with everything as it was. */
	private void with(String id, Runnable run, Object... settings) {
		Module m = Modules.all().stream().filter(x -> x.id.equals(id)).findFirst().orElseThrow(() -> new AssertionError("no module " + id));
		Object[] old = new Object[settings.length];
		s.client(mc -> {
			for (int i = 0; i < settings.length; i += 2) {
				old[i] = setting(m, (String) settings[i]).get();
				set(m, (String) settings[i], settings[i + 1]);
			}
			m.setEnabled(true);
		});
		try {
			run.run();
			System.out.println("PLUS ok " + id);
		} catch (AssertionError e) {
			System.out.println("PLUS FAILED " + id + ": " + e.getMessage());
			broken.add(id + ": " + e.getMessage());
		} finally {
			s.client(mc -> {
				m.setEnabled(false);
				for (int i = 0; i < settings.length; i += 2) set(m, (String) settings[i], old[i]);
			});
		}
	}

	private static Setting<?> setting(Module m, String id) {
		return m.settings.stream().filter(x -> x.id.equals(id)).findFirst().orElseThrow(() -> new AssertionError("no setting " + m.id + "." + id));
	}

	@SuppressWarnings("unchecked")
	private static void set(Module m, String id, Object value) {
		((Setting<Object>) setting(m, id)).set(value instanceof Number n ? (Object) n.floatValue() : value);
	}

	private <T> T server(java.util.function.Function<ServerPlayer, T> read) {
		return s.world.getServer().computeOnServer(sv -> read.apply(sv.getPlayerList().getPlayers().getFirst()));
	}

	private double health() {
		return server(p -> (double) p.getHealth());
	}

	/** Server health of the nearest mob of that kind, -1 when dead. */
	private double mob(String type) {
		return server(p -> {
			for (Entity e : p.level().getAllEntities()) {
				if (e instanceof LivingEntity l && l.isAlive() && e.typeHolder().getRegisteredName().endsWith(type)) return (double) l.getHealth();
			}
			return -1.0;
		});
	}

	private void until(String what, int ticks, java.util.function.BooleanSupplier ok) {
		for (int i = 0; i < ticks; i++) {
			if (ok.getAsBoolean()) return;
			s.c.waitTick();
		}
		throw new AssertionError(what);
	}

	private void reset() {
		s.cmd("kill @e[type=!player]", "clear @s", "effect clear @s", "fill -8 -60 -8 8 -50 8 air", "tp @s 0.5 -60 0.5 0 0", "effect give @s instant_health 1 10");
		s.c.waitTicks(12);
	}

	private void zombie(double z, String more) {
		s.cmd("summon zombie 0.5 -60 " + z + " {NoAI:1b,PersistenceRequired:1b,equipment:{head:{id:\"stone_button\"}}" + more + "}");
		s.c.waitTicks(3);
	}

	private Object client(java.util.function.Function<Minecraft, Object> read) {
		return s.c.computeOnClient(read::apply);
	}

	// ---- scenes ----

	private void combat() {
		s.cmd("difficulty normal", "time set midnight");
		for (String aim : List.of("Silent", "Visible", "None")) {
			reset();
			zombie(-1.5, "");
			with("kill_aura", () -> {
				until(aim + " never hit", 60, () -> mob("zombie") < 20);
				float yaw = (float) client(mc -> mc.player.getYRot());
				s.check(aim.equals("Visible") == Math.abs(yaw) > 90, aim + " view at " + yaw);
			}, "aim", aim);
		}
		reset();
		zombie(-1.5, "");
		zombie(2.5, "");
		with("kill_aura", () -> until("not both", 80, () -> server(p -> {
			int hurt = 0;
			for (Entity e : p.level().getAllEntities()) if (e instanceof Monster m && m.getHealth() < 20) hurt++;
			return hurt == 2;
		})), "mode", "Everyone in range");
		reset();
		zombie(2.5, "");
		with("kill_aura", () -> {
			s.c.waitTicks(30);
			s.check(mob("zombie") == 20, "hit a monster it should leave alone");
		}, "monsters", false);
		with("trigger_bot", () -> until("never hit", 60, () -> mob("zombie") < 20));

		reset();
		zombie(2.5, "");
		with("auto_clicker", () -> {
			s.c.getInput().holdKey(o -> o.keyAttack);
			until("never hit", 60, () -> mob("zombie") < 18);
			s.c.getInput().releaseKey(o -> o.keyAttack);
		});

		reset();
		zombie(2.5, "");
		s.cmd("tp @s 0.5 -60 0.5 40 10");
		with("aim_assist", () -> until("never turned", 100, () -> Math.abs((float) client(mc -> mc.player.getYRot())) < 8), "clicking", false, "monsters", true);

		reset();
		zombie(4.6, "");
		s.c.waitTicks(3);
		s.check(client(mc -> mc.hitResult.getType().name()).equals("MISS"), "already in reach");
		with("reach", () -> until("not in reach", 10, () -> client(mc -> mc.hitResult.getType().name()).equals("ENTITY")), "hit", 5);

		reset();
		zombie(2.5, "");
		s.cmd("tp @s 0.5 -60 0.5 14 0");
		s.c.waitTicks(3);
		s.check(!client(mc -> mc.hitResult.getType().name()).equals("ENTITY"), "already on target");
		with("big_hitboxes", () -> until("not on target", 10, () -> client(mc -> mc.hitResult.getType().name()).equals("ENTITY")), "by", 0.6);

		double[] moved = new double[2];
		for (int i = 0; i < 2; i++) {
			int n = i;
			reset();
			Runnable hit = () -> {
				s.world.getServer().runOnServer(sv -> {
					var p = sv.getPlayerList().getPlayers().getFirst();
					p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p.getId(), new net.minecraft.world.phys.Vec3(0, 0.4, 0.8)));
				});
				s.c.waitTicks(15);
				moved[n] = server(p -> Math.abs(p.getZ() - 0.5));
			};
			if (i == 0) hit.run();
			else with("velocity", hit);
		}
		s.check(moved[0] > 0.5 && moved[1] < 0.1, "velocity: moved " + moved[0] + " then " + moved[1]);

		double normal = hitOnce();
		double[] crit = {0};
		with("criticals", () -> crit[0] = hitOnce());
		s.check(crit[0] > normal * 1.3, "criticals: " + normal + " then " + crit[0]);

		reset();
		s.cmd("item replace entity @s hotbar.0 with iron_sword", "item replace entity @s hotbar.3 with iron_axe");
		s.cmd("summon mannequin 0.5 -60 2.5 {Rotation:[180f,0f],equipment:{mainhand:{id:\"shield\"}}}");
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((p, level, hand, e, hit) -> {
			if (!level.isClientSide()) weapon = p.getMainHandItem().getItem().toString();
			return net.minecraft.world.InteractionResult.PASS;
		});
		with("shield_breaker", () -> {
			s.world.getServer().runOnServer(sv -> {
				for (Entity e : sv.overworld().getAllEntities()) {
					if (e instanceof LivingEntity l && !(e instanceof ServerPlayer)) l.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
				}
			});
			s.c.waitTicks(25);
			int[] slot = {-1};
			s.client(mc -> {
				for (Entity e : mc.level.entitiesForRendering()) {
					if (!(e instanceof LivingEntity l) || l == mc.player) continue;
					if (!l.isBlocking()) throw new AssertionError("the dummy does not block");
					mc.gameMode.attack(mc.player, e);
				}
				slot[0] = mc.player.getInventory().getSelectedSlot();
			});
			s.check(slot[0] == 0, "did not go back to the sword");
			until("not hit with the axe, but " + weapon, 10, () -> weapon.endsWith("_axe"));
		});

		// Sprinting hits push harder; with W-Tap every one does.
		reset();
		zombie(2.5, "");
		with("w_tap", () -> {
			s.client(mc -> {
				mc.player.setSprinting(true);
				for (Entity e : mc.level.entitiesForRendering()) if (e instanceof Monster) mc.gameMode.attack(mc.player, e);
			});
			s.c.waitTicks(2);
			s.check(mob("zombie") < 20, "hit did not count");
		});
	}

	private double hitOnce() {
		reset();
		zombie(2.5, "");
		s.cmd("item replace entity @s hotbar.0 with iron_sword");
		s.client(mc -> mc.player.getInventory().setSelectedSlot(0));
		s.c.waitTicks(20);
		s.c.getInput().pressKey(o -> o.keyAttack);
		s.c.waitTicks(15);
		return 20 - mob("zombie");
	}

	private void items() {
		reset();
		s.cmd("item replace entity @s inventory.5 with totem_of_undying");
		with("auto_totem", () -> until("no totem", 10, () -> server(p -> p.getOffhandItem().is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING))));

		reset();
		s.cmd("item replace entity @s armor.head with leather_helmet", "item replace entity @s hotbar.2 with diamond_helmet", "item replace entity @s inventory.4 with iron_boots",
			"item replace entity @s inventory.6 with golden_boots", "item replace entity @s inventory.8 with iron_chestplate");
		with("auto_armor", () -> until("not dressed", 40, () -> server(p -> {
			var head = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
			var feet = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET);
			var chest = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
			return head.is(net.minecraft.world.item.Items.DIAMOND_HELMET) && feet.is(net.minecraft.world.item.Items.IRON_BOOTS) && chest.is(net.minecraft.world.item.Items.IRON_CHESTPLATE);
		})));
		s.check(client(mc -> mc.player.containerMenu.getCarried().isEmpty()).equals(true), "left something on the mouse");

		reset();
		s.cmd("item replace entity @s hotbar.4 with splash_potion[potion_contents={potion:\"strong_healing\"}]", "damage @s 14");
		with("auto_pot", () -> {
			until("not healed", 40, () -> health() > 10);
			s.check(client(mc -> mc.player.getInventory().getSelectedSlot()).equals(0), "slot not restored");
		});

		reset();
		s.cmd("item replace entity @s hotbar.4 with mushroom_stew", "effect give @s hunger 5 200", "damage @s 12");
		s.c.waitTicks(60);
		with("auto_soup", () -> {
			until("not eaten", 80, () -> server(p -> p.getInventory().getItem(4).isEmpty()));
			s.c.waitTicks(3);
			s.check(client(mc -> mc.player.getInventory().getSelectedSlot()).equals(0), "slot not restored");
			s.check(client(mc -> mc.options.keyUse.isDown()).equals(false), "still holds use");
		});

		reset();
		s.cmd("item replace entity @s hotbar.0 with bow", "item replace entity @s hotbar.1 with arrow 64", "tp @s 0.5 -60 0.5 0 0");
		zombie(20, "");
		s.cmd("tp @e[type=zombie] 6 -60 20", "tp @s 0.5 -60 0.5 0 0");
		s.client(mc -> mc.player.getInventory().setSelectedSlot(0));
		s.c.waitTicks(5);
		with("bow_aimbot", () -> {
			s.c.getInput().holdKey(o -> o.keyUse);
			s.c.waitTicks(25);
			s.c.getInput().releaseKey(o -> o.keyUse);
			until("missed", 40, () -> mob("zombie") < 20);
		});
	}

	private void armored() {
		for (String part : new String[] {"head", "chest", "legs", "feet"}) {
			String item = switch (part) {
				case "head" -> "helmet";
				case "chest" -> "chestplate";
				case "legs" -> "leggings";
				default -> "boots";
			};
			s.cmd("item replace entity @s armor." + part + " with netherite_" + item + "[enchantments={blast_protection:4}]");
		}
		s.c.waitTicks(3);
	}

	private void blasts() {
		reset();
		s.cmd("fill -3 -61 2 4 -61 6 obsidian", "item replace entity @s hotbar.5 with end_crystal 16");
		zombie(4.5, "");
		with("crystal_aura", () -> {
			s.c.waitTicks(20);
			s.check(health() == 20 && mob("zombie") == 20, "would have killed an unarmored player");
		}, "monsters", true, "most", 20);
		reset();
		s.cmd("fill -3 -61 2 4 -61 6 obsidian", "item replace entity @s hotbar.5 with end_crystal 16");
		zombie(4.5, "");
		armored();
		with("crystal_aura", () -> until("no damage", 80, () -> mob("zombie") < 20), "monsters", true, "most", 20);
		reset();
		s.cmd("fill -3 -61 2 4 -61 6 grass_block", "item replace entity @s hotbar.5 with respawn_anchor 4", "item replace entity @s hotbar.6 with glowstone 4");
		zombie(4.5, "");
		armored();
		with("anchor_aura", () -> until("no damage", 80, () -> mob("zombie") < 20), "monsters", true, "most", 20);
		s.cmd("fill -8 -61 -8 8 -61 8 grass_block", "fill -8 -62 -8 8 -63 8 dirt");
	}

	private double[] at() {
		return server(p -> new double[] {p.getX(), p.getY(), p.getZ()});
	}

	private void press(java.util.function.Function<net.minecraft.client.Options, net.minecraft.client.KeyMapping> key, int ticks) {
		s.c.getInput().holdKeyFor(key, ticks);
	}

	/** Blocks walked forward in this many ticks, as the server sees it. */
	private double run(int ticks) {
		double from = at()[2];
		press(o -> o.keyUp, ticks);
		return at()[2] - from;
	}

	private void move() {
		s.cmd("difficulty normal");
		reset();
		with("fly", () -> {
			press(o -> o.keyJump, 20);
			s.c.waitTicks(4);
			double y = at()[1];
			s.check(y > -56, "did not rise: " + y);
			s.c.waitTicks(20);
			s.check(Math.abs(at()[1] - y) < 0.6, "did not hover");
			s.check(run(20) > 5, "did not fly forward");
		});
		reset();
		with("fly", () -> {
			s.c.waitTicks(2);
			s.check(client(mc -> mc.player.getAbilities().mayfly).equals(true), "not allowed to fly");
		}, "mode", "Like creative");
		s.check(client(mc -> mc.player.getAbilities().mayfly).equals(false), "still allowed to fly");

		reset();
		double walked = run(30);
		for (String mode : List.of("Hopping", "On the ground")) {
			reset();
			with("run_speed", () -> {
				double far = run(30);
				s.check(far > walked * 1.5, mode + ": " + walked + " then " + far);
			}, "mode", mode, "speed", 10);
		}

		reset();
		s.cmd("fill -2 -60 3 2 -60 6 stone");
		with("step", () -> {
			run(15);
			s.check(at()[1] == -59, "still below: " + at()[1]);
		});

		reset();
		s.cmd("fill -2 -60 3 2 -54 3 stone");
		with("spider", () -> {
			run(30);
			s.check(at()[1] > -57, "did not climb: " + at()[1]);
		});

		reset();
		s.cmd("fill -3 -61 2 3 -61 8 water");
		with("jesus", () -> {
			run(25);
			double[] p = at();
			s.check(p[1] > -60.3 && p[2] > 3, "sank: " + p[1] + " at " + p[2]);
		});
		s.cmd("fill -8 -61 -8 8 -61 8 grass_block");

		reset();
		s.cmd("tp @s 0.5 -45 0.5");
		s.c.waitTicks(40);
		s.check(health() < 12, "the fall should hurt: " + health());
		reset();
		with("no_fall", () -> {
			s.cmd("tp @s 0.5 -45 0.5");
			s.c.waitTicks(40);
			s.check(health() == 20 && at()[1] == -60, "health " + health());
		});

		reset();
		s.cmd("item replace entity @s hotbar.0 with bow", "item replace entity @s hotbar.1 with arrow 9");
		s.client(mc -> mc.player.getInventory().setSelectedSlot(0));
		s.c.getInput().holdKey(o -> o.keyUse);
		s.c.waitTicks(3);
		double slow = run(20);
		with("no_slow", () -> {
			double far = run(20);
			s.check(far > slow * 2, slow + " then " + far);
		});
		s.c.getInput().releaseKey(o -> o.keyUse);

		reset();
		double[] top = {0, 0};
		for (int i = 0; i < 2; i++) {
			int n = i;
			reset();
			Runnable jump = () -> {
				press(o -> o.keyJump, 2);
				for (int t = 0; t < 14; t++) {
					s.c.waitTick();
					top[n] = Math.max(top[n], at()[1] + 60);
				}
			};
			if (i == 0) jump.run();
			else with("high_jump", jump);
		}
		s.check(top[1] > top[0] * 1.5, "high_jump: " + top[0] + " then " + top[1]);

		double[] far = {0, 0};
		for (int i = 0; i < 2; i++) {
			int n = i;
			reset();
			Runnable jump = () -> {
				s.c.getInput().holdKey(o -> o.keyUp);
				s.c.waitTicks(3);
				press(o -> o.keyJump, 2);
				s.c.waitTicks(10);
				s.c.getInput().releaseKey(o -> o.keyUp);
				far[n] = at()[2];
			};
			if (i == 0) jump.run();
			else with("long_jump", jump);
		}
		s.check(far[1] > far[0] * 1.4, "long_jump: " + far[0] + " then " + far[1]);
	}

	private void walk() {
		reset();
		s.cmd("item replace entity @s armor.chest with elytra", "tp @s 0.5 0 0.5 0 0");
		s.c.waitTicks(5);
		press(o -> o.keyJump, 2);
		s.c.waitTicks(3);
		s.check(client(mc -> mc.player.isFallFlying()).equals(true), "not gliding");
		with("elytra_fly", () -> {
			double y = at()[1], d = run(20);
			s.check(d > 15 && Math.abs(at()[1] - y) < 3, "flew " + d + ", height " + y + " then " + at()[1]);
		});

		reset();
		s.cmd("summon oak_boat 0.5 -60 0.5", "ride @s mount @e[type=oak_boat,limit=1]");
		s.c.waitTicks(5);
		with("boat_fly", () -> {
			press(o -> o.keyJump, 20);
			s.check(at()[1] > -57, "boat did not rise: " + at()[1]);
		});
		s.cmd("ride @s dismount");

		reset();
		with("blink", () -> {
			run(15);
			s.check(Math.abs(at()[2] - 0.5) < 0.3, "others saw it: " + at()[2]);
			s.check((double) client(mc -> mc.player.getZ()) > 2, "did not move at all");
		});
		s.c.waitTicks(3);
		s.check(Math.abs(at()[2] - (double) client(mc -> mc.player.getZ())) < 0.5 && at()[2] > 2, "blink: not let through, " + at()[2]);

		with("timer", () -> {
			int n = (int) client(mc -> new net.minecraft.client.DeltaTracker.Timer(20, 0, f -> f).advanceGameTime(1000));
			s.check(n == 40, n + " ticks");
		}, "speed", 2);

		reset();
		s.cmd("fill -2 -55 -2 2 -55 2 stone", "tp @s 0.5 -54 0.5 0 0");
		with("safe_walk", () -> {
			run(40);
			s.check(at()[1] == -54, "fell off");
		});
		s.cmd("fill -2 -55 5 2 -55 8 stone", "tp @s 0.5 -54 -1.5 0 0");
		s.c.waitTicks(3);
		with("parkour", () -> {
			s.c.getInput().holdKey(o -> o.keySprint);
			run(28);
			s.c.getInput().releaseKey(o -> o.keySprint);
			s.check(at()[1] >= -54 && at()[2] > 4.7, "missed the jump: " + at()[1] + " at " + at()[2]);
		});

		reset();
		with("auto_walk", () -> {
			s.c.waitTicks(20);
			s.check(at()[2] > 2, "did not walk");
		});
		reset();
		with("omni_sprint", () -> {
			s.c.getInput().holdKey(o -> o.keyLeft);
			s.c.waitTicks(10);
			s.check(server(p -> p.isSprinting()), "does not sprint sideways");
			s.c.getInput().releaseKey(o -> o.keyLeft);
		});
		reset();
		with("inventory_move", () -> {
			s.inventory();
			s.c.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
			s.c.waitTicks(20);
			s.c.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
			s.check(at()[2] > 2, "did not walk");
			s.check(client(mc -> mc.gui.screen() != null).equals(true), "inventory closed");
			s.closeScreen();
		});
	}

	private void shot(String name, int wait) {
		s.c.waitTicks(wait);
		s.c.takeScreenshot("plus-" + name);
	}

	private void see() {
		reset();
		s.cmd("time set noon", "tp @s 0.5 -60 0.5 0 5", "fill -4 -60 4 4 -57 4 stone");
		s.cmd("summon mannequin -1.5 -60 7", "summon zombie 1.5 -60 7 {NoAI:1b}", "summon item 3.5 -60 6 {Item:{id:\"diamond\",count:1}}");
		s.cmd("setblock -3 -60 6 chest", "setblock 3 -60 7 ender_chest", "setblock 0 -60 6 diamond_ore", "setblock 0 -59 6 deepslate_diamond_ore");
		for (String style : List.of("Glow", "Box", "Filled box")) with("esp", () -> shot("esp-" + style.charAt(0), 8), "style", style, "monsters", true, "items", true);
		with("tracers", () -> shot("tracers", 8), "monsters", true);
		with("chams", () -> shot("chams", 8), "monsters", true);
		with("storage_esp", () -> shot("storage", 20));
		with("search", () -> shot("search", 40));
		s.cmd("fill -1 -64 2 1 -62 12 stone", "fill 0 -63 4 0 -62 10 air", "setblock 0 -63 7 torch");
		with("light_esp", () -> shot("light", 45));
		with("xray", () -> {
			s.cmd("fill -1 -64 2 1 -62 12 stone", "setblock 0 -63 6 gold_ore", "setblock 4 -60 7 water", "tp @s 4.5 -61 2.5 45 0");
			s.client(mc -> mc.player.snapTo(4.5, -61, 2.5, 45, 25));
			s.world.getConnection().waitForChunksRender();
			shot("xray", 20);
		});
		s.world.getConnection().waitForChunksRender();
		with("far_names", () -> {
			s.client(mc -> {
				var p = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Steve"));
				p.setId(-98);
				p.snapTo(2.5, -60, 80.5, 180, 0);
				mc.level.addEntity(p);
			});
			shot("names", 8);
		});
		s.client(mc -> mc.level.removeEntity(-98, Entity.RemovalReason.DISCARDED));

		s.cmd("summon armor_stand 0.5 -60 2.5");
		// Deep underground, where the game would not draw them at all.
		s.cmd("fill 0 -64 20 3 -61 23 stone", "fill 1 -63 21 2 -62 22 air", "summon zombie 2 -63 22 {NoAI:1b}");
		s.world.getConnection().waitForChunksRender();
		with("chams", () -> shot("buried", 8), "monsters", true);
		with("no_render", () -> shot("norender", 8));
		s.cmd("kill @e[type=armor_stand]");

		s.cmd("setblock 4 -60 7 air", "tp @s 0.5 -60 0.5 0 5");
		s.client(mc -> mc.player.snapTo(0.5, -60, 0.5, 0, 5));
		s.c.waitTicks(30);
		with("freecam", () -> {
			press(o -> o.keyJump, 15);
			s.client(mc -> mc.player.turn(0, 250));
			shot("freecam", 3);
			s.check(Math.abs(at()[1] + 60) < 0.1 && (float) client(mc -> mc.player.getXRot()) < 10, "the body moved too");
			s.check((double) client(mc -> mc.gameRenderer.mainCamera().position().y) > -54, "the camera did not move");
			double far = eyes();
			s.client(mc -> {
				dev.nyxclient.module.Modules.CAMERA_TIME.set(1f);
				dev.nyxclient.plus.See.FREECAM.setEnabled(false);
			});
			shot("freecam-return", 10);
			double half = eyes();
			s.c.waitTicks(20);
			s.client(mc -> dev.nyxclient.module.Modules.CAMERA_TIME.set(0.4f));
			s.check(half > 0.5 && half < far - 0.5 && eyes() < 0.01, "should glide back: " + far + " " + half + " " + eyes());
		});
		s.cmd("fill -8 -60 -8 8 -50 8 air", "tp @s 0.5 -60 -4.5 0 30");
		with("breadcrumbs", () -> {
			run(25);
			s.cmd("tp @s 0.5 -56 -4.5 0 40");
			shot("crumbs", 3);
		});

		reset();
		with("new_chunks", () -> {
			s.cmd("setblock 0 -58 6 water");
			shot("newchunks", 40);
			s.cmd("setblock 0 -58 6 air");
			s.c.waitTicks(60);
		}, "y", -56);

		reset();
		with("logout_spots", () -> {
			java.util.UUID id = java.util.UUID.randomUUID();
			s.client(mc -> {
				var p = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(id, "Steve"));
				p.setId(-99);
				p.snapTo(0.5, -60, 4.5, 180, 0);
				mc.level.addEntity(p);
			});
			s.c.waitTicks(3);
			s.client(mc -> {
				mc.level.removeEntity(-99, Entity.RemovalReason.DISCARDED);
				mc.getConnection().handlePlayerInfoRemove(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(List.of(id)));
			});
			shot("logout", 3);
		});
	}

	private void dig() {
		double[] time = {0, 0};
		for (int i = 0; i < 2; i++) {
			int n = i;
			reset();
			s.cmd("fill 0 -60 2 0 -59 2 dirt", "item replace entity @s hotbar.0 with iron_shovel");
			Runnable dig = () -> {
				s.c.getInput().holdKey(o -> o.keyAttack);
				for (int t = 0; t < 60 && !air(0, -59, 2); t++) {
					s.c.waitTick();
					time[n] = t;
				}
				s.c.getInput().releaseKey(o -> o.keyAttack);
				s.check(air(0, -59, 2), "not broken");
			};
			if (i == 0) dig.run();
			else with("fast_break", dig, "speed", 1.4);
		}
		s.check(time[1] < time[0], "fast_break: " + time[0] + " then " + time[1]);

		reset();
		s.cmd("fill 0 -60 2 0 -59 2 stone", "item replace entity @s hotbar.0 with iron_sword", "item replace entity @s hotbar.3 with iron_shovel", "item replace entity @s hotbar.5 with diamond_pickaxe");
		with("auto_tool", () -> {
			s.c.getInput().holdKey(o -> o.keyAttack);
			s.c.waitTicks(3);
			s.check(client(mc -> mc.player.getInventory().getSelectedSlot()).equals(5), "wrong tool " + client(mc -> mc.player.getInventory().getSelectedSlot()));
			until("not broken", 40, () -> air(0, -59, 2));
			s.c.getInput().releaseKey(o -> o.keyAttack);
			s.c.waitTicks(3);
			s.check(client(mc -> mc.player.getInventory().getSelectedSlot()).equals(0), "did not go back");
		});

		reset();
		s.cmd("setblock 0 -59 2 dirt");
		with("auto_mine", () -> until("not broken", 60, () -> air(0, -59, 2)));
		s.check(client(mc -> mc.options.keyAttack.isDown()).equals(false), "auto_mine: still holds the button");

		reset();
		s.cmd("setblock 0 -59 2 stone", "item replace entity @s hotbar.5 with iron_pickaxe");
		with("packet_mine", () -> {
			press(o -> o.keyAttack, 2);
			s.cmd("tp @s 0.5 -60 0.5 90 0");
			shot("packetmine", 1);
			until("not broken", 60, () -> air(0, -59, 2));
			s.check(client(mc -> mc.player.getInventory().getSelectedSlot()).equals(0), "slot changed");
		});

		int[] put = {0, 0};
		for (int i = 0; i < 2; i++) {
			int n = i;
			reset();
			s.cmd("item replace entity @s hotbar.0 with stone 64", "fill 0 -60 4 0 -59 4 stone", "tp @s 0.5 -60 0.5 0 5");
			s.client(mc -> mc.player.getInventory().setSelectedSlot(0));
			Runnable place = () -> {
				s.c.waitTicks(5);
				press(o -> o.keyUse, 7);
				s.c.waitTicks(2);
				put[n] = 64 - server(p -> p.getInventory().getItem(0).getCount());
			};
			if (i == 0) place.run();
			else with("fast_place", place);
		}
		s.check(put[1] > put[0], "fast_place: " + put[0] + " then " + put[1]);
	}

	private boolean air(int x, int y, int z) {
		return block(x, y, z).equals("air");
	}

	private String block(int x, int y, int z) {
		return server(p -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(new net.minecraft.core.BlockPos(x, y, z)).getBlock()).getPath());
	}

	private void build() {
		reset();
		s.cmd("setblock 0 -55 0 stone", "item replace entity @s hotbar.4 with oak_planks 64", "item replace entity @s hotbar.3 with sand 64", "tp @s 0.5 -54 0.5 0 0");
		with("scaffold", () -> {
			run(30);
			s.check(at()[1] == -54 && at()[2] > 4, "fell off the bridge: " + at()[1] + " at " + at()[2]);
			shot("scaffold", 1);
			press(o -> o.keyJump, 40);
			s.c.waitTicks(10);
			s.check(at()[1] > -52, "did not go up: " + at()[1]);
		});
		s.cmd("fill -8 -60 -8 8 -30 20 air");

		reset();
		s.cmd("item replace entity @s hotbar.4 with obsidian 64", "tp @s 0.5 -60 0.5 0 40");
		with("surround", () -> until("not closed in", 30, () -> block(1, -60, 0).equals("obsidian") && block(-1, -60, 0).equals("obsidian") && block(0, -60, 1).equals("obsidian") && block(0, -60, -1).equals("obsidian")));

		reset();
		s.cmd("fill -1 -61 3 1 -60 5 obsidian", "setblock 0 -60 4 air", "item replace entity @s hotbar.4 with obsidian 64", "summon zombie 2.5 -60 4.5 {NoAI:1b}");
		with("hole_fill", () -> until("hole still open", 30, () -> block(0, -60, 4).equals("obsidian")), "monsters", true);
		s.cmd("fill -8 -61 -8 8 -61 8 grass_block");

		reset();
		s.cmd("item replace entity @s hotbar.4 with obsidian 64", "summon zombie 0.5 -60 3.5 {NoAI:1b}");
		with("auto_trap", () -> {
			until("not trapped", 40, () -> block(0, -60, 2).equals("obsidian") && block(0, -59, 2).equals("obsidian") && block(1, -59, 3).equals("obsidian") && block(0, -58, 3).equals("obsidian"));
			shot("trap", 1);
		}, "monsters", true);
	}

	private void life() {
		reset();
		var list = List.of("help", "minecraft:help", "essentials:home", "home", "GrimAC:grim", "fac", "worldedit:wand", "mine");
		s.check(dev.nyxclient.plus.Scan.plugins(list).toString().equals("[essentials, grimac, worldedit]"), "server_scan: plugins " + dev.nyxclient.plus.Scan.plugins(list));
		s.check(dev.nyxclient.plus.Scan.anticheats(list, List.of("Mine", "other")).toString().equals("[FlakeAC, Grim, Mine]"), "server_scan: anticheats " + dev.nyxclient.plus.Scan.anticheats(list, List.of("Mine", "other")));
		with("derp", () -> {
			float before = server(p -> p.getYRot());
			s.c.waitTicks(5);
			s.check(server(p -> p.getYRot()) != before, "others see nothing");
			s.check((float) client(mc -> mc.player.getYRot()) == 0, "your own view turned");
		});
		with("anti_afk", () -> {
			float before = (float) client(mc -> mc.player.getYRot());
			s.c.waitTicks(110);
			s.check((float) client(mc -> mc.player.getYRot()) != before, "never moved");
		}, "every", 5);
		reset();
		with("fake_player", () -> {
			s.c.waitTicks(3);
			s.cmd("tp @s 0.5 -60 -3 0 5");
			shot("fake", 3);
			s.check(client(mc -> mc.level.players().size()).equals(2), "no copy");
		});
		s.c.waitTicks(2);
		s.check(client(mc -> mc.level.players().size()).equals(1), "fake_player: the copy stays");

		s.cmd("gamerule immediate_respawn false");
		with("auto_respawn", () -> {
			s.cmd("kill @s");
			s.c.waitTicks(25);
			s.check(client(mc -> mc.player.isAlive() && mc.gui.screen() == null).equals(true), "still dead");
		});

		with("auto_reconnect", () -> {
			s.client(mc -> {
				var m = Modules.all().stream().filter(x -> x.id.equals("auto_reconnect")).findFirst().orElseThrow();
				try {
					var last = m.getClass().getDeclaredField("last");
					last.setAccessible(true);
					last.set(m, new net.minecraft.client.multiplayer.ServerData("test", "127.0.0.1:1", net.minecraft.client.multiplayer.ServerData.Type.OTHER));
				} catch (ReflectiveOperationException e) {
					throw new AssertionError(e);
				}
				mc.gui.setScreen(new net.minecraft.client.gui.screens.DisconnectedScreen(new net.minecraft.client.gui.screens.TitleScreen(), net.minecraft.network.chat.Component.literal("Disconnected"), net.minecraft.network.chat.Component.literal("You were kicked")));
			});
			shot("reconnect", 10);
			s.check(client(mc -> net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(mc.gui.screen()).stream().anyMatch(w -> w.getMessage().getString().startsWith("Reconnecting in"))).equals(true), "no countdown");
		}, "delay", 60);
		s.closeScreen();

		s.client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.ClickGui()));
		shot("menu", 20);
		s.closeScreen();
	}

	private double eyes() {
		return (double) client(mc -> mc.gameRenderer.mainCamera().position().distanceTo(mc.player.getEyePosition()));
	}
}
