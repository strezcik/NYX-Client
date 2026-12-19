package dev.nyxclient.plus;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Module;
import dev.nyxclient.module.Setting;
import dev.nyxclient.plus.mixin.GameModeAccess;
import dev.nyxclient.plus.mixin.MinecraftAccess;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;

/** Everything Nyx+ has on top of Nyx; found by Modules through its name. */
public final class Plus {
	static final Fight.AimAssist AIM_ASSIST = new Fight.AimAssist();
	static final Fight.Criticals CRITICALS = new Fight.Criticals();
	static final Fight.WTap W_TAP = new Fight.WTap();
	static final Fight.ShieldBreaker SHIELD_BREAKER = new Fight.ShieldBreaker();

	public static final Flag REACH = new Flag("reach", Category.COMBAT, "Reach", "Hit and build from further away", false);
	public static final Setting.Slider REACH_HIT = REACH.slider("hit", "Hitting", 3.5f, 3, 6, 0.1f, " blocks");
	public static final Setting.Slider REACH_BUILD = REACH.slider("build", "Building and mining", 5, 4.5f, 6, 0.1f, " blocks");
	public static final Flag VELOCITY = new Flag("velocity", Category.COMBAT, "Velocity", "You take less knockback", false);
	public static final Setting.Slider VELOCITY_SIDE = VELOCITY.slider("side", "Sideways", 0, 0, 100, 5, "%");
	public static final Setting.Slider VELOCITY_UP = VELOCITY.slider("up", "Upwards", 0, 0, 100, 5, "%");
	public static final Setting.Toggle VELOCITY_BLASTS = VELOCITY.toggle("blasts", "Also explosions", true);
	public static final Flag BIG_BOXES = new Flag("big_hitboxes", Category.COMBAT, "Bigger Hitboxes", "Makes others easier to hit", false);
	public static final Setting.Slider BIG_BOXES_BY = BIG_BOXES.slider("by", "Bigger by", 0.2f, 0.05f, 1, 0.05f, " blocks");
	static final Targets BIG_BOXES_FOR = new Targets(BIG_BOXES, true, true, false);

	/** Derp first: whatever really needs to look somewhere has the last word. */
	public static final List<Module> ALL = List.of(new Help.Derp(),
		new Fight.KillAura(), new Fight.TriggerBot(), new Fight.AutoClicker(), AIM_ASSIST, REACH, VELOCITY, CRITICALS, W_TAP, SHIELD_BREAKER, BIG_BOXES,
		new Help.Surround(), new Help.HoleFill(), new Help.AutoTrap(), new Fight.AutoTotem(), new Fight.AutoArmor(), new Fight.AutoPot(), new Fight.AutoSoup(), new Fight.CrystalAura(), new Fight.AnchorAura(), new Fight.BowAimbot(),
		Move.FLY, new Move.Speed(), Move.STEP, new Move.Spider(), Move.JESUS, Move.NO_FALL, Move.NO_SLOW, Move.LONG_JUMP, Move.HIGH_JUMP, new Move.ElytraFly(), new Move.BoatFly(), Move.BLINK, Move.TIMER,
		Move.SAFE_WALK, Move.PARKOUR, Move.AUTO_WALK, Move.OMNI_SPRINT, Move.INVENTORY_MOVE,
		See.ESP, See.TRACERS, See.CHAMS, See.STORAGE, See.SEARCH, See.LIGHT, See.XRAY, See.NAMES, See.FREECAM, See.NO_RENDER, See.CRUMBS, See.LOGOUTS, See.NEW_CHUNKS,
		Help.SCAFFOLD, Help.FAST_BREAK, new Help.FastPlace(), Help.AUTO_TOOL, new Help.AutoMine(), Help.PACKET_MINE,
		new Scan(), new Help.AutoReconnect(), new Help.AutoRespawn(), new Help.AntiAfk(), new Help.FakePlayer());

	static {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			Move.tick();
			See.tick();
		});
	}

	private Plus() {
	}

	static GameModeAccess hands() {
		return (GameModeAccess) Minecraft.getInstance().gameMode;
	}

	static MinecraftAccess access() {
		return (MinecraftAccess) Minecraft.getInstance();
	}

	// ---- called from the mixins ----

	public static void frame() {
		AIM_ASSIST.frame();
	}

	public static void beforeHit(Entity target) {
		SHIELD_BREAKER.before(target);
		if (!CRITICALS.enabled()) W_TAP.before();
	}

	public static void afterHit() {
		SHIELD_BREAKER.after();
	}

	/** Your own click on someone; true when it waits for a critical moment. */
	public static boolean holdClick() {
		return CRITICALS.enabled() && Minecraft.getInstance().hitResult instanceof EntityHitResult hit && CRITICALS.hold(hit.getEntity());
	}

	public static float extraBox(Entity e) {
		return BIG_BOXES.enabled() && BIG_BOXES_FOR.is(e) ? BIG_BOXES_BY.get() : 0;
	}

	/** True once when forward should be let go for a moment. */
	public static boolean releaseForward() {
		return W_TAP.release > 0 && W_TAP.release-- > 0;
	}
}
