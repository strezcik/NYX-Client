package dev.nyxclient.plus;

import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.GizmoStyle;
import java.util.Map;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.ArrayDeque;
import dev.nyxclient.ui.Instant;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Combat modules. */
public final class Fight {
	private Fight() {
	}

	static Minecraft mc() {
		return Minecraft.getInstance();
	}

	/** In the world, alive, and no screen in the way. */
	static boolean playing() {
		return mc().player != null && mc().level != null && mc().player.isAlive() && mc().gui.screen() == null;
	}

	private static boolean weapon(ItemStack s) {
		return s.has(DataComponents.WEAPON);
	}

	/** How ready the next hit is, whatever No Cooldown shows. */
	static float strength() {
		real = true;
		try {
			return mc().player.getAttackStrengthScale(0.5f);
		} finally {
			real = false;
		}
	}

	static boolean real;

	/** Ticks until the next click at this many clicks a second, never perfectly even. */
	private static float gap(float cps) {
		return 20f / cps * (0.75f + ThreadLocalRandom.current().nextFloat() * 0.5f);
	}

	static final class KillAura extends Flag {
		final Setting.Choice mode = choice("mode", "Mode", "One target", "Everyone in range");
		final Setting.Choice order = choice("order", "Goes for", "Closest", "Lowest health", "Crosshair");
		final Setting.Choice aim = choice("aim", "Aim", "Silent", "Visible", "None");
		final Setting.Slider range = slider("range", "Range", 3, 1, 6, 0.1f, " blocks");
		final Setting.Slider fov = slider("fov", "Field of view", 360, 10, 360, 10, "°");
		final Setting.Toggle full = toggle("full", "Wait for full strength", true);
		final Setting.Slider cps = slider("cps", "Clicks per second otherwise", 10, 1, 20, 1, "");
		final Setting.Toggle armed = toggle("armed", "Only with a weapon", false);
		final Setting.Toggle walls = toggle("walls", "Through walls", false);
		final Setting.Toggle stay = toggle("stay", "Stay on one target", true);
		final Setting.Toggle best = toggle("best", "Take the best weapon", false);
		final Setting.Toggle busy = toggle("busy", "Also while eating or blocking", false);
		final Setting.Toggle blocking = toggle("blocking", "Leave raised shields alone", false);
		final Setting.Toggle mark = toggle("mark", "Ring around the target", true);
		final Targets targets = new Targets(this, true, true, false);
		private float wait;
		private @Nullable LivingEntity on;

		KillAura() {
			super("kill_aura", Category.COMBAT, "Kill Aura", "Hits everything around you by itself", false);
		}

		@Override
		public void tick() {
			wait--;
			LivingEntity last = on;
			on = null;
			if (!playing()) return;
			LocalPlayer p = mc().player;
			if (armed.get() && !weapon(p.getMainHandItem()) || p.isUsingItem() && !busy.get()) return;
			List<LivingEntity> near = targets.near(range.get(), walls.get(), order.get());
			near.removeIf(e -> Math.abs(Mth.wrapDegrees(Aim.rotation(Targets.body(e))[0] - p.getYRot())) > fov.get() / 2 || blocking.get() && e.isBlocking());
			if (near.isEmpty()) return;
			if (stay.get() && last != null && near.remove(last)) near.addFirst(last);
			on = near.getFirst();
			if (best.get()) {
				int slot = -1;
				double most = power(p.getMainHandItem());
				for (int i = 0; i < 9; i++) {
					double power = power(p.getInventory().getItem(i));
					if (power <= most) continue;
					most = power;
					slot = i;
				}
				if (slot >= 0) p.getInventory().setSelectedSlot(slot);
			}
			Vec3 at = BACKTRACK.body(on);
			if (aim.get().equals("Silent")) Aim.at(at);
			else if (aim.get().equals("Visible")) {
				float[] r = Aim.rotation(at);
				Aim.turn(r[0], r[1]);
			}
			if (!aim.get().equals("None") && !Aim.arrived(at)) return;
			if (full.get() ? strength() < 1 : wait > 0) return;
			wait = Math.max(wait, -1) + gap(cps.get());
			if (mode.get().equals("One target")) Hands.hit(on);
			else near.forEach(Hands::hit);
		}

		/** Damage a second at full strength, roughly; sharper is better. */
		private static double power(ItemStack s) {
			double[] v = {1, 4};
			s.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
				if (attribute.is(Attributes.ATTACK_DAMAGE)) v[0] += modifier.amount();
				else if (attribute.is(Attributes.ATTACK_SPEED)) v[1] += modifier.amount();
			});
			for (var e : s.getEnchantments().entrySet()) if (e.getKey().is(Enchantments.SHARPNESS)) v[0] += 0.5 + e.getIntValue() * 0.5;
			return v[0] * Math.min(v[1], 2);
		}

		/** A thin ring that glides up and down around whoever is next. */
		void draw(float partial) {
			LivingEntity e = on;
			if (!enabled() || !mark.get() || e == null || !e.isAlive()) return;
			double wave = (1 - Math.cos(System.nanoTime() / 1e9 * 2.6)) / 2;
			Vec3 c = e.getPosition(partial).add(0, e.getBbHeight() * wave, 0);
			double r = e.getBbWidth() * 0.9;
			Vec3 from = c.add(r, 0, 0);
			for (int i = 1; i <= 40; i++) {
				double a = i * Math.PI / 20;
				Vec3 to = c.add(Math.cos(a) * r, 0, Math.sin(a) * r);
				Gizmos.line(from, to, Anim.white(0.9f), 2.5f).setAlwaysOnTop();
				from = to;
			}
		}
	}

	static final class TriggerBot extends Flag {
		final Setting.Toggle full = toggle("full", "Wait for full strength", true);
		final Setting.Slider delay = slider("delay", "Reaction time", 2, 0, 10, 1, " ticks");
		final Setting.Toggle armed = toggle("armed", "Only with a weapon", false);
		final Targets targets = new Targets(this, true, true, false);
		private int seen;

		TriggerBot() {
			super("trigger_bot", Category.COMBAT, "Trigger Bot", "Hits what your crosshair is on", false);
		}

		@Override
		public void tick() {
			if (!playing() || mc().player.isUsingItem() || !(mc().hitResult instanceof EntityHitResult hit) || !targets.is(hit.getEntity())
				|| armed.get() && !weapon(mc().player.getMainHandItem())) {
				seen = 0;
				return;
			}
			if (++seen <= delay.get() || full.get() && strength() < 1) return;
			Plus.access().nyx$attack();
			seen = 0;
		}
	}

	static final class AutoClicker extends Flag {
		final Setting.Toggle left = toggle("left", "Left button", true);
		final Setting.Slider leftCps = slider("left_cps", "Left clicks per second", 12, 1, 20, 1, "");
		final Setting.Toggle blocks = toggle("blocks", "Let me break blocks", true);
		final Setting.Toggle right = toggle("right", "Right button", false);
		final Setting.Slider rightCps = slider("right_cps", "Right clicks per second", 12, 1, 20, 1, "");
		private float waitLeft, waitRight;

		AutoClicker() {
			super("auto_clicker", Category.COMBAT, "Auto Clicker", "Clicks fast while you hold the button", false);
		}

		@Override
		public void tick() {
			waitLeft--;
			waitRight--;
			if (!playing() || mc().player.isUsingItem()) return;
			boolean onBlock = mc().hitResult != null && mc().hitResult.getType() == HitResult.Type.BLOCK;
			if (left.get() && mc().options.keyAttack.isDown() && waitLeft <= 0 && !(blocks.get() && onBlock)) {
				mc().missTime = 0;
				Plus.access().nyx$attack();
				waitLeft = Math.max(waitLeft, -1) + gap(leftCps.get());
			}
			if (right.get() && mc().options.keyUse.isDown() && waitRight <= 0) {
				Plus.access().nyx$use();
				waitRight = Math.max(waitRight, -1) + gap(rightCps.get());
			}
		}
	}

	static final class AimAssist extends Flag {
		final Setting.Slider speed = slider("speed", "Strength", 4, 1, 20, 0.5f, "");
		final Setting.Slider range = slider("range", "Range", 4.5f, 1, 10, 0.5f, " blocks");
		final Setting.Slider fov = slider("fov", "Field of view", 90, 10, 360, 10, "°");
		final Setting.Toggle clicking = toggle("clicking", "Only while attacking", true);
		final Setting.Toggle vertical = toggle("vertical", "Also up and down", true);
		final Targets targets = new Targets(this, true, false, false);
		private long last;

		AimAssist() {
			super("aim_assist", Category.COMBAT, "Aim Assist", "Pulls your view softly towards the enemy", false);
		}

		/** Every frame, so it moves as smoothly as the mouse. */
		void frame() {
			long now = System.nanoTime();
			float dt = Math.min((now - last) / 1e9f, 0.1f);
			last = now;
			if (!enabled() || !playing() || clicking.get() && !mc().options.keyAttack.isDown()) return;
			LivingEntity e = targets.best(range.get(), false, "Crosshair");
			if (e == null) return;
			LocalPlayer p = mc().player;
			float[] r = Aim.rotation(e.getPosition(mc().getDeltaTracker().getGameTimeDeltaPartialTick(true)).add(0, e.getBbHeight() * 0.75, 0));
			float dy = Mth.wrapDegrees(r[0] - p.getYRot()), dx = r[1] - p.getXRot();
			if (Math.abs(dy) > fov.get() / 2) return;
			float k = 1 - (float) Math.exp(-speed.get() * dt);
			// turn() takes mouse units of 0.15 degrees.
			p.turn(dy * k / 0.15, vertical.get() ? dx * k / 0.15 : 0);
		}
	}

	/** The server takes one position a tick, so a fall takes a moment: every hit waits for it and lands on the way down. */
	static final class Criticals extends Flag {
		final Setting.Choice mode = choice("mode", "Mode", "Unseen hop", "Small hop", "Full jump", "Only while falling");
		final Setting.Toggle ready = toggle("ready", "Wait for full strength: weak hits are never critical", true);
		/** Unseen hop: 1 and 2 are the positions the server gets, 3 is ready to hit. */
		private int hop;
		private @Nullable Entity held;
		private int age;

		Criticals() {
			super("criticals", Category.COMBAT, "Criticals", "Every hit lands while the server sees you falling", false);
		}

		/** True when this hit should wait for the fall. */
		boolean hold(Entity target) {
			LocalPlayer p = mc().player;
			if (!enabled() || !(target instanceof LivingEntity) || p.isInWater() || p.isInLava() || p.onClimbable() || p.isPassenger() || p.getAbilities().flying || p.hasEffect(MobEffects.BLINDNESS)
				|| p.hasEffect(MobEffects.SLOW_FALLING)) return false;
			if (p.onGround() && mode.get().equals("Only while falling")) return false;
			if (!p.onGround() && p.fallDistance > 0) {
				if (p.isSprinting()) {
					// Running hits are never critical.
					p.setSprinting(false);
					p.connection.send(new ServerboundPlayerCommandPacket(p, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
				}
				return false;
			}
			if (p.onGround() && held == null && !unseen()) {
				if (mode.get().equals("Full jump")) p.jumpFromGround();
				else p.setDeltaMovement(p.getDeltaMovement().x, 0.25, p.getDeltaMovement().z);
			}
			if (held == null) age = hop = 0;
			held = target;
			return true;
		}

		private boolean unseen() {
			return mode.get().equals("Unseen hop");
		}

		/** How far above the ground the next position the server gets is; 0 leaves it alone. */
		double lift() {
			if (held == null || !unseen() || !mc().player.onGround() || ready.get() && strength() < 0.8f && hop == 0) return 0;
			hop++;
			return hop == 1 ? 0.11 : 0.04;
		}

		@Override
		public void tick() {
			if (held == null) return;
			LocalPlayer p = mc().player;
			if (p == null || !held.isAlive() || ++age > 30 || !unseen() && age > 2 && p.onGround()) held = null;
			else if (unseen() && p.onGround()) {
				if (hop < 2 || ready.get() && strength() <= 0.9f) return;
				Entity target = held;
				held = null;
				if (p.isSprinting()) p.setSprinting(false);
				p.connection.send(new ServerboundPlayerCommandPacket(p, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
				if (BACKTRACK.distance(target) <= p.entityInteractionRange()) Hands.strike(target);
			}
			else if (!p.onGround() && p.fallDistance > 0) {
				Entity target = held;
				held = null;
				if (BACKTRACK.distance(target) <= p.entityInteractionRange()) Hands.strike(target);
			}
		}
	}

	static final class WTap extends Flag {
		final Setting.Choice mode = choice("mode", "Mode", "Packet", "Let go of forward");
		int release;

		WTap() {
			super("w_tap", Category.COMBAT, "W-Tap", "Every hit knocks back as if you just started to sprint", false);
		}

		void before() {
			LocalPlayer p = mc().player;
			if (!enabled() || !p.isSprinting()) return;
			if (mode.get().equals("Packet")) {
				p.connection.send(new ServerboundPlayerCommandPacket(p, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
				p.connection.send(new ServerboundPlayerCommandPacket(p, ServerboundPlayerCommandPacket.Action.START_SPRINTING));
			} else release = 2;
		}
	}

	static final class ShieldBreaker extends Flag {
		private int own = -1;

		ShieldBreaker() {
			super("shield_breaker", Category.COMBAT, "Shield Breaker", "Hits with an axe from your hotbar when they block", false);
		}

		void before(Entity target) {
			own = -1;
			if (!enabled() || !(target instanceof LivingEntity l) || !l.isBlocking()) return;
			int axe = Hands.hotbar(s -> s.is(ItemTags.AXES));
			var inv = mc().player.getInventory();
			if (axe < 0 || axe == inv.getSelectedSlot()) return;
			own = inv.getSelectedSlot();
			inv.setSelectedSlot(axe);
		}

		void after() {
			if (own >= 0) mc().player.getInventory().setSelectedSlot(own);
			own = -1;
		}
	}

	/** The server lets a hit through when the enemy was in reach a moment ago; so do you. */
	static final class Backtrack extends Flag {
		private record Past(long at, AABB box) {
		}

		final Setting.Slider time = slider("time", "How far back", 200, 50, 500, 25, " ms");
		final Setting.Toggle show = toggle("show", "Show where they were", true);
		final Targets targets = new Targets(this, true, true, false);
		private final Map<Integer, ArrayDeque<Past>> past = new HashMap<>();

		Backtrack() {
			super("backtrack", Category.COMBAT, "Backtrack", "Hits enemies where they were a moment ago", false);
		}

		@Override
		public void tick() {
			if (mc().level == null) {
				past.clear();
				return;
			}
			long now = System.currentTimeMillis();
			past.keySet().removeIf(id -> mc().level.getEntity(id) == null);
			for (Entity e : mc().level.entitiesForRendering()) {
				if (!targets.is(e) || Targets.distance(e) > 8) {
					past.remove(e.getId());
					continue;
				}
				var l = past.computeIfAbsent(e.getId(), id -> new ArrayDeque<>());
				l.addLast(new Past(now, e.getBoundingBox()));
				while (now - l.getFirst().at > time.get()) l.removeFirst();
			}
		}

		/** The nearest place it was in; past six blocks from where it is now the server says no. */
		private AABB box(Entity e) {
			AABB best = e.getBoundingBox();
			var l = enabled() ? past.get(e.getId()) : null;
			if (l == null || Targets.distance(e) > 5.9) return best;
			Vec3 eye = mc().player.getEyePosition();
			for (Past p : l) if (p.box.distanceToSqr(eye) < best.distanceToSqr(eye)) best = p.box;
			return best;
		}

		double distance(Entity e) {
			return Math.sqrt(box(e).distanceToSqr(mc().player.getEyePosition()));
		}

		Vec3 body(Entity e) {
			return Targets.body(box(e));
		}

		/** Your own click next to them: looks for one that was under your crosshair. */
		void click() {
			LocalPlayer p = mc().player;
			if (!enabled() || p == null || mc().hitResult == null || mc().hitResult.getType() == HitResult.Type.ENTITY) return;
			Vec3 eye = p.getEyePosition(), to = eye.add(p.getLookAngle().scale(Math.min(p.entityInteractionRange(), mc().hitResult.getLocation().distanceTo(eye) + 0.01)));
			for (var l : past.entrySet()) {
				Entity e = mc().level.getEntity(l.getKey());
				if (e == null || Targets.distance(e) > 5.9) continue;
				for (Past at : l.getValue()) {
					var hit = at.box.clip(eye, to);
					if (hit.isEmpty() && !at.box.contains(eye)) continue;
					mc().hitResult = new EntityHitResult(e, hit.orElse(eye));
					return;
				}
			}
		}

		void draw() {
			if (!enabled() || !show.get()) return;
			for (var l : past.values()) {
				if (l.isEmpty() || l.getFirst().box.getCenter().distanceToSqr(l.getLast().box.getCenter()) < 0.01) continue;
				Gizmos.cuboid(l.getFirst().box, GizmoStyle.strokeAndFill(Anim.white(0.7f), 1.5f, Anim.white(0.08f)));
			}
		}
	}

	/** Falling onto a raised shield: the axe takes it down, the mace lands in the same moment. */
	static final class StunSlam extends Flag {
		final Setting.Slider fall = slider("fall", "After falling", 2, 1.5f, 10, 0.5f, " blocks");
		final Setting.Toggle auto = toggle("auto", "Hit by itself", false);
		final Setting.Toggle always = toggle("always", "Mace also without a shield", true);
		final Targets targets = new Targets(this, true, false, false);
		private boolean busy;
		private int own = -1;

		StunSlam() {
			super("stun_slam", Category.COMBAT, "Stun Slam", "Breaks a shield with your axe and smashes with your mace at once", false);
		}

		private boolean falling() {
			LocalPlayer p = mc().player;
			return p.fallDistance >= fall.get() && !p.onGround() && !p.isFallFlying();
		}

		/** True when it took over this hit. */
		boolean before(Entity target) {
			if (busy || !enabled() || !(target instanceof LivingEntity l) || !falling()) return busy;
			int mace = Hands.hotbar(Items.MACE), axe = Hands.hotbar(s -> s.is(ItemTags.AXES));
			if (mace < 0 || l.isBlocking() && axe < 0 || !l.isBlocking() && !always.get()) return false;
			var inv = mc().player.getInventory();
			own = inv.getSelectedSlot();
			if (l.isBlocking()) {
				busy = true;
				inv.setSelectedSlot(axe);
				mc().gameMode.attack(mc().player, target);
				busy = false;
			}
			inv.setSelectedSlot(mace);
			return true;
		}

		void after() {
			if (busy || own < 0) return;
			mc().player.getInventory().setSelectedSlot(own);
			own = -1;
		}

		@Override
		public void tick() {
			if (!auto.get() || !playing() || !falling()) return;
			LivingEntity e = targets.best(mc().player.entityInteractionRange(), false, "Closest");
			if (e == null) return;
			Aim.at(Targets.body(e));
			Hands.strike(e);
		}
	}

	/** The jab goes out together with the swap: the server still goes by the cooldown of what you held before. */
	static final class SpearSwap extends Flag {
		final Setting.Key use = key("use", "Lunge key", 0);
		final Setting.Toggle lunge = toggle("lunge", "Only when it can lunge", true);
		final Setting.Slider back = slider("back", "Swap back after", 1, 1, 20, 1, " ticks");
		private int own = -1, spear, wait;

		SpearSwap() {
			super("spear_swap", Category.COMBAT, "Spear Swap", "One key takes the spear from your hotbar, lunges and swaps back", false);
		}

		private static int level(ItemStack s) {
			for (var e : s.getEnchantments().entrySet()) if (e.getKey().is(Enchantments.LUNGE)) return e.getIntValue();
			return 0;
		}

		/** Minecraft's own conditions for a lunge. */
		private static boolean canLunge(LocalPlayer p) {
			return !p.isInWater() && !p.isPassenger() && !p.isFallFlying() && (p.isCreative() || p.getFoodData().getFoodLevel() > 6);
		}

		/** The spear with the most Lunge, the held one first; -1 if there is none. */
		private int find() {
			var inv = mc().player.getInventory();
			int best = -1, most = lunge.get() ? 0 : -1;
			for (int i = 0; i < 9; i++) {
				int slot = (inv.getSelectedSlot() + i) % 9;
				ItemStack s = inv.getItem(slot);
				if (!s.has(DataComponents.PIERCING_WEAPON) || level(s) <= most) continue;
				best = slot;
				most = level(s);
			}
			return best;
		}

		@Override
		public void pressed(int key) {
			if (key != use.get() || own >= 0 || !playing()) return;
			LocalPlayer p = mc().player;
			if (p.isSpectator() || p.isUsingItem() || p.isHandsBusy() || lunge.get() && !canLunge(p)) return;
			int slot = find();
			if (slot < 0) return;
			var inv = p.getInventory();
			ItemStack s = inv.getItem(slot);
			// The server forgives five ticks; one is kept for the way there.
			if (p.cannotAttackWithItem(s, 4)) return;
			own = inv.getSelectedSlot();
			spear = slot;
			wait = Math.round(back.get());
			inv.setSelectedSlot(slot);
			mc().gameMode.piercingAttack(s.getAttackAnimation(), s.get(DataComponents.PIERCING_WEAPON));
		}

		@Override
		public void tick() {
			if (own >= 0 && wait-- <= 0) onDisable();
		}

		/** Back to what you held, unless you have picked something else since. */
		@Override
		protected void onDisable() {
			if (own >= 0 && mc().player != null && mc().player.getInventory().getSelectedSlot() == spear) mc().player.getInventory().setSelectedSlot(own);
			own = -1;
		}
	}

	/** One jump a tick is all the server takes, and none further than ten blocks. */
	static final class TeleportAura extends Flag {
		final Setting.Slider range = slider("range", "Enemies within", 12, 3, 40, 1, " blocks");
		final Setting.Slider far = slider("far", "Distance to them", 2.5f, 1, 4, 0.25f, " blocks");
		final Setting.Slider rate = slider("rate", "Jumps per second", 10, 1, 20, 1, "");
		final Setting.Toggle full = toggle("full", "Wait for full strength", true);
		final Setting.Toggle back = toggle("back", "Go back afterwards", true);
		final Targets targets = new Targets(this, true, true, false);
		private @Nullable Vec3 start;
		private float wait;

		TeleportAura() {
			super("teleport_aura", Category.COMBAT, "Teleport Aura", "Jumps around enemies many times a second and hits them", false);
		}

		@Override
		protected void onDisable() {
			start = null;
		}

		private boolean go(Vec3 to) {
			LocalPlayer p = mc().player;
			Vec3 way = to.subtract(p.position());
			// The server walks the whole way and sends you back when something is in it.
			if (way.length() > 9 || !mc().level.noCollision(p, p.getBoundingBox().expandTowards(way).deflate(0.01))) return false;
			p.setPos(to);
			p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
			return true;
		}

		@Override
		public void tick() {
			wait--;
			if (!playing() || mc().player.isPassenger()) return;
			LocalPlayer p = mc().player;
			LivingEntity e = targets.best(range.get(), true, "Closest");
			if (e == null) {
				if (start == null || !back.get()) {
					start = null;
					return;
				}
				Vec3 way = start.subtract(p.position());
				if (way.length() < 0.5 || !go(way.length() > 8 ? p.position().add(way.normalize().scale(8)) : start)) start = null;
				return;
			}
			if (start == null) start = p.position();
			if (Targets.distance(e) <= p.entityInteractionRange() && (!full.get() || strength() >= 1)) {
				Aim.at(Targets.body(e));
				Hands.hit(e);
			}
			if (wait > 0) return;
			wait = Math.max(wait, -1) + 20 / rate.get();
			for (int i = 0; i < 16; i++) {
				double a = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
				Vec3 to = e.position().add(Math.cos(a) * far.get(), 0, Math.sin(a) * far.get());
				Vec3 way = to.subtract(p.position());
				if (go(way.length() > 9 ? p.position().add(way.normalize().scale(8)) : to)) return;
			}
		}
	}

	static final Backtrack BACKTRACK = new Backtrack();

	static final class AutoTotem extends Flag {
		final Setting.Slider below = slider("below", "Below this health", 20, 1, 20, 1, " hp");

		AutoTotem() {
			super("auto_totem", Category.COMBAT, "Auto Totem", "Keeps a totem in your off hand", false);
		}

		@Override
		public void tick() {
			if (mc().player == null || !Hands.canClick() || mc().player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;
			if (below.get() < 20 && mc().player.getHealth() > below.get()) return;
			var inv = mc().player.getInventory();
			for (int i = 0; i < 36; i++) {
				if (!inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) continue;
				Hands.click(Hands.menuSlot(i), 40, ContainerInput.SWAP);
				return;
			}
		}
	}

	static final class AutoArmor extends Flag {
		final Setting.Slider delay = slider("delay", "Delay", 3, 0, 20, 1, " ticks");
		final Setting.Toggle elytra = toggle("elytra", "Keep elytra on", true);
		private int wait;

		AutoArmor() {
			super("auto_armor", Category.COMBAT, "Auto Armor", "Puts on the best armor you carry", false);
		}

		private static double worth(ItemStack s, EquipmentSlot slot) {
			if (s.isEmpty()) return 0;
			double[] sum = {0};
			s.forEachModifier(slot, (attribute, modifier) -> {
				if (attribute.is(Attributes.ARMOR)) sum[0] += modifier.amount() * 10;
				else if (attribute.is(Attributes.ARMOR_TOUGHNESS)) sum[0] += modifier.amount() * 4;
				else if (attribute.is(Attributes.KNOCKBACK_RESISTANCE)) sum[0] += modifier.amount();
			});
			for (var e : s.getEnchantments().entrySet()) sum[0] += e.getIntValue() * (e.getKey().getRegisteredName().endsWith("protection") ? 3 : 0.1);
			return sum[0];
		}

		@Override
		public void tick() {
			if (mc().player == null || !Hands.canClick() || wait-- > 0) return;
			LocalPlayer p = mc().player;
			for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
				ItemStack worn = p.getItemBySlot(slot);
				if (elytra.get() && worn.has(DataComponents.GLIDER)) continue;
				int best = -1;
				double most = worth(worn, slot);
				for (int i = 0; i < 36; i++) {
					ItemStack s = p.getInventory().getItem(i);
					var equip = s.get(DataComponents.EQUIPPABLE);
					if (equip == null || equip.slot() != slot || worth(s, slot) <= most) continue;
					best = i;
					most = worth(s, slot);
				}
				if (best < 0) continue;
				int from = Hands.menuSlot(best);
				Hands.click(from, 0, ContainerInput.PICKUP);
				Hands.click(8 - slot.getIndex(), 0, ContainerInput.PICKUP);
				if (!p.containerMenu.getCarried().isEmpty()) Hands.click(from, 0, ContainerInput.PICKUP);
				wait = Math.round(delay.get());
				return;
			}
		}
	}

	static final class AutoPot extends Flag {
		final Setting.Slider below = slider("below", "Below this health", 10, 1, 19, 1, " hp");
		final Setting.Slider delay = slider("delay", "Delay", 10, 1, 40, 1, " ticks");
		private int wait;

		AutoPot() {
			super("auto_pot", Category.COMBAT, "Auto Pot", "Throws healing potions from your hotbar at your feet", false);
		}

		@Override
		public void tick() {
			if (wait-- > 0 || !playing() || mc().player.getHealth() > below.get()) return;
			int slot = Hands.hotbar(s -> {
				var c = s.get(DataComponents.POTION_CONTENTS);
				if (c == null || !s.is(Items.SPLASH_POTION)) return false;
				for (var e : c.getAllEffects()) {
					if (e.is(MobEffects.INSTANT_HEALTH) || e.is(MobEffects.REGENERATION)) return true;
				}
				return false;
			});
			if (slot < 0) return;
			LocalPlayer p = mc().player;
			float own = p.getXRot();
			p.setXRot(90);
			Hands.with(slot, () -> mc().gameMode.useItem(p, InteractionHand.MAIN_HAND));
			p.setXRot(own);
			wait = Math.round(delay.get());
		}
	}

	static final class AutoSoup extends Flag {
		final Setting.Slider below = slider("below", "Below this health", 12, 1, 19, 1, " hp");
		final Setting.Toggle drop = toggle("drop", "Throw empty bowls away", true);
		private int own = -1;

		AutoSoup() {
			super("auto_soup", Category.COMBAT, "Auto Soup", "Eats mushroom stew from your hotbar when you are low", false);
		}

		@Override
		public void tick() {
			if (mc().player == null) {
				own = -1;
				return;
			}
			LocalPlayer p = mc().player;
			var inv = p.getInventory();
			if (own >= 0) {
				if (inv.getSelectedItem().is(Items.MUSHROOM_STEW) && playing()) {
					mc().options.keyUse.setDown(true);
					return;
				}
				if (drop.get() && inv.getSelectedItem().is(Items.BOWL)) mc().gameMode.dropItem(p, false);
				done();
				return;
			}
			if (!playing() || p.getHealth() > below.get()) return;
			int slot = Hands.hotbar(Items.MUSHROOM_STEW);
			if (slot < 0) return;
			own = inv.getSelectedSlot();
			inv.setSelectedSlot(slot);
			mc().options.keyUse.setDown(true);
			mc().gameMode.useItem(p, InteractionHand.MAIN_HAND);
		}

		private void done() {
			mc().options.keyUse.setDown(false);
			mc().player.getInventory().setSelectedSlot(own);
			own = -1;
		}

		@Override
		protected void onDisable() {
			if (own >= 0 && mc().player != null) done();
		}
	}

	/** What an explosion would do to someone. */
	static float blast(Vec3 at, float power, LivingEntity e) {
		double far = e.position().distanceTo(at) / (power * 2);
		if (far >= 1) return 0;
		double hit = (1 - far) * ServerExplosion.getSeenPercent(at, e);
		float damage = (float) ((hit * hit + hit) / 2 * 7 * power * 2 + 1);
		if (e instanceof Player) {
			damage = switch (e.level().getDifficulty()) {
				case PEACEFUL -> 0;
				case EASY -> Math.min(damage / 2 + 1, damage);
				case NORMAL -> damage;
				case HARD -> damage * 1.5f;
			};
		}
		damage = CombatRules.getDamageAfterAbsorb(e, damage, e.level().damageSources().explosion(null, null), e.getArmorValue(), (float) e.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
		int guard = 0;
		for (EquipmentSlot slot : EquipmentSlot.VALUES) {
			if (!slot.isArmor()) continue;
			for (var ench : e.getItemBySlot(slot).getEnchantments().entrySet()) {
				if (ench.getKey().is(Enchantments.PROTECTION)) guard += ench.getIntValue();
				else if (ench.getKey().is(Enchantments.BLAST_PROTECTION)) guard += ench.getIntValue() * 2;
			}
		}
		var resistance = e.getEffect(MobEffects.RESISTANCE);
		if (resistance != null) damage *= Math.max(0, 1 - 0.2f * (resistance.getAmplifier() + 1));
		return CombatRules.getDamageAfterMagicAbsorb(damage, guard);
	}

	static final class CrystalAura extends Flag {
		final Setting.Toggle place = toggle("place", "Place crystals", true);
		final Setting.Toggle explode = toggle("explode", "Blow crystals up", true);
		final Setting.Slider range = slider("range", "Reach", 4.5f, 1, 6, 0.1f, " blocks");
		final Setting.Slider far = slider("far", "Enemies within", 10, 3, 15, 1, " blocks");
		final Setting.Slider delay = slider("delay", "Delay", 2, 0, 20, 1, " ticks");
		final Setting.Choice speed = choice("speed", "Speed", "Step by step", "All at once");
		final Setting.Slider least = slider("least", "Least damage to them", 5, 0, 20, 1, " hp");
		final Setting.Slider most = slider("most", "Most damage to you", 8, 0, 20, 1, " hp");
		final Targets targets = new Targets(this, true, false, false);
		private int wait;

		CrystalAura() {
			super("crystal_aura", Category.COMBAT, "Crystal Aura", "Places end crystals next to enemies and blows them up", false);
		}

		private boolean fine(Vec3 at, LivingEntity enemy) {
			float self = blast(at, 6, mc().player);
			return blast(at, 6, enemy) >= least.get() && self <= most.get() && self < mc().player.getHealth() + mc().player.getAbsorptionAmount();
		}

		@Override
		public void tick() {
			boolean fast = speed.get().equals("All at once");
			if (wait-- > 0 && !fast || !playing()) return;
			LivingEntity enemy = targets.best(far.get(), true, "Closest");
			if (enemy == null) return;
			Vec3 eye = mc().player.getEyePosition();
			if (explode.get()) {
				List<Entity> all = new ArrayList<>();
				mc().level.entitiesForRendering().forEach(all::add);
				for (Entity e : all) {
					if (!(e instanceof EndCrystal) || !e.isAlive() || Targets.distance(e) > range.get() || !fine(e.position(), enemy)) continue;
					Aim.at(Targets.body(e));
					Hands.hit(e);
					wait = Math.round(delay.get());
					if (!fast) return;
					// Makes room for the next one in the same moment.
					Instant.remove(e);
				}
			}
			int slot = place.get() ? Hands.hotbar(Items.END_CRYSTAL) : -1;
			if (slot < 0) return;
			BlockPos best = null;
			float top = 0;
			for (BlockPos b : BlockPos.betweenClosed(enemy.blockPosition().offset(-4, -3, -4), enemy.blockPosition().offset(4, 3, 4))) {
				var s = mc().level.getBlockState(b);
				if (!s.is(Blocks.OBSIDIAN) && !s.is(Blocks.BEDROCK) || Vec3.atCenterOf(b).distanceTo(eye) > range.get() || !mc().level.isEmptyBlock(b.above())) continue;
				if (!mc().level.getEntities(null, new AABB(b.above()).expandTowards(0, 1, 0)).isEmpty()) continue;
				Vec3 at = Vec3.atBottomCenterOf(b.above());
				float d = blast(at, 6, enemy);
				if (d <= top || !fine(at, enemy)) continue;
				top = d;
				best = b.immutable();
			}
			if (best == null) return;
			BlockPos on = best;
			Vec3 at = Vec3.atCenterOf(on).add(0, 0.5, 0);
			Aim.at(at);
			Hands.with(slot, () -> Hands.use(at, on, Direction.UP));
			wait = Math.round(delay.get());
		}
	}

	static final class AnchorAura extends Flag {
		final Setting.Slider range = slider("range", "Reach", 4.5f, 1, 6, 0.1f, " blocks");
		final Setting.Slider delay = slider("delay", "Delay", 3, 0, 20, 1, " ticks");
		final Setting.Choice speed = choice("speed", "Speed", "Step by step", "All at once");
		final Setting.Slider least = slider("least", "Least damage to them", 5, 0, 20, 1, " hp");
		final Setting.Slider most = slider("most", "Most damage to you", 8, 0, 20, 1, " hp");
		final Targets targets = new Targets(this, true, false, false);
		private int wait;

		AnchorAura() {
			super("anchor_aura", Category.COMBAT, "Anchor Aura", "Places, charges and blows up respawn anchors", false);
		}

		@Override
		public void tick() {
			boolean fast = speed.get().equals("All at once");
			// In the Nether anchors only set your spawn.
			if (wait-- > 0 && !fast || !playing() || mc().level.dimension() == Level.NETHER) return;
			LivingEntity enemy = targets.best(range.get() + 3, true, "Closest");
			// Placing, charging and blowing up are three steps.
			for (int i = 0; enemy != null && i < (fast ? 3 : 1); i++) if (!step(enemy)) return;
		}

		/** True when there is something left to do with this anchor. */
		private boolean step(LivingEntity enemy) {
			int glow = Hands.hotbar(Items.GLOWSTONE), anchor = Hands.hotbar(Items.RESPAWN_ANCHOR);
			Vec3 eye = mc().player.getEyePosition();
			BlockPos best = null;
			float top = 0;
			boolean there = false;
			for (BlockPos b : BlockPos.betweenClosed(enemy.blockPosition().offset(-3, -2, -3), enemy.blockPosition().offset(3, 2, 3))) {
				Vec3 at = Vec3.atCenterOf(b);
				if (at.distanceTo(eye) > range.get()) continue;
				boolean is = mc().level.getBlockState(b).is(Blocks.RESPAWN_ANCHOR);
				if (there && !is || !is && (anchor < 0 || !Hands.free(b, Blocks.RESPAWN_ANCHOR.defaultBlockState()) || Hands.replaceable(b.below()))) continue;
				// From just above it: a standing anchor would shield everyone from its own blast.
				float d = blast(at.add(0, 0.55, 0), 5, enemy), self = blast(at.add(0, 0.55, 0), 5, mc().player);
				if (d < least.get() || self > most.get() || self >= mc().player.getHealth() || d <= top && there == is) continue;
				there = is;
				top = d;
				best = b.immutable();
			}
			if (best == null) return false;
			wait = Math.round(delay.get());
			BlockPos at = best;
			Vec3 hit = Vec3.atCenterOf(at).add(0, 0.5, 0);
			Aim.at(hit);
			if (!there) {
				return Hands.place(at, anchor, range.get() + 1, true);
			}
			boolean empty = mc().level.getBlockState(at).getValue(RespawnAnchorBlock.CHARGE) == 0;
			int slot = empty ? glow : Hands.hotbar(s -> !s.is(Items.GLOWSTONE));
			if (slot >= 0) Hands.with(slot, () -> Hands.use(hit, at, Direction.UP));
			return slot >= 0 && empty;
		}
	}

	static final class BowAimbot extends Flag {
		final Setting.Choice aim = choice("aim", "Aim", "Silent", "Visible");
		final Setting.Slider range = slider("range", "Range", 50, 10, 100, 5, " blocks");
		final Setting.Toggle lead = toggle("lead", "Aim ahead of moving targets", true);
		final Targets targets = new Targets(this, true, true, false);

		BowAimbot() {
			super("bow_aimbot", Category.COMBAT, "Bow Aimbot", "Aims bows and crossbows for you", false);
		}

		@Override
		public void tick() {
			if (!playing()) return;
			LocalPlayer p = mc().player;
			float speed;
			if (p.isUsingItem() && p.getUseItem().getItem() instanceof BowItem) speed = 3 * BowItem.getPowerForTime(p.getTicksUsingItem());
			else if (p.getMainHandItem().getItem() instanceof CrossbowItem && CrossbowItem.isCharged(p.getMainHandItem())) speed = 3.15f;
			else return;
			if (speed < 0.5f) return;
			LivingEntity e = targets.best(range.get(), false, "Crosshair");
			if (e == null) return;
			Vec3 at = e.position().add(0, e.getBbHeight() * 0.6, 0);
			if (lead.get()) {
				double time = at.distanceTo(p.getEyePosition()) / speed;
				at = at.add((e.getX() - e.xo) * time, 0, (e.getZ() - e.zo) * time);
			}
			float pitch = pitch(at.subtract(p.getEyePosition().subtract(0, 0.1, 0)), speed), yaw = Aim.rotation(at)[0];
			if (aim.get().equals("Silent")) Aim.to(yaw, pitch);
			else Aim.turn(yaw, pitch);
		}

		/** Tries the flight of an arrow until it ends at the right height. */
		static float pitch(Vec3 d, float speed) {
			double flat = d.horizontalDistance(), low = -80, high = 45;
			for (int i = 0; i < 24; i++) {
				double mid = (low + high) / 2, a = Math.toRadians(mid), vx = Math.cos(a) * speed, vy = Math.sin(a) * speed, x = 0, y = 0;
				for (int t = 0; t < 200 && x < flat; t++) {
					double part = Math.min(1, (flat - x) / vx);
					x += vx;
					y += vy * part;
					vx *= 0.99;
					vy = vy * 0.99 - 0.05;
				}
				if (y < d.y || x < flat) low = mid;
				else high = mid;
			}
			return (float) -low;
		}
	}
}
