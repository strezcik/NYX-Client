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

	static final Fight.StunSlam STUN_SLAM = new Fight.StunSlam();
	static final Fight.KillAura KILL_AURA = new Fight.KillAura();
	public static final Flag NO_COOLDOWN = new Flag("no_cooldown", Category.COMBAT, "No Cooldown", "Hits without the pause on your side; the server still decides the damage", false);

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

	public static final Sus SUS = new Sus();

	/** Derp first: whatever really needs to look somewhere has the last word. */
	public static final List<Module> ALL = List.of(new Help.Derp(),
		KILL_AURA, new Fight.TeleportAura(), new Fight.TriggerBot(), new Fight.AutoClicker(), AIM_ASSIST, REACH, VELOCITY, CRITICALS, Fight.BACKTRACK, NO_COOLDOWN, W_TAP, SHIELD_BREAKER, STUN_SLAM, new Fight.SpearSwap(), BIG_BOXES,
		new Help.Surround(), new Help.HoleFill(), new Help.AutoTrap(), new Fight.AutoTotem(), new Fight.AutoArmor(), new Fight.AutoPot(), new Fight.AutoSoup(), new Fight.CrystalAura(), new Fight.AnchorAura(), new Fight.BowAimbot(),
		Move.FLY, new Move.Speed(), Move.STEP, new Move.Spider(), Move.JESUS, Move.NO_FALL, Move.NO_SLOW, Move.LONG_JUMP, Move.HIGH_JUMP, new Move.ElytraFly(), new Move.BoatFly(), Move.BLINK, Move.TIMER,
		Move.SAFE_WALK, Move.PARKOUR, Move.AUTO_WALK, Move.OMNI_SPRINT, Move.INVENTORY_MOVE,
		See.ESP, See.CHAMS, See.VALUABLES, See.STORAGE, See.SEARCH, See.LIGHT, See.XRAY, See.NAMES, See.FREECAM, See.NO_RENDER, See.CRUMBS, See.LOGOUTS, See.NEW_CHUNKS, SUS, Find.LOCATOR, Find.NOISES, Find.HIDDEN, Find.ENTITIES,
		Help.SCAFFOLD, Help.FAST_BREAK, new Help.FastPlace(), Help.AUTO_TOOL, new Help.AutoMine(), Help.PACKET_MINE, Build.AREA_MINER, Build.BUILDER,
		new Scan(), new Help.AutoRespawn(), new Help.AntiAfk(), new Help.FakePlayer());

	static {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			Move.tick();
			See.tick();
			if (NO_COOLDOWN.enabled()) mc.missTime = 0;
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

	/** Before the server's change is in the world. */
	public static void changing(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState now) {
		SUS.changing(pos, now);
		Find.HIDDEN.changing(pos, now);
		Find.ENTITIES.changing(pos, now);
	}

	public static void frame() {
		AIM_ASSIST.frame();
	}

	public static void beforeHit(Entity target) {
		if (STUN_SLAM.before(target)) return;
		SHIELD_BREAKER.before(target);
		if (!CRITICALS.enabled()) W_TAP.before();
	}

	public static void afterHit() {
		SHIELD_BREAKER.after();
		STUN_SLAM.after();
	}

	/** Your own click on someone; true when it waits for a critical moment. */
	public static boolean holdClick() {
		if (Build.clicked()) {
			// Or holding the button would start to break it.
			Minecraft.getInstance().missTime = 10;
			return true;
		}
		Fight.BACKTRACK.click();
		return CRITICALS.enabled() && Minecraft.getInstance().hitResult instanceof EntityHitResult hit && CRITICALS.hold(hit.getEntity());
	}

	/** Attack strength as the rest of the game sees it. */
	public static boolean ready() {
		return NO_COOLDOWN.enabled() && !Fight.real;
	}

	public static float extraBox(Entity e) {
		return BIG_BOXES.enabled() && BIG_BOXES_FOR.is(e) ? BIG_BOXES_BY.get() : 0;
	}

	/** True once when forward should be let go for a moment. */
	public static boolean releaseForward() {
		return W_TAP.release > 0 && W_TAP.release-- > 0;
	}
}
