package dev.nyxclient.plus;

import static dev.nyxclient.plus.Fight.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import java.util.ArrayDeque;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Movement modules. */
public final class Move {
	public static final Flag STEP = flag("step", "Step", "Walk up full blocks without jumping");
	public static final Setting.Slider STEP_HEIGHT = STEP.slider("height", "Height", 1, 1, 3, 0.5f, " blocks");
	public static final Flag JESUS = flag("jesus", "Jesus", "Walk on water and lava; sneak to dive");
	public static final Flag NO_SLOW = flag("no_slow", "No Slow", "Full speed while eating, drawing a bow or blocking");
	public static final Setting.Toggle NO_SLOW_WEBS = NO_SLOW.toggle("webs", "Also in cobwebs and berry bushes", true);
	public static final Flag HIGH_JUMP = flag("high_jump", "High Jump", "Jump higher");
	public static final Setting.Slider HIGH_JUMP_POWER = HIGH_JUMP.slider("power", "Jump strength", 1.5f, 1.1f, 4, 0.1f, "x");
	public static final Flag LONG_JUMP = flag("long_jump", "Long Jump", "Jump further");
	public static final Setting.Slider LONG_JUMP_SPEED = LONG_JUMP.slider("speed", "Push", 0.8f, 0.3f, 2, 0.1f, "");
	public static final Flag TIMER = flag("timer", "Timer", "Makes your game run faster or slower");
	public static final Setting.Slider TIMER_SPEED = TIMER.slider("speed", "Game speed", 1.5f, 0.1f, 5, 0.1f, "x");
	public static final Flag SAFE_WALK = flag("safe_walk", "Safe Walk", "Never walk off an edge, without sneaking");
	public static final Flag NO_FALL = flag("no_fall", "No Fall", "No damage from falling");
	static final Flag PARKOUR = flag("parkour", "Parkour", "Jumps at the very edge of blocks");
	static final Flag AUTO_WALK = flag("auto_walk", "Auto Walk", "Keeps walking");
	static final Setting.Choice AUTO_WALK_WAY = AUTO_WALK.choice("way", "Direction", "Forward", "Backward", "Left", "Right");
	static final Flag INVENTORY_MOVE = flag("inventory_move", "Inventory Move", "Walk around while a chest or your inventory is open");
	public static final Flag OMNI_SPRINT = flag("omni_sprint", "All-way Sprint", "Sprint sideways and backwards too");
	static final Blink BLINK = new Blink();
	static final Fly FLY = new Fly();

	private Move() {
	}

	private static Flag flag(String id, String name, String about) {
		return new Flag(id, Category.MOVEMENT, name, about, false);
	}

	/** Where your movement keys point, this long; zero when none is pressed. */
	static Vec3 way(double speed) {
		LocalPlayer p = mc().player;
		Vec2 in = p.input.getMoveVector();
		if (in.lengthSquared() < 0.01) return Vec3.ZERO;
		double yaw = Math.toRadians(p.getYRot()), len = in.length();
		double side = in.x / len, ahead = in.y / len;
		return new Vec3((side * Math.cos(yaw) - ahead * Math.sin(yaw)) * speed, 0, (ahead * Math.cos(yaw) + side * Math.sin(yaw)) * speed);
	}

	private static boolean moving() {
		return mc().player.input.getMoveVector().lengthSquared() > 0.01;
	}

	static final class Fly extends Flag {
		final Setting.Choice mode = choice("mode", "Mode", "Direct", "Like creative");
		final Setting.Slider speed = slider("speed", "Speed", 10, 1, 50, 1, " blocks/s");
		final Setting.Slider climb = slider("climb", "Up and down", 8, 1, 30, 1, " blocks/s");
		final Setting.Toggle dip = toggle("dip", "Dip now and then, as servers kick for floating", true);
		private int ticks;

		Fly() {
			super("fly", Category.MOVEMENT, "Fly", "Fly with space and sneak", false);
		}

		@Override
		public void tick() {
			LocalPlayer p = mc().player;
			if (p == null || p.isPassenger()) return;
			ticks++;
			var can = p.getAbilities();
			if (mode.get().equals("Like creative")) {
				can.mayfly = true;
				can.setFlyingSpeed(speed.get() / 10 * 0.05f);
			} else {
				double y = ((p.input.keyPresses.jump() ? 1 : 0) - (p.input.keyPresses.shift() ? 1 : 0)) * climb.get() / 20;
				Vec3 way = way(speed.get() / 20);
				p.setDeltaMovement(way.x, y, way.z);
			}
			if (dip.get() && ticks % 40 == 0 && !p.onGround() && (can.flying || mode.get().equals("Direct"))) p.setDeltaMovement(p.getDeltaMovement().multiply(1, 0, 1).add(0, -0.05, 0));
		}

		@Override
		protected void onDisable() {
			if (mc().player == null) return;
			var can = mc().player.getAbilities();
			mc().gameMode.getPlayerMode().updatePlayerAbilities(can);
			can.setFlyingSpeed(0.05f);
			if (!can.mayfly) can.flying = false;
		}
	}

	static final class Speed extends Flag {
		final Setting.Choice mode = choice("mode", "Mode", "Hopping", "On the ground");
		final Setting.Slider speed = slider("speed", "Speed", 8, 5, 30, 0.5f, " blocks/s");

		Speed() {
			// "speed" is the HUD's speedometer.
			super("run_speed", Category.MOVEMENT, "Speed", "Run faster", false);
		}

		@Override
		public void tick() {
			LocalPlayer p = mc().player;
			if (p == null || !moving() || p.isShiftKeyDown() || p.isInWater() || p.isInLava() || p.onClimbable() || p.isPassenger() || p.getAbilities().flying || p.isFallFlying() || FLY.enabled()) return;
			Vec3 way = way(speed.get() / 20);
			if (mode.get().equals("Hopping")) {
				if (p.onGround()) p.jumpFromGround();
			} else if (!p.onGround()) return;
			p.setDeltaMovement(way.x, p.getDeltaMovement().y, way.z);
		}
	}

	static final class Spider extends Flag {
		final Setting.Slider speed = slider("speed", "Speed", 4, 1, 10, 0.5f, " blocks/s");

		Spider() {
			super("spider", Category.MOVEMENT, "Spider", "Climb up walls", false);
		}

		@Override
		public void tick() {
			LocalPlayer p = mc().player;
			if (p == null || !p.horizontalCollision || !moving()) return;
			p.setDeltaMovement(p.getDeltaMovement().x, speed.get() / 20 + 0.08, p.getDeltaMovement().z);
			p.resetFallDistance();
		}
	}

	static final class ElytraFly extends Flag {
		final Setting.Slider speed = slider("speed", "Speed", 30, 5, 60, 1, " blocks/s");
		final Setting.Slider climb = slider("climb", "Up and down", 10, 1, 30, 1, " blocks/s");

		ElytraFly() {
			super("elytra_fly", Category.MOVEMENT, "Elytra Fly", "Steer an elytra with your keys, no rockets needed", false);
		}

		@Override
		public void tick() {
			LocalPlayer p = mc().player;
			if (p == null || !p.isFallFlying()) return;
			double y = ((p.input.keyPresses.jump() ? 1 : 0) - (p.input.keyPresses.shift() ? 1 : 0)) * climb.get() / 20;
			Vec3 way = way(speed.get() / 20);
			p.setDeltaMovement(way.x, y + 0.02, way.z);
		}
	}

	static final class BoatFly extends Flag {
		final Setting.Slider speed = slider("speed", "Speed", 15, 1, 50, 1, " blocks/s");
		final Setting.Slider climb = slider("climb", "Up and down", 6, 1, 20, 1, " blocks/s");

		BoatFly() {
			super("boat_fly", Category.MOVEMENT, "Boat Fly", "Fly with a boat: space goes up, the sprint key down", false);
		}

		@Override
		public void tick() {
			LocalPlayer p = mc().player;
			if (p == null || p.getControlledVehicle() == null) return;
			var boat = p.getControlledVehicle();
			double y = ((p.input.keyPresses.jump() ? 1 : 0) - (mc().options.keySprint.isDown() ? 1 : 0)) * climb.get() / 20;
			Vec3 way = way(speed.get() / 20);
			boat.setYRot(p.getYRot());
			boat.setDeltaMovement(way.x, y + boat.getGravity(), way.z);
		}
	}

	/** Holds back your movement; others see you stand still until it is let go. */
	static final class Blink extends Flag {
		final Setting.Slider most = slider("most", "Let go after", 5, 1, 20, 1, " s");
		final Setting.Toggle ghost = toggle("ghost", "Show where others see you", true);
		private final ArrayDeque<Packet<?>> held = new ArrayDeque<>();
		private @Nullable AABB from;
		private boolean sending;
		private int ticks;

		Blink() {
			super("blink", Category.MOVEMENT, "Blink", "Others see you stand still, then suddenly somewhere else", false);
		}

		synchronized boolean hold(Packet<?> p) {
			if (!enabled() || sending || mc().player == null || !(p instanceof ServerboundMovePlayerPacket || p instanceof ServerboundClientTickEndPacket)) return false;
			if (from == null) from = mc().player.getBoundingBox();
			held.add(p);
			return true;
		}

		@Override
		public void tick() {
			if (mc().player == null) {
				held.clear();
				from = null;
			} else if (++ticks > most.get() * 20) release();
		}

		@Override
		protected void onDisable() {
			release();
		}

		private synchronized void release() {
			ticks = 0;
			from = null;
			sending = true;
			var c = mc().getConnection();
			while (!held.isEmpty()) {
				Packet<?> p = held.poll();
				if (c != null) c.send(p);
			}
			sending = false;
		}

		void draw() {
			if (from != null && ghost.get()) Gizmos.cuboid(from, GizmoStyle.strokeAndFill(Anim.white(0.8f), 1.5f, Anim.white(0.12f)));
		}
	}

	// ---- called from the mixins ----

	public static boolean hold(Packet<?> p) {
		return BLINK.hold(p);
	}

	/** The server counts the fall from what you say: never more than a short drop since the last time on the ground. */
	public static boolean landed(LocalPlayer p) {
		return NO_FALL.enabled() && p.fallDistance > 2 && !p.isFallFlying();
	}

	public static void jumped(LocalPlayer p) {
		if (!LONG_JUMP.enabled()) return;
		Vec3 way = way(LONG_JUMP_SPEED.get());
		if (way != Vec3.ZERO) p.setDeltaMovement(way.x, p.getDeltaMovement().y, way.z);
	}

	public static boolean staysOnEdge(LocalPlayer p) {
		return SAFE_WALK.enabled() || Help.SCAFFOLD.enabled();
	}

	private static boolean down(KeyMapping key) {
		var bound = KeyMappingHelper.getBoundKeyOf(key);
		return bound.getType() == InputConstants.Type.KEYBOARD && bound.getValue() != 0 && InputConstants.isKeyDown(bound.getValue());
	}

	/** Your movement keys, after everything that presses some for you. */
	public static Input keys(Input in) {
		LocalPlayer p = mc().player;
		if (p == null) return in;
		boolean ahead = in.forward(), back = in.backward(), left = in.left(), right = in.right(), jump = in.jump(), shift = in.shift(), sprint = in.sprint();
		var screen = mc().gui.screen();
		if (INVENTORY_MOVE.enabled() && screen instanceof AbstractContainerScreen<?> && !(screen.getFocused() instanceof EditBox)) {
			var o = mc().options;
			ahead = down(o.keyUp);
			back = down(o.keyDown);
			left = down(o.keyLeft);
			right = down(o.keyRight);
			jump = down(o.keyJump);
			sprint = down(o.keySprint);
		}
		if (AUTO_WALK.enabled()) {
			switch (AUTO_WALK_WAY.get()) {
				case "Forward" -> ahead = true;
				case "Backward" -> back = true;
				case "Left" -> left = true;
				default -> right = true;
			}
		}
		if (Plus.releaseForward()) ahead = false;
		if (PARKOUR.enabled() && p.onGround() && !shift && (ahead || back || left || right)) {
			Vec3 d = p.getDeltaMovement();
			if (d.horizontalDistanceSqr() > 0.001 && mc().level.noCollision(p, p.getBoundingBox().move(d.x, -0.6, d.z))) jump = true;
		}
		if (See.FREECAM.enabled()) {
			See.FREECAM.keys(in);
			return Input.EMPTY;
		}
		return new Input(ahead, back, left, right, jump, shift, sprint);
	}

	static void tick() {
		LocalPlayer p = mc().player;
		if (p == null) return;
		if (OMNI_SPRINT.enabled() && moving() && !p.isShiftKeyDown() && !p.horizontalCollision && p.getFoodData().getFoodLevel() > 6 && !p.isUsingItem()) p.setSprinting(true);
		if (JESUS.enabled() && !p.isShiftKeyDown() && (p.isInWater() || p.isInLava()) && !p.isPassenger()) {
			p.setDeltaMovement(p.getDeltaMovement().x, Mth.clamp(p.getDeltaMovement().y + 0.1, 0, 0.15), p.getDeltaMovement().z);
		}
	}
}
