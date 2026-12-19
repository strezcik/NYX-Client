package dev.nyxclient.plus;

import static dev.nyxclient.plus.Fight.mc;
import static dev.nyxclient.plus.Fight.playing;

import com.mojang.authlib.GameProfile;
import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Building, mining and everyday modules. */
public final class Help {
	static final Scaffold SCAFFOLD = new Scaffold();
	public static final Flag FAST_BREAK = new Flag("fast_break", Category.WORLD, "Fast Break", "Break blocks faster", false);
	public static final Setting.Slider FAST_BREAK_SPEED = FAST_BREAK.slider("speed", "Speed", 1.3f, 1, 1.4f, 0.05f, "x");
	public static final Setting.Toggle FAST_BREAK_PAUSE = FAST_BREAK.toggle("pause", "No pause between blocks", true);
	static final AutoTool AUTO_TOOL = new AutoTool();
	static final PacketMine PACKET_MINE = new PacketMine();

	private Help() {
	}

	static final class Scaffold extends Flag {
		final Setting.Toggle tower = toggle("tower", "Go up while you hold jump", true);
		final Setting.Toggle look = toggle("look", "Look at the block (others see it)", true);
		final Setting.Slider delay = slider("delay", "Delay", 0, 0, 10, 1, " ticks");
		private int wait;

		Scaffold() {
			super("scaffold", Category.WORLD, "Scaffold", "Builds a bridge under your feet", false);
		}

		static boolean fits(ItemStack s) {
			if (!(s.getItem() instanceof BlockItem item)) return false;
			Block b = item.getBlock();
			return !(b instanceof FallingBlock) && !(b instanceof EntityBlock) && b.defaultBlockState().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		}

		@Override
		public void tick() {
			if (wait-- > 0 || !playing() || mc().player.isPassenger()) return;
			LocalPlayer p = mc().player;
			int slot = Hands.hotbar(Scaffold::fits);
			if (slot < 0) return;
			Vec3 d = p.getDeltaMovement();
			boolean up = tower.get() && p.input.keyPresses.jump() && Move.way(1) == Vec3.ZERO;
			if (up && p.onGround()) p.jumpFromGround();
			BlockPos under = BlockPos.containing(p.getX(), p.getY() - (p.onGround() ? 0.5 : 1), p.getZ()), next = BlockPos.containing(p.getX() + d.x * 2, under.getY(), p.getZ() + d.z * 2);
			if (build(under, slot) || build(next, slot)) wait = Math.round(delay.get());
		}

		private boolean build(BlockPos pos, int slot) {
			if (!Hands.replaceable(pos)) return false;
			double reach = mc().player.blockInteractionRange();
			if (Hands.place(pos, slot, reach, look.get())) return true;
			// Diagonally there is nothing to build against, so one to the side first.
			for (Direction side : Direction.Plane.HORIZONTAL) {
				if (Hands.place(pos.relative(side), slot, reach, look.get())) return true;
			}
			return false;
		}
	}

	static final class FastPlace extends Flag {
		final Setting.Slider delay = slider("delay", "Delay", 0, 0, 3, 1, " ticks");

		FastPlace() {
			super("fast_place", Category.WORLD, "Fast Place", "Place blocks faster while you hold the button", false);
		}

		@Override
		public void tick() {
			int most = Math.round(delay.get());
			if (Plus.access().nyx$useDelay() > most) Plus.access().nyx$useDelay(most);
		}
	}

	static final class AutoTool extends Flag {
		final Setting.Toggle back = toggle("back", "Go back to what you held", true);
		final Setting.Toggle save = toggle("save", "Spare tools that are about to break", true);
		private int own = -1;

		AutoTool() {
			super("auto_tool", Category.WORLD, "Auto Tool", "Takes the best tool for the block you break", false);
		}

		/** Hotbar slot that breaks it fastest; the held one wins a tie. */
		static int best(BlockState s, boolean save) {
			var inv = mc().player.getInventory();
			int best = inv.getSelectedSlot();
			float most = speed(inv.getItem(best), s);
			for (int i = 0; i < 9; i++) {
				ItemStack item = inv.getItem(i);
				if (save && item.isDamageableItem() && item.getMaxDamage() - item.getDamageValue() < 10) continue;
				if (speed(item, s) <= most) continue;
				most = speed(item, s);
				best = i;
			}
			return best;
		}

		private static float speed(ItemStack item, BlockState s) {
			float v = item.getDestroySpeed(s);
			if (v > 1) {
				for (var e : item.getEnchantments().entrySet()) if (e.getKey().is(Enchantments.EFFICIENCY)) v += e.getIntValue() * e.getIntValue() + 1;
			}
			return !s.requiresCorrectToolForDrops() || item.isCorrectToolForDrops(s) ? v * 10 : v;
		}

		void take(BlockPos pos) {
			if (!enabled() || mc().player.getAbilities().instabuild) return;
			var inv = mc().player.getInventory();
			int best = best(mc().level.getBlockState(pos), save.get());
			if (best == inv.getSelectedSlot()) return;
			if (own < 0) own = inv.getSelectedSlot();
			inv.setSelectedSlot(best);
		}

		@Override
		public void tick() {
			if (mc().player == null || own < 0 || mc().options.keyAttack.isDown()) return;
			if (back.get()) mc().player.getInventory().setSelectedSlot(own);
			own = -1;
		}
	}

	static final class AutoMine extends Flag {
		AutoMine() {
			super("auto_mine", Category.WORLD, "Auto Mine", "Holds the attack button for you", false);
		}

		@Override
		public void tick() {
			if (playing()) mc().options.keyAttack.setDown(true);
		}

		@Override
		protected void onDisable() {
			mc().options.keyAttack.setDown(false);
		}
	}

	/** Starts a block and finishes it later, while you do something else. */
	static final class PacketMine extends Flag {
		private @Nullable BlockPos pos;
		private Direction face = Direction.UP;
		private float done;

		PacketMine() {
			super("packet_mine", Category.WORLD, "Packet Mine", "Click a block once; it breaks while you do other things", false);
		}

		/** True when it took over the click. */
		boolean start(BlockPos at, Direction side) {
			if (!enabled() || mc().player.getAbilities().instabuild || mc().level.getBlockState(at).getDestroySpeed(mc().level, at) < 0) return false;
			if (at.equals(pos)) return true;
			LocalPlayer p = mc().player;
			if (pos != null) p.connection.send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK, pos, face));
			pos = at.immutable();
			face = side;
			done = 0;
			p.connection.send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, pos, face));
			Hands.swing();
			return true;
		}

		@Override
		public void tick() {
			if (pos == null) return;
			LocalPlayer p = mc().player;
			if (p == null || mc().level.getBlockState(pos).isAir() || Vec3.atCenterOf(pos).distanceTo(p.getEyePosition()) > p.blockInteractionRange() + 1) {
				pos = null;
				return;
			}
			BlockState s = mc().level.getBlockState(pos);
			Hands.with(AutoTool.best(s, false), () -> {
				done += s.getDestroyProgress(p, mc().level, pos);
				// Again and again from then on, should the server be behind.
				if (done < 1 || Math.round((done - 1) * 100) % 5 != 0 && done < 1.1f) return;
				Plus.hands().nyx$sendSlot();
				p.connection.send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK, pos, face));
			});
		}

		@Override
		protected void onDisable() {
			if (pos != null && mc().player != null) mc().player.connection.send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK, pos, face));
			pos = null;
		}

		void draw() {
			if (pos == null) return;
			double size = 0.5 * Mth.clamp(done, 0.05, 1);
			Gizmos.cuboid(new AABB(pos).inflate(0.002), GizmoStyle.stroke(Anim.white(0.5f), 1.5f));
			Gizmos.cuboid(AABB.ofSize(Vec3.atCenterOf(pos), size * 2 + 0.004, size * 2 + 0.004, size * 2 + 0.004), GizmoStyle.fill(Anim.white(0.25f))).setAlwaysOnTop();
		}
	}

	/** Blocks that stand an explosion. */
	private static int strong() {
		return Hands.hotbar(s -> s.is(Items.OBSIDIAN) || s.is(Items.CRYING_OBSIDIAN) || s.is(Items.NETHERITE_BLOCK));
	}

	private static boolean solid(BlockPos p) {
		BlockState s = mc().level.getBlockState(p);
		return s.is(Blocks.OBSIDIAN) || s.is(Blocks.BEDROCK) || s.is(Blocks.CRYING_OBSIDIAN) || s.is(Blocks.NETHERITE_BLOCK);
	}

	/** Places as many of these as allowed; returns how many went down. */
	private static int build(Iterable<BlockPos> spots, int most) {
		int slot = strong(), n = 0;
		if (slot < 0) return 0;
		for (BlockPos b : spots) {
			if (n < most && Hands.place(b, slot, mc().player.blockInteractionRange(), true)) n++;
		}
		return n;
	}

	static final class Surround extends Flag {
		final Setting.Slider each = slider("each", "Blocks per tick", 2, 1, 4, 1, "");
		final Setting.Toggle stop = toggle("stop", "Off when you jump", true);

		Surround() {
			super("surround", Category.COMBAT, "Surround", "Puts obsidian around your feet", false);
		}

		@Override
		public void tick() {
			if (!playing()) return;
			LocalPlayer p = mc().player;
			if (!p.onGround()) {
				if (stop.get()) setEnabled(false);
				return;
			}
			BlockPos feet = BlockPos.containing(p.getX(), p.getY() + 0.2, p.getZ());
			var spots = new java.util.ArrayList<BlockPos>();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				// Something to stand on first, if there is a gap.
				if (Hands.replaceable(feet.relative(d).below())) spots.add(feet.relative(d).below());
				spots.add(feet.relative(d));
			}
			build(spots, Math.round(each.get()));
		}
	}

	static final class HoleFill extends Flag {
		final Setting.Slider range = slider("range", "Around the enemy", 3, 1, 6, 1, " blocks");
		final Setting.Slider each = slider("each", "Blocks per tick", 1, 1, 4, 1, "");
		final Targets targets = new Targets(this, true, false, false);

		HoleFill() {
			super("hole_fill", Category.COMBAT, "Hole Fill", "Closes safe holes near enemies", false);
		}

		@Override
		public void tick() {
			LivingEntity e = playing() ? targets.best(10, true, "Closest") : null;
			if (e == null) return;
			int r = Math.round(range.get());
			var spots = new java.util.ArrayList<BlockPos>();
			for (BlockPos b : BlockPos.betweenClosed(e.blockPosition().offset(-r, -2, -r), e.blockPosition().offset(r, 1, r))) {
				if (!Hands.replaceable(b) || !Hands.replaceable(b.above()) || !solid(b.below()) || b.equals(mc().player.blockPosition())) continue;
				boolean hole = true;
				for (Direction d : Direction.Plane.HORIZONTAL) hole &= solid(b.relative(d));
				if (hole) spots.add(b.immutable());
			}
			build(spots, Math.round(each.get()));
		}
	}

	static final class AutoTrap extends Flag {
		final Setting.Slider each = slider("each", "Blocks per tick", 2, 1, 4, 1, "");
		final Targets targets = new Targets(this, true, false, false);

		AutoTrap() {
			super("auto_trap", Category.COMBAT, "Auto Trap", "Builds obsidian around an enemy", false);
		}

		@Override
		public void tick() {
			LivingEntity e = playing() ? targets.best(mc().player.blockInteractionRange(), true, "Closest") : null;
			if (e == null) return;
			BlockPos feet = e.blockPosition();
			var spots = new java.util.ArrayList<BlockPos>();
			for (int y = 0; y < 2; y++) {
				for (Direction d : Direction.Plane.HORIZONTAL) spots.add(feet.relative(d).above(y));
			}
			if (Hands.replaceable(feet.above(2))) {
				// The lid needs a wall that goes as high.
				boolean held = false;
				for (Direction d : Direction.Plane.HORIZONTAL) held |= !Hands.replaceable(feet.relative(d).above(2));
				if (!held) spots.add(feet.relative(mc().player.getDirection().getOpposite()).above(2));
				spots.add(feet.above(2));
			}
			build(spots, Math.round(each.get()));
		}
	}

	static final class AutoReconnect extends Flag {
		final Setting.Slider delay = slider("delay", "Wait", 5, 1, 60, 1, " s");
		private @Nullable ServerData last;
		private @Nullable Button button;
		private int left;

		AutoReconnect() {
			super("auto_reconnect", Category.PLAYER, "Auto Reconnect", "Joins the server again after you were disconnected", false);
			ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
				button = null;
				if (!enabled() || last == null || !(screen instanceof DisconnectedScreen)) return;
				if (left <= 0) left = Math.round(delay.get() * 20);
				button = Button.builder(text(), b -> join()).bounds(w / 2 - 100, h - 34, 200, 20).build();
				Screens.getWidgets(screen).add(button);
			});
		}

		private Component text() {
			return Component.literal("Reconnecting in " + Mth.ceil(left / 20f) + " s");
		}

		private void join() {
			ServerData to = last;
			left = 0;
			ConnectScreen.startConnecting(new TitleScreen(), mc(), ServerAddress.parseString(to.ip), to, false, null);
		}

		@Override
		public void tick() {
			if (mc().player != null && mc().getCurrentServer() != null) last = mc().getCurrentServer();
			if (!(mc().gui.screen() instanceof DisconnectedScreen) || button == null) {
				left = 0;
				return;
			}
			if (--left <= 0) join();
			else button.setMessage(text());
		}
	}

	static final class AutoRespawn extends Flag {
		final Setting.Slider delay = slider("delay", "Wait", 0.5f, 0, 10, 0.5f, " s");
		private int dead;

		AutoRespawn() {
			super("auto_respawn", Category.PLAYER, "Auto Respawn", "Respawns without asking", false);
		}

		@Override
		public void tick() {
			if (mc().player == null || !(mc().gui.screen() instanceof DeathScreen)) dead = 0;
			else if (++dead > delay.get() * 20) {
				dead = 0;
				mc().player.respawn();
				mc().gui.setScreen(null);
			}
		}
	}

	static final class AntiAfk extends Flag {
		final Setting.Slider every = slider("every", "Every", 20, 5, 120, 5, " s");
		final Setting.Toggle jump = toggle("jump", "Jump", true);
		final Setting.Toggle turn = toggle("turn", "Look around", true);
		private int ticks;

		AntiAfk() {
			super("anti_afk", Category.PLAYER, "Anti AFK", "Moves a little so you are not kicked for being away", false);
		}

		@Override
		public void tick() {
			if (mc().player == null || ++ticks < every.get() * 20) return;
			ticks = 0;
			if (jump.get() && mc().player.onGround()) mc().player.jumpFromGround();
			if (turn.get()) mc().player.turn(ThreadLocalRandom.current().nextInt(-300, 300), 0);
		}
	}

	static final class Derp extends Flag {
		final Setting.Choice mode = choice("mode", "Mode", "Spin", "Random", "Upside down");
		final Setting.Slider speed = slider("speed", "Spin speed", 30, 5, 90, 5, "°");
		private float yaw;

		Derp() {
			super("derp", Category.PLAYER, "Derp", "Others see your head go crazy", false);
		}

		@Override
		public void tick() {
			if (mc().player == null || mc().player.isUsingItem()) return;
			var r = ThreadLocalRandom.current();
			switch (mode.get()) {
				case "Spin" -> Aim.to(yaw += speed.get(), mc().player.getXRot());
				case "Random" -> Aim.to(r.nextFloat() * 360, r.nextFloat() * 180 - 90);
				default -> Aim.to(mc().player.getYRot() + 180, 90);
			}
		}
	}

	static final class FakePlayer extends Flag {
		private static final int ID = -770077;
		private @Nullable Entity fake;

		FakePlayer() {
			super("fake_player", Category.PLAYER, "Fake Player", "A copy of you that only you see, to try things on", false);
		}

		/** Your skin, but an id of its own. */
		private static final class Copy extends RemotePlayer {
			private final @Nullable PlayerInfo info;

			Copy(ClientLevel level, GameProfile profile, @Nullable PlayerInfo info) {
				super(level, profile);
				this.info = info;
			}

			@Override
			protected @Nullable PlayerInfo getPlayerInfo() {
				return info;
			}
		}

		@Override
		public void tick() {
			LocalPlayer p = mc().player;
			if (p == null || fake != null && fake.level() != mc().level) fake = null;
			if (p == null || fake != null) return;
			Copy c = new Copy(mc().level, p.getGameProfile(), p.connection.getPlayerInfo(p.getUUID()));
			c.setId(ID);
			c.setUUID(UUID.randomUUID());
			c.snapTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot());
			c.setYHeadRot(p.getYHeadRot());
			c.setYBodyRot(p.yBodyRot);
			for (EquipmentSlot slot : EquipmentSlot.VALUES) c.setItemSlot(slot, p.getItemBySlot(slot).copy());
			mc().level.addEntity(c);
			fake = c;
		}

		@Override
		protected void onDisable() {
			if (fake != null && mc().level == fake.level()) mc().level.removeEntity(ID, Entity.RemovalReason.DISCARDED);
			fake = null;
		}
	}

	static void draw() {
		PACKET_MINE.draw();
	}

	// ---- called from the mixins ----

	/** Before a block is started; true when it is taken care of. */
	public static boolean startBlock(BlockPos pos, Direction face) {
		if (PACKET_MINE.start(pos, face)) return true;
		AUTO_TOOL.take(pos);
		return false;
	}

	public static void keepTool() {
		if (mc().hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) AUTO_TOOL.take(hit.getBlockPos());
	}
}
