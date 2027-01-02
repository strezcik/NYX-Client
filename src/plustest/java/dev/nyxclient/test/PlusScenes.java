package dev.nyxclient.test;

import dev.nyxclient.plus.Plus;
import dev.nyxclient.plus.Sus;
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
		scenes.put("p-fight", scene(this::fight));
		scenes.put("p-spear", scene(this::spear));
		scenes.put("p-bots", scene(this::bots));
		scenes.put("p-items", scene(this::items));
		scenes.put("p-blasts", scene(this::blasts));
		scenes.put("p-see", scene(this::see));
		scenes.put("p-sus", scene(this::sus));
		scenes.put("p-locate", scene(this::locate));
		scenes.put("p-noise", scene(this::noise));
		scenes.put("p-hidden", scene(this::hidden));
		scenes.put("p-saved", scene(this::saved));
		scenes.put("p-wild", scene(this::wild));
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

	/** Presses the lunge key; how far the server saw you go, and that your own item is back in hand. */
	private double lunge() {
		s.cmd("tp @s 0.5 -60 0.5 0 0");
		s.c.waitTicks(25);
		s.c.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_G);
		s.c.waitTicks(15);
		s.check(client(mc -> mc.player.getInventory().getSelectedSlot()).equals(0), "slot not restored");
		s.check(server(p -> p.getInventory().getSelectedSlot()) == 0, "server still has the spear in hand");
		return server(p -> p.getZ() - 0.5);
	}

	private int worn(int slot) {
		return server(p -> p.getInventory().getItem(slot).getDamageValue());
	}

	private void spear() {
		reset();
		s.cmd("gamemode survival @s", "effect give @s saturation 1 10", "item replace entity @s hotbar.0 with iron_sword",
			"item replace entity @s hotbar.3 with iron_spear[enchantments={lunge:1}]", "item replace entity @s hotbar.5 with iron_spear[enchantments={lunge:3}]");
		s.client(mc -> {
			mc.player.getInventory().setSelectedSlot(0);
			((Setting.Key) setting(Modules.all().stream().filter(m -> m.id.equals("spear_swap")).findFirst().orElseThrow(), "use"))
				.set(com.mojang.blaze3d.platform.InputConstants.KEY_G);
		});
		s.check(Math.abs(lunge()) < 0.1, "lunged while off");
		with("spear_swap", () -> {
			zombie(3.5, "");
			double far = lunge();
			s.check(far > 1.5, "went only " + far);
			s.check(worn(5) > 0 && worn(3) == 0, "not the spear with the most Lunge");
			s.check(mob("zombie") < 20, "the jab did not hit");
			s.cmd("kill @e[type=zombie]");
			System.out.println("PLUS lunge " + far);

			// Your own pick in the meantime stays.
			s.c.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_G);
			s.client(mc -> mc.player.getInventory().setSelectedSlot(7));
			s.c.waitTicks(10);
			s.check(client(mc -> mc.player.getInventory().getSelectedSlot()).equals(7), "took over your own pick");
			s.client(mc -> mc.player.getInventory().setSelectedSlot(0));

			// Nothing to lunge with: nothing happens.
			s.cmd("item replace entity @s hotbar.3 with iron_spear", "item replace entity @s hotbar.5 with air");
			zombie(3.5, "");
			s.check(Math.abs(lunge()) < 0.1 && mob("zombie") == 20, "used a spear without Lunge");
		});
		with("spear_swap", () -> {
			lunge();
			s.check(mob("zombie") < 20, "the plain jab did not hit");
		}, "lunge", false, "back", 6);
	}

	private void fight() {
		s.cmd("difficulty normal", "time set midnight");
		// Hits a crystal: gone on this side within the same tick.
		reset();
		s.cmd("effect give @s resistance 60 4", "summon end_crystal 0.5 -60 3.5 {ShowBottom:0b}");
		s.c.waitTicks(5);
		with("fast_crystals", () -> {
			s.check((boolean) client(mc -> {
				for (Entity e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) {
					mc.gameMode.attack(mc.player, e);
					return mc.level.getEntity(e.getId()) == null;
				}
				return false;
			}), "crystal stayed");
			s.c.waitTicks(30);
			s.check(crystals() == 0, "crystal came back");
			s.cmd("fill -8 -61 -8 8 -61 8 grass_block", "fill -8 -63 -8 8 -62 8 dirt", "summon end_crystal 0.5 -60 3.5");
			s.c.waitTicks(5);
			s.client(mc -> {
				var all = new java.util.ArrayList<Entity>();
				mc.level.entitiesForRendering().forEach(all::add);
				all.forEach(dev.nyxclient.ui.Instant::remove);
			});
			s.check(crystals() == 0, "crystal not taken away");
			until("a crystal the server kept never came back", 40, () -> crystals() == 1);
		});
		for (boolean ghosts : new boolean[] {false, true}) {
			reset();
			s.cmd("effect give @s resistance 60 4", "setblock 0 -60 3 respawn_anchor[charges=1]");
			s.c.waitTicks(3);
			s.client(mc -> Modules.NO_GHOSTS.setEnabled(ghosts));
			with("fast_anchors", () -> {
				var at = new net.minecraft.core.BlockPos(0, -60, 3);
				s.check((boolean) client(mc -> {
					mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false));
					return mc.level.getBlockState(at).isAir();
				}), "anchor stayed");
				s.c.waitTicks(10);
				s.check(server(p -> p.level().getBlockState(at).isAir()), "server kept the anchor");
				s.check((boolean) client(mc -> mc.level.getBlockState(at).isAir()), "anchor came back");
			});
			s.client(mc -> Modules.NO_GHOSTS.setEnabled(false));
			s.cmd("fill -8 -61 -8 8 -61 8 grass_block", "fill -8 -63 -8 8 -62 8 dirt");
		}

		reset();
		zombie(3, "");
		s.cmd("item replace entity @s hotbar.0 with iron_sword", "item replace entity @s hotbar.4 with diamond_sword");
		with("kill_aura", () -> {
			until("never hit", 60, () -> mob("zombie") < 20);
			s.check(client(mc -> mc.player.getInventory().getSelectedSlot()).equals(4), "kept the worse weapon");
			s.c.takeScreenshot("fight-ring");
		}, "best", true);

		// It was at 2.5 a moment ago and is out of reach now.
		reset();
		zombie(2.5, "");
		with("backtrack", () -> {
			s.c.waitTicks(4);
			s.cmd("tp @e[type=zombie] 0.5 -60 5");
			until("did not move", 20, () -> (boolean) client(mc -> {
				for (Entity e : mc.level.entitiesForRendering()) if (e instanceof Monster) return e.getZ() > 4.2;
				return false;
			}));
			s.c.takeScreenshot("fight-backtrack");
			s.c.getInput().pressKey(o -> o.keyAttack);
			until("old place not hit", 10, () -> mob("zombie") < 20);
		}, "time", 500);

		reset();
		s.check((float) client(mc -> {
			mc.player.resetAttackStrengthTicker();
			return mc.player.getAttackStrengthScale(0);
		}) < 1, "no cooldown to begin with");
		with("no_cooldown", () -> s.check((float) client(mc -> {
			mc.player.resetAttackStrengthTicker();
			return mc.player.getAttackStrengthScale(0);
		}) == 1, "still cools down"));

		reset();
		zombie(6, "");
		java.util.Set<String> spots = new java.util.HashSet<>();
		with("teleport_aura", () -> {
			for (int i = 0; i < 40; i++) {
				spots.add(server(p -> Math.round(p.getX()) + " " + Math.round(p.getZ())));
				s.c.waitTick();
			}
			s.check(spots.size() > 5, "only at " + spots);
			s.check(mob("zombie") < 20, "never hit");
			s.cmd("kill @e[type=zombie]");
			until("did not go back", 40, () -> server(p -> p.position().distanceTo(new net.minecraft.world.phys.Vec3(0.5, -60, 0.5)) < 1));
		});

		// Down onto a raised shield.
		reset();
		s.cmd("item replace entity @s hotbar.0 with iron_sword", "item replace entity @s hotbar.3 with iron_axe", "item replace entity @s hotbar.4 with mace",
			"time set midnight");
		s.client(mc -> mc.player.getInventory().setSelectedSlot(0));
		join();
		// The server spares a player who has just joined.
		s.c.waitTicks(80);
		s.world.getServer().runOnServer(sv -> {
			var e = sv.getPlayerList().getPlayerByName("Enemy");
			e.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHIELD));
			e.snapTo(0.5, -60, 2, 180, 0);
			e.setYHeadRot(180);
			e.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
		});
		s.c.waitTicks(15);
		with("stun_slam", () -> {
			s.cmd("tp @s 0.5 -52 1 0 60");
			until("shield still up or no smash", 60, () -> s.world.getServer().computeOnServer(sv -> sv.getPlayerList().getPlayerByName("Enemy").getHealth()) < 12);
			s.check(client(mc -> mc.player.getInventory().getSelectedSlot()).equals(0), "slot not restored");
		}, "auto", true);
		s.world.getServer().runOnServer(sv -> sv.getPlayerList().remove(sv.getPlayerList().getPlayerByName("Enemy")));

		reset();
		s.cmd("fill -3 -61 2 4 -61 6 obsidian", "item replace entity @s hotbar.5 with end_crystal 16", "effect give @s resistance 60 4");
		zombie(4.5, "");
		with("crystal_aura", () -> until("no damage", 60, () -> mob("zombie") < 20), "monsters", true, "most", 20, "speed", "All at once");
		reset();
		s.cmd("fill -3 -61 2 4 -61 6 grass_block", "item replace entity @s hotbar.5 with respawn_anchor 4", "item replace entity @s hotbar.6 with glowstone 4", "effect give @s resistance 60 4");
		zombie(4.5, "");
		with("anchor_aura", () -> until("no damage", 60, () -> mob("zombie") < 20), "monsters", true, "most", 20, "speed", "All at once");
		s.cmd("fill -8 -61 -8 8 -61 8 grass_block", "fill -8 -63 -8 8 -62 8 dirt");
	}

	/** Someone else on the server, without a game behind them. */
	private void join() {
		s.world.getServer().runOnServer(sv -> {
			var profile = new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("Enemy".getBytes()), "Enemy");
			var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
			var enemy = new ServerPlayer(sv, sv.overworld(), profile, cookie.clientInformation());
			var line = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
			new io.netty.channel.embedded.EmbeddedChannel(line);
			sv.getPlayerList().placeNewPlayer(line, enemy, cookie);
			enemy.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			enemy.snapTo(0.5, -60, 2, 180, 0);
		});
	}

	private int crystals() {
		return (int) client(mc -> {
			int n = 0;
			for (Entity e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) n++;
			return n;
		});
	}

	private void bots() {
		// Two corners, a 5 x 2 x 4 block of stone, one bedrock that has to stay.
		reset();
		s.cmd("fill -2 -60 4 2 -59 7 stone", "setblock 1 -60 6 bedrock", "item replace entity @s hotbar.0 with diamond_pickaxe[enchantments={efficiency:5}]", "effect give @s haste 100 2");
		s.client(mc -> mc.player.getInventory().setSelectedSlot(0));
		s.c.waitTicks(5);
		var a = new net.minecraft.core.BlockPos(-2, -60, 4);
		var b = new net.minecraft.core.BlockPos(2, -59, 7);
		with("area_miner", () -> {
			for (var corner : List.of(a, b)) {
				s.client(mc -> mc.hitResult = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(corner), net.minecraft.core.Direction.UP, corner, false));
				s.check((boolean) client(mc -> dev.nyxclient.plus.Plus.holdClick()), "corner not taken");
			}
			s.c.waitTicks(15);
			s.c.takeScreenshot("bot-miner");
			until("not dug out: " + "see picture", 700, () -> server(p -> {
				int n = 0;
				for (var at : net.minecraft.core.BlockPos.betweenClosed(a, b)) if (!p.level().getBlockState(at).isAir()) n++;
				return n == 1;
			}));
			until("did not stop", 60, () -> !(boolean) client(mc -> Modules.all().stream().anyMatch(m -> m.id.equals("area_miner") && m.enabled())));
		}, "full", false);

		// A small house with stairs, slabs, a door, a log on its side and a torch on the wall, in all three formats.
		reset();
		s.cmd("fill 2 -60 -7 6 -56 -3 air");
		var plan = new java.util.LinkedHashMap<net.minecraft.core.BlockPos, String>();
		for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) for (int y = 0; y < 3; y++) if (x == 0 || x == 3 || z == 0 || z == 3) plan.put(new net.minecraft.core.BlockPos(x, y, z), "minecraft:oak_planks");
		plan.put(new net.minecraft.core.BlockPos(1, 0, 0), "minecraft:oak_door[facing=south,half=lower,hinge=left]");
		plan.put(new net.minecraft.core.BlockPos(1, 1, 0), "minecraft:oak_door[facing=south,half=upper,hinge=left]");
		plan.put(new net.minecraft.core.BlockPos(0, 2, 0), "minecraft:oak_log[axis=x]");
		plan.put(new net.minecraft.core.BlockPos(3, 2, 0), "minecraft:oak_stairs[facing=west,half=bottom]");
		plan.put(new net.minecraft.core.BlockPos(3, 2, 3), "minecraft:stone_slab[type=bottom]");
		plan.put(new net.minecraft.core.BlockPos(2, 1, 0), "minecraft:oak_stairs[facing=east,half=top]");
		try {
			var folder = dev.nyxclient.plus.Schematic.folder();
			for (String type : List.of("litematic", "schem", "nbt")) {
				var f = folder.resolve("nyxtest." + type);
				net.minecraft.nbt.NbtIo.writeCompressed(file(type, plan), f);
				var read = dev.nyxclient.plus.Schematic.load(f, net.minecraft.world.level.block.Rotation.NONE);
				s.check(read.blocks.size() == plan.size(), type + ": " + read.blocks.size() + " of " + plan.size());
				for (var e : plan.entrySet()) s.check(read.blocks.get(e.getKey()).equals(state(e.getValue())), type + ": " + e.getKey() + " is " + read.blocks.get(e.getKey()));
				java.nio.file.Files.delete(f);
			}
			net.minecraft.nbt.NbtIo.writeCompressed(file("litematic", plan), folder.resolve("nyxtest.litematic"));
		} catch (java.io.IOException e) {
			throw new AssertionError(e);
		}
		s.cmd("item replace entity @s hotbar.1 with oak_planks 64", "item replace entity @s inventory.3 with oak_door", "item replace entity @s inventory.4 with oak_log", "item replace entity @s inventory.5 with oak_stairs 4", "item replace entity @s inventory.6 with stone_slab");
		s.c.waitTicks(5);
		with("builder", () -> {
			s.c.waitTicks(3);
			var on = new net.minecraft.core.BlockPos(1, -61, 5);
			s.client(mc -> mc.hitResult = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(on), net.minecraft.core.Direction.UP, on, false));
			s.check((boolean) client(mc -> dev.nyxclient.plus.Plus.holdClick()), "place not taken");
			s.c.waitTicks(25);
			s.c.takeScreenshot("bot-builder-a");
			var o = new net.minecraft.core.BlockPos(0, -60, 4);
			try {
				until("not built", 700, () -> server(p -> plan.entrySet().stream().allMatch(e -> p.level().getBlockState(o.offset(e.getKey())).getBlock() == state(e.getValue()).getBlock())));
			} finally {
				s.c.takeScreenshot("bot-builder-b");
				System.out.println("BOT wrong " + server(p -> {
					var l = new java.util.ArrayList<String>();
					plan.forEach((k, v) -> {
						var is = p.level().getBlockState(o.offset(k));
						if (!is.equals(state(v))) l.add(k.toShortString() + " " + v + " is " + is);
					});
					return l;
				}));
			}
			for (String part : List.of("0,2,0", "3,2,0", "2,1,0", "1,0,0")) {
				String[] n = part.split(",");
				var k = new net.minecraft.core.BlockPos(Integer.parseInt(n[0]), Integer.parseInt(n[1]), Integer.parseInt(n[2]));
				var want = state(plan.get(k));
				for (String prop : List.of("facing", "axis", "half")) {
					for (var q : want.getProperties()) if (q.getName().equals(prop)) s.check(server(p -> p.level().getBlockState(o.offset(k)).getValue(q).equals(want.getValue(q))), k + " has the wrong " + prop);
				}
			}
		}, "each", 20);
		try {
			java.nio.file.Files.deleteIfExists(dev.nyxclient.plus.Schematic.folder().resolve("nyxtest.litematic"));
		} catch (java.io.IOException e) {
			throw new AssertionError(e);
		}
		reset();
	}

	private static net.minecraft.world.level.block.state.BlockState state(String text) {
		try {
			return net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(net.minecraft.core.registries.BuiltInRegistries.BLOCK, text, false).blockState();
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new AssertionError(e);
		}
	}

	/** The same blocks written the way each program does. */
	private static net.minecraft.nbt.CompoundTag file(String type, Map<net.minecraft.core.BlockPos, String> plan) {
		int n = 4, h = 3;
		var states = new java.util.ArrayList<net.minecraft.world.level.block.state.BlockState>();
		states.add(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
		int[] at = new int[n * n * h];
		plan.forEach((k, v) -> {
			var st = state(v);
			if (!states.contains(st)) states.add(st);
			at[(k.getY() * n + k.getZ()) * n + k.getX()] = states.indexOf(st);
		});
		var palette = new net.minecraft.nbt.ListTag();
		states.forEach(st -> palette.add(net.minecraft.nbt.NbtUtils.writeBlockState(st)));
		var tag = new net.minecraft.nbt.CompoundTag();
		if (type.equals("nbt")) {
			var list = new net.minecraft.nbt.ListTag();
			for (int i = 0; i < at.length; i++) {
				var pos = new net.minecraft.nbt.ListTag();
				for (int v : new int[] {i % n, i / (n * n), i / n % n}) pos.add(net.minecraft.nbt.IntTag.valueOf(v));
				var b = new net.minecraft.nbt.CompoundTag();
				b.put("pos", pos);
				b.putInt("state", at[i]);
				list.add(b);
			}
			tag.put("palette", palette);
			tag.put("blocks", list);
		} else if (type.equals("schem")) {
			var in = new net.minecraft.nbt.CompoundTag();
			var blocks = new net.minecraft.nbt.CompoundTag();
			var names = new net.minecraft.nbt.CompoundTag();
			for (int i = 0; i < states.size(); i++) names.putInt(net.minecraft.commands.arguments.blocks.BlockStateParser.serialize(states.get(i)), i);
			byte[] data = new byte[at.length];
			for (int i = 0; i < at.length; i++) data[i] = (byte) at[i];
			blocks.put("Palette", names);
			blocks.putByteArray("Data", data);
			in.putShort("Width", (short) n);
			in.putShort("Height", (short) h);
			in.putShort("Length", (short) n);
			in.put("Blocks", blocks);
			tag.put("Schematic", in);
		} else {
			// A region drawn from the far corner has a negative size.
			int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(states.size() - 1));
			long[] data = new long[(at.length * bits + 63) / 64];
			for (int i = 0; i < at.length; i++) {
				int bit = i * bits;
				data[bit / 64] |= (long) at[i] << bit % 64;
				if (bit % 64 + bits > 64) data[bit / 64 + 1] |= (long) at[i] >>> 64 - bit % 64;
			}
			var region = new net.minecraft.nbt.CompoundTag();
			var pos = new net.minecraft.nbt.CompoundTag();
			var size = new net.minecraft.nbt.CompoundTag();
			pos.putInt("x", 3);
			pos.putInt("y", 0);
			pos.putInt("z", 0);
			size.putInt("x", -n);
			size.putInt("y", h);
			size.putInt("z", n);
			region.put("Position", pos);
			region.put("Size", size);
			region.put("BlockStatePalette", palette);
			region.putLongArray("BlockStates", data);
			var regions = new net.minecraft.nbt.CompoundTag();
			regions.put("a", region);
			tag.put("Regions", regions);
		}
		return tag;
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

	private void sus() {
		reset();
		var sus = Plus.SUS;
		String[] built = {"fill 16 -60 32 23 -60 37 redstone_wire", "setblock -24 -60 40 purple_shulker_box", "fill 4 -60 52 7 -60 52 deepslate[axis=x]", "fill 32 -61 64 39 -61 71 farmland[moisture=7]", "fill 32 -60 64 39 -60 71 wheat",
			"fill -46 -60 50 -33 -60 50 torch", "fill -48 -61 0 -41 -61 7 farmland[moisture=7]", "fill -48 -60 0 -41 -60 7 wheat", "setblock -44 -60 12 bell", "fill 40 -60 8 42 -58 10 stone_bricks", "fill -14 -60 24 -8 -60 24 stone_bricks"};
		s.cmd("time set noon", "gamemode creative @s", "tp @s 0.5 -60 0.5 0 5");
		s.cmd(built);
		// Kelp that grew longer than the world makes it.
		s.cmd("fill -13 -60 66 -5 -46 70 glass", "fill -12 -60 67 -6 -46 69 water", "fill -11 -60 68 -6 -49 68 kelp_plant", "fill -11 -48 68 -6 -48 68 kelp");
		for (int i = 0; i < 4; i++) s.cmd("summon armor_stand " + (20 + i * 2) + " -60 56");
		set(sus, "tell", true);
		with("sus_chunks", () -> {
			s.c.waitTicks(60);
			for (int x = -14; x <= -8; x++) {
				s.cmd("setblock " + x + " -60 24 air");
				s.c.waitTicks(2);
			}
			s.cmd("fill 40 -60 8 42 -58 10 air");
			s.c.waitTicks(40);
			expect(1, 2, Sus.Sign.REDSTONE);
			expect(-2, 2, Sus.Sign.STORAGE);
			expect(0, 3, Sus.Sign.PLACED);
			expect(2, 4, Sus.Sign.FARMS);
			expect(-3, 3, Sus.Sign.LIGHTS);
			expect(-1, 4, Sus.Sign.GROWN);
			expect(1, 3, Sus.Sign.THINGS);
			expect(-1, 1, Sus.Sign.PLAYERS);
			// A village field, an explosion, and nothing at all.
			expect(-3, 0);
			expect(2, 0);
			expect(0, 0);
			s.cmd("setblock 0 -45 0 stone", "tp @s 0.5 -44 0.5 0 25");
			shot("sus-above", 25);
			set(sus, "color", "Red");
			s.cmd("tp @s 0.5 -44 0.5 0 60", "fill -20 -44 6 20 -30 6 stone");
			s.cmd("tp @s 0.5 -44 0.5 0 15");
			shot("sus-through", 25);
			set(sus, "walls", false);
			shot("sus-wall", 10);
			set(sus, "walls", true);
			set(sus, "color", "White");
			s.cmd("fill -20 -44 6 20 -30 6 air", "tp @s -7.5 -57 14.5 0 15");
			shot("sus-near", 25);
			set(sus, "mode", "Activity right now");
			expect(1, 2);
			expect(-1, 1, Sus.Sign.PLAYERS);
			set(sus, "mode", "Old plants");
			expect(-1, 4, Sus.Sign.GROWN);
			expect(-1, 1);
			set(sus, "mode", "Bases");
			expect(-2, 2, Sus.Sign.STORAGE);
			expect(-1, 4);
			set(sus, "mode", "Own choice");
			set(sus, "sign_storage", false);
			expect(-2, 2);
			set(sus, "sign_storage", true);
			set(sus, "mode", "Everything");
			set(sus, "sensitivity", 1);
			expect(1, 2);
			set(sus, "sensitivity", 5);
		});
		set(sus, "tell", false);
		s.cmd("kill @e[type=armor_stand]", "setblock 0 -45 0 air", "fill -13 -60 66 -5 -46 70 air", "fill 32 -61 64 39 -61 71 grass_block", "fill -48 -61 0 -41 -61 7 grass_block", "tp @s 0.5 -60 0.5 0 5");
		for (String b : built) if (!b.contains("farmland")) s.cmd(b.startsWith("setblock") ? b.replaceAll(" [a-z_]+$", " air") : b.replaceAll(" [a-z_]+(\\[.*])?$", " air"));
	}

	private void enemy(double x, double y, double z) {
		s.world.getServer().runOnServer(sv -> {
			var e = sv.getPlayerList().getPlayerByName("Enemy");
			e.setNoGravity(true);
			// The server tells nobody of a player who has not had a tick.
			e.doTick();
			e.snapTo(x, y, z, 180, 0);
			sv.overworld().getChunkSource().move(e);
			sv.overworld().getWaypointManager().remakeConnections(e);
		});
	}

	private net.minecraft.world.phys.Vec3 enemyAt() {
		return s.c.computeOnClient(mc -> dev.nyxclient.plus.Find.LOCATOR.at(java.util.UUID.nameUUIDFromBytes("Enemy".getBytes())));
	}

	/** Someone far away whom the server never shows: only their direction comes through. */
	private void locate() {
		reset();
		s.cmd("gamemode creative @s", "gamerule locator_bar true", "time set noon");
		join();
		enemy(700.5, -30, 2500.5);
		s.c.waitTicks(10);
		with("player_locator", () -> {
			s.check(client(mc -> mc.level.players().size()).equals(1), "the client sees the other player");
			s.check(enemyAt() == null, "knows it from one direction: " + enemyAt());
			shot("locate-before", 5);
			for (int x = 0; x <= 260; x += 10) {
				s.cmd("tp @s " + x + " -60 0.5 -15 0");
				s.c.waitTicks(3);
			}
			var at = enemyAt();
			s.check(at != null && Math.hypot(at.x - 700, at.z - 2500) < 60, "measured " + at);
			System.out.println("PLUS located " + at + " instead of 700 2500");
			shot("locate-far", 5);

			// They move on: the old directions are forgotten.
			enemy(-900.5, -30, 1500.5);
			for (int x = 260; x >= -200; x -= 10) {
				s.cmd("tp @s " + x + " -60 0.5 30 0");
				s.c.waitTicks(3);
			}
			at = enemyAt();
			s.check(at != null && Math.hypot(at.x + 900, at.z - 1500) < 60, "after moving: " + at);
			System.out.println("PLUS located " + at + " instead of -900 1500");

			// Nearer than that the server tells the chunk.
			s.cmd("tp @s 0.5 -60 0.5 0 0");
			enemy(8.5, -30, 300.5);
			s.c.waitTicks(10);
			at = enemyAt();
			s.check(at != null && Math.hypot(at.x - 8, at.z - 300) < 12, "nearby: " + at);
			shot("locate-near", 5);
		});
		s.world.getServer().runOnServer(sv -> sv.getPlayerList().remove(sv.getPlayerList().getPlayerByName("Enemy")));
	}

	private String heard(int x, int y, int z) {
		return s.c.computeOnClient(mc -> dev.nyxclient.plus.Find.NOISES.at(new net.minecraft.core.BlockPos(x, y, z)));
	}

	/** Makes the client see plain stone where a base is, as an anti-ESP does. */
	private void hide(int x1, int y1, int z1, int x2, int y2, int z2) {
		s.client(mc -> net.minecraft.core.BlockPos.betweenClosed(x1, y1, z1, x2, y2, z2).forEach(p -> mc.level.setBlock(p, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 0)));
	}

	private void noise() {
		reset();
		s.cmd("gamemode creative @s", "time set noon", "tp @s 0.5 -60 0.5 0 5", "fill -4 -60 38 8 -57 46 stone", "setblock 0 -59 40 chest", "setblock 5 -59 42 sticky_piston[facing=up]", "setblock 7 -59 42 dispenser");
		s.c.waitTicks(10);
		hide(0, -59, 40, 7, -59, 42);
		with("noise_finder", () -> {
			s.world.getServer().runOnServer(sv -> {
				var l = sv.overworld();
				var chest = new net.minecraft.core.BlockPos(0, -59, 40);
				l.blockEvent(chest, net.minecraft.world.level.block.Blocks.CHEST, 1, 1);
				l.destroyBlock(new net.minecraft.core.BlockPos(-3, -58, 45), false);
				l.destroyBlock(new net.minecraft.core.BlockPos(-3, -60, 5), false);
				l.globalLevelEvent(1023, new net.minecraft.core.BlockPos(500, -60, 500), 0);
				// What a cow or a zombie does is no news.
				l.playSound(null, new net.minecraft.core.BlockPos(2, -60, 12), net.minecraft.sounds.SoundEvents.ZOMBIE_AMBIENT, net.minecraft.sounds.SoundSource.HOSTILE, 1, 1);
				l.playSound(null, new net.minecraft.core.BlockPos(-2, -60, 12), net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 1, 1);
			});
			s.cmd("setblock 5 -59 43 redstone_block", "setblock 7 -59 43 redstone_block");
			s.c.waitTicks(10);
			s.check("Chest".equals(heard(0, -59, 40)), "chest: " + heard(0, -59, 40));
			s.check("Sticky Piston".equals(heard(5, -59, 42)), "piston: " + heard(5, -59, 42));
			s.check("Dispenser".equals(heard(7, -59, 42)), "dispenser: " + heard(7, -59, 42));
			s.check("Stone".equals(heard(-3, -58, 45)), "mined: " + heard(-3, -58, 45));
			s.check(heard(-2, -60, 12) != null, "player not heard");
			s.check(heard(2, -60, 12) == null, "a zombie counts");
			s.check(heard(-3, -60, 5) == null, "right next to you");
			shot("noise", 5);
		});
		s.cmd("fill -4 -60 38 8 -57 46 air");
	}

	private void hidden() {
		reset();
		s.cmd("gamemode creative @s", "time set noon", "tp @s 0.5 -60 0.5 0 5", "fill 16 -60 32 31 -56 47 stone", "fill 20 -58 36 23 -58 36 chest", "setblock 26 -58 40 spawner", "setblock 2 -60 20 chest");
		s.c.waitTicks(10);
		var change = new net.minecraft.core.BlockPos(29, -58, 44);
		s.world.getServer().runOnServer(sv -> {
			// The chunk as an anti-ESP that forgets what blocks hold sends it: stone everywhere.
			var chunk = sv.overworld().getChunk(1, 2);
			var real = new java.util.HashMap<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState>();
			for (var p : chunk.getBlockEntities().keySet()) real.put(p, chunk.getBlockState(p));
			java.util.function.BiConsumer<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState> put = (p, b) -> chunk.getSection(chunk.getSectionIndex(p.getY())).setBlockState(p.getX() & 15, p.getY() & 15, p.getZ() & 15, b);
			real.keySet().forEach(p -> put.accept(p, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()));
			sv.getPlayerList().getPlayers().getFirst().connection.send(new net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket(chunk, sv.overworld().getLightEngine(), null, null));
			real.forEach(put);
		});
		s.c.waitTicks(5);
		s.c.waitTicks(20);
		try {
			// By the clock, and the test runs faster than that.
			Thread.sleep(5000);
		} catch (InterruptedException e) {
			throw new AssertionError(e);
		}
		with("hidden_blocks", () -> {
			s.world.getServer().runOnServer(sv -> sv.getPlayerList().getPlayers().getFirst().connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(change, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState())));
			s.c.waitTicks(5);
			s.check(client(mc -> mc.level.getBlockState(new net.minecraft.core.BlockPos(20, -58, 36)).is(net.minecraft.world.level.block.Blocks.STONE)).equals(true), "the test did not hide the chest");
			var got = s.c.computeOnClient(mc -> dev.nyxclient.plus.Find.HIDDEN.blocks());
			s.check(got.size() == 5 && got.contains(new net.minecraft.core.BlockPos(20, -58, 36)) && got.contains(new net.minecraft.core.BlockPos(26, -58, 40)), "found " + got);
			s.check(s.c.computeOnClient(mc -> dev.nyxclient.plus.Find.HIDDEN.changed()).equals(java.util.Set.of(change)), "changes: " + client(mc -> dev.nyxclient.plus.Find.HIDDEN.changed()));
			s.cmd("tp @s 10.5 -58 12.5 -25 0");
			shot("hidden", 10);
			// Shown after all, it is no longer hidden.
			s.world.getServer().runOnServer(sv -> sv.overworld().getChunkSource().blockChanged(new net.minecraft.core.BlockPos(20, -58, 36)));
			s.c.waitTicks(5);
			s.check(s.c.computeOnClient(mc -> dev.nyxclient.plus.Find.HIDDEN.blocks().size()) == 4, "a shown chest still counts");
		});
		s.cmd("fill 16 -60 32 31 -56 47 air", "setblock 2 -60 20 air");
	}

	private java.util.Set<net.minecraft.core.BlockPos> savedNow() {
		s.c.waitTicks(15);
		return s.c.computeOnClient(mc -> dev.nyxclient.plus.Find.ENTITIES.saved());
	}

	private void saved() {
		reset();
		// Out and back in, so nothing of the scenes before is remembered.
		s.cmd("gamemode creative @s", "time set noon", "execute in the_nether run tp @s 0.5 100 0.5");
		s.c.waitTicks(40);
		s.cmd("execute in overworld run tp @s 0.5 -60 0.5 0 5");
		s.c.waitTicks(40);
		var far = new net.minecraft.core.BlockPos(3, -60, 30);
		var near = new net.minecraft.core.BlockPos(0, -60, 4);
		// Before it is switched on.
		s.cmd("setblock 3 -60 30 chest", "setblock 0 -60 4 barrel");
		with("block_entity_debug", () -> {
			s.check(savedNow().equals(java.util.Set.of(far, near)), "saved " + savedNow());
			// Hidden again, one block and then the whole chunk without a word about the chest.
			s.world.getServer().runOnServer(sv -> {
				var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
				var line = sv.getPlayerList().getPlayers().getFirst().connection;
				line.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(far, stone));
				var chunk = sv.overworld().getChunk(0, 1);
				var chest = chunk.getBlockEntities().remove(far);
				var section = chunk.getSection(chunk.getSectionIndex(far.getY()));
				var real = section.setBlockState(far.getX() & 15, far.getY() & 15, far.getZ() & 15, stone);
				line.send(new net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket(chunk, sv.overworld().getLightEngine(), null, null));
				section.setBlockState(far.getX() & 15, far.getY() & 15, far.getZ() & 15, real);
				chunk.getBlockEntities().put(far, chest);
			});
			s.check(savedNow().contains(far), "forgot the chest when it was hidden");
			s.check(client(mc -> mc.level.getBlockState(far).is(net.minecraft.world.level.block.Blocks.STONE)).equals(true), "the test did not hide the chest");
			shot("saved", 5);
			// Broken in front of you, it is gone for good.
			s.cmd("setblock 0 -60 4 air");
			s.check(savedNow().equals(java.util.Set.of(far)), "a broken barrel stays: " + savedNow());
			s.cmd("tp @s 3000 -60 0.5");
			s.c.waitTicks(20);
			s.check(savedNow().isEmpty(), "still saved out of range");
			s.cmd("tp @s 0.5 -60 0.5 0 5");
			s.c.waitTicks(40);
			s.check(savedNow().contains(far), "not sent again");
			s.cmd("execute in the_nether run tp @s 0.5 100 0.5");
			s.c.waitTicks(40);
			s.check(!savedNow().contains(far), "still saved in another world");
			s.cmd("execute in overworld run tp @s 0.5 -60 0.5 0 5");
			s.c.waitTicks(40);
		});
		s.cmd("setblock 3 -60 30 air");
	}

	/** Land nobody has touched should stay nearly unmarked. Leaves the test world, so on its own. */
	private void wild() {
		var old = s.world;
		try (var w = s.c.worldBuilder().setUseConsistentSettings(false).adjustSettings(u -> {
			u.setSeed("nyx");
			u.setAllowCommands(true);
		}).create()) {
			s.world = w;
			s.client(mc -> mc.options.renderDistance().set(10));
			s.cmd("gamemode spectator @a");
			with("hidden_blocks", () -> with("noise_finder", () -> with("sus_chunks", () -> {
				int all = 0, wrong = 0;
				var places = new java.util.LinkedHashMap<String, net.minecraft.core.BlockPos>();
				places.put("start", new net.minecraft.core.BlockPos(0, 0, 0));
				places.put("far", new net.minecraft.core.BlockPos(5000, 0, 3000));
				for (var tag : List.of(net.minecraft.tags.StructureTags.VILLAGE, net.minecraft.tags.StructureTags.MINESHAFT, net.minecraft.tags.StructureTags.ON_BURIED_TRIAL_CHAMBERS_MAPS, net.minecraft.tags.StructureTags.ON_ANCIENT_CITY_MAPS,
					net.minecraft.tags.StructureTags.ON_OCEAN_MONUMENT_MAPS, net.minecraft.tags.StructureTags.ON_JUNGLE_PYRAMID_MAPS, net.minecraft.tags.StructureTags.ABANDONED_CAMP))
					places.put(tag.location().getPath(), w.getServer().computeOnServer(sv -> sv.overworld().findNearestMapStructure(tag, net.minecraft.core.BlockPos.ZERO, 100, false)));
				places.put("nether", new net.minecraft.core.BlockPos(0, 0, 0));
				for (var e : places.entrySet()) {
					if (e.getValue() == null) continue;
					s.cmd("execute in " + (e.getKey().equals("nether") ? "the_nether" : "overworld") + " run tp @p " + e.getValue().getX() + " 100 " + e.getValue().getZ());
					s.c.waitTicks(260);
					String got = s.c.computeOnClient(mc -> {
						StringBuilder b = new StringBuilder();
						int loaded = 0, marked = 0;
						var here = mc.player.chunkPosition();
						for (int x = -10; x <= 10; x++) {
							for (int z = -10; z <= 10; z++) {
								if (!mc.level.getChunkSource().hasChunk(here.x() + x, here.z() + z)) continue;
								loaded++;
								var signs = Plus.SUS.signs(new net.minecraft.world.level.ChunkPos(here.x() + x, here.z() + z));
								if (signs.isEmpty()) continue;
								marked++;
								b.append(' ').append(signs);
							}
						}
						return marked + " " + loaded + " " + b;
					});
					var falsely = s.c.computeOnClient(mc -> dev.nyxclient.plus.Find.HIDDEN.blocks().size() + " hidden, " + dev.nyxclient.plus.Find.HIDDEN.changed().size() + " changes, heard " + dev.nyxclient.plus.Find.NOISES.all());
					System.out.println("PLUS ok wild " + e.getKey() + ": " + got + " | " + falsely);
					// Now and then something in the sea changes twice within a tick.
					s.check(falsely.matches("0 hidden, [0-5] changes, heard \\[]"), e.getKey() + ": " + falsely);
					wrong += Integer.parseInt(got.split(" ")[0]);
					all += Integer.parseInt(got.split(" ")[1]);
				}
				s.check(all > 1000 && wrong < all / 100, wrong + " of " + all + " untouched chunks marked");
			})));
		} finally {
			s.world = old;
		}
	}

	private void expect(int x, int z, Sus.Sign... signs) {
		var got = s.c.computeOnClient(mc -> Plus.SUS.signs(new net.minecraft.world.level.ChunkPos(x, z)));
		s.check(got.equals(List.of(signs)), "chunk " + x + " " + z + " is marked for " + got + " instead of " + List.of(signs));
	}

	private void see() {
		reset();
		s.cmd("time set noon", "tp @s 0.5 -60 0.5 0 5", "fill -4 -60 4 4 -57 4 stone");
		s.cmd("summon mannequin -1.5 -60 7", "summon zombie 1.5 -60 7 {NoAI:1b}", "summon item 3.5 -60 6 {Item:{id:\"diamond\",count:1}}");
		s.cmd("setblock -3 -60 6 chest", "setblock 3 -60 7 ender_chest", "setblock 0 -60 6 diamond_ore", "setblock 0 -59 6 deepslate_diamond_ore");
		for (String style : List.of("Glow", "Box", "Filled box")) with("esp", () -> shot("esp-" + style.charAt(0), 8), "style", style, "monsters", true, "items", true);
		for (String m : List.of("esp", "chams")) with(m, () -> shot("tracers-" + m, 8), "monsters", true, "tracers", true);
		s.cmd("summon item 2.5 -60 14 {Item:{id:\"totem_of_undying\",count:1}}", "summon item -2.5 -60 14 {Item:{id:\"dirt\",count:9}}", "summon item 0.5 -60 14 {Item:{id:\"netherite_scrap\",count:3}}");
		with("item_esp", () -> shot("items", 8), "tracers", true);
		with("search", () -> shot("tracers-search", 40), "tracers", true, "tracers_width", 3);
		with("chams", () -> shot("chams", 8), "monsters", true);
		with("storage_esp", () -> shot("storage", 20), "tracers", true);
		with("search", () -> shot("search", 40));
		s.cmd("fill -1 -64 2 1 -62 12 stone", "fill 0 -63 4 0 -62 10 air", "setblock 0 -63 7 torch");
		// One lit block has six sides, two in a row still six, and none towards light in the next section.
		byte[] lit = new byte[18 * 18 * 18];
		lit[343] = 9;
		s.check(dev.nyxclient.plus.See.shell(lit).length == 6 * 7, "one block");
		lit[344] = 9;
		s.check(dev.nyxclient.plus.See.shell(lit).length == 6 * 7, "two blocks");
		lit[342] = 9;
		s.check(dev.nyxclient.plus.See.shell(lit).length == 5 * 7, "next section");
		with("light_esp", () -> shot("light", 45));
		with("light_esp", () -> shot("light-walls", 45), "walls", false);
		// A big room with two lamps, from outside and inside.
		s.cmd("fill -9 -60 14 9 -51 32 stone hollow", "setblock -4 -58 20 torch", "setblock -4 -59 20 stone", "setblock 5 -56 27 glowstone", "tp @s 0.5 -60 0.5 0 -8");
		s.world.getConnection().waitForChunksRender();
		with("light_esp", () -> shot("light-room", 60));
		s.cmd("tp @s 7.5 -59 16.5 45 5");
		with("light_esp", () -> shot("light-inside", 60));
		s.cmd("fill -9 -60 14 9 -51 32 air", "tp @s 0.5 -60 0.5 0 5");
		java.util.Random dice = new java.util.Random(1);
		for (int i = 0; i < lit.length; i++) lit[i] = (byte) (dice.nextBoolean() ? 8 + dice.nextInt(8) : 0);
		long start = System.nanoTime();
		for (int i = 0; i < 500; i++) dev.nyxclient.plus.See.shell(lit);
		System.out.println("PLUS ok worst section " + (System.nanoTime() - start) / 500_000 + " us");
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
			s.cmd("fill -2 -60 1 2 -58 1 stone");
			shot("crumbs-wall", 8);
			s.client(mc -> dev.nyxclient.module.Modules.all().stream().filter(m -> m.id.equals("breadcrumbs")).flatMap(m -> m.settings.stream()).filter(x -> x.id.equals("walls")).forEach(x -> ((dev.nyxclient.module.Setting.Toggle) x).set(true)));
			shot("crumbs-through", 3);
			s.cmd("fill -2 -60 1 2 -58 1 air");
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

		s.client(mc -> mc.gui.setScreen(new dev.nyxclient.screen.ClickGui()));
		shot("menu", 20);
		s.closeScreen();
	}

	private double eyes() {
		return (double) client(mc -> mc.gameRenderer.mainCamera().position().distanceTo(mc.player.getEyePosition()));
	}
}
