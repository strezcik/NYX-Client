package dev.nyxclient.plus;

import dev.nyxclient.ui.Lang;
import static dev.nyxclient.plus.Fight.mc;
import static dev.nyxclient.plus.Fight.playing;

import dev.nyxclient.module.Category;
import dev.nyxclient.module.Flag;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Bots that work on their own: digging out an area and building from a file. */
final class Build {
	static final AreaMiner AREA_MINER = new AreaMiner();
	static final Builder BUILDER = new Builder();

	private Build() {
	}

	private static void say(String text) {
		mc().gui.hud.getChat().addClientSystemMessage(Component.literal(Lang.tr(text)));
	}

	/** A left click while one of them asks for a place; true when it was meant for them. */
	static boolean clicked() {
		if (!(mc().hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
		return AREA_MINER.click(hit.getBlockPos()) || BUILDER.click(hit);
	}

	static void draw() {
		AREA_MINER.draw();
		BUILDER.draw();
	}

	/** Walks in a straight line and jumps when something is in the way; flies when you do. */
	private static final class Walk {
		private static boolean on;

		static void to(Vec3 goal) {
			LocalPlayer p = mc().player;
			Vec3 way = goal.subtract(p.position());
			on = true;
			if (p.getAbilities().flying) {
				p.setDeltaMovement(way.length() < 0.4 ? way : way.normalize().scale(0.4));
				return;
			}
			Aim.turn((float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, p.getXRot());
			mc().options.keyUp.setDown(way.horizontalDistance() > 0.2);
			mc().options.keyJump.setDown(p.horizontalCollision && p.onGround() || p.isInWater());
		}

		static void stop() {
			if (!on) return;
			on = false;
			mc().options.keyUp.setDown(false);
			mc().options.keyJump.setDown(false);
		}
	}

	static final class AreaMiner extends Flag {
		final Setting.Choice tool = choice("tool", "Your tool breaks", "1 block", "3 x 3", "5 x 5");
		final Setting.Toggle best = toggle("best", "Take the best tool", false);
		final Setting.Toggle lava = toggle("lava", "Leave blocks next to lava", true);
		final Setting.Toggle full = toggle("full", "Stop when the inventory is full", true);
		final Setting.Toggle worn = toggle("worn", "Stop before the tool breaks", true);
		private @Nullable BlockPos first, target;
		private @Nullable AABB area;
		private int layer, tries;
		private final Set<BlockPos> skipped = new HashSet<>();

		AreaMiner() {
			super("area_miner", Category.WORLD, "Area Miner", "Click two corners and it digs out everything between them", false);
		}

		@Override
		protected void onEnable() {
			first = target = null;
			area = null;
			skipped.clear();
			if (mc().player != null) say("Click the first corner");
		}

		@Override
		protected void onDisable() {
			Walk.stop();
			if (mc().gameMode != null) mc().gameMode.stopDestroyBlock();
		}

		boolean click(BlockPos at) {
			if (!enabled() || area != null) return false;
			if (first == null) {
				first = at.immutable();
				say("Click the opposite corner");
				return true;
			}
			area = AABB.encapsulatingFullBlocks(first, at);
			layer = (int) area.maxY - 1;
			return true;
		}

		private void done(String why) {
			say(why);
			setEnabled(false);
		}

		private boolean worth(BlockPos b) {
			BlockState s = mc().level.getBlockState(b);
			if (s.isAir() || !s.getFluidState().isEmpty() && s.getDestroySpeed(mc().level, b) >= 100 || s.getDestroySpeed(mc().level, b) < 0 || skipped.contains(b)) return false;
			if (lava.get()) for (Direction d : Direction.values()) if (mc().level.getFluidState(b.relative(d)).getType().isSame(Fluids.LAVA)) return false;
			return true;
		}

		/** Next block of this layer: the middle of the nearest square the tool takes at once, or what is left of it. */
		private @Nullable BlockPos next() {
			int n = tool.index() * 2 + 1, x0 = (int) area.minX, x1 = (int) area.maxX - 1, z0 = (int) area.minZ, z1 = (int) area.maxZ - 1;
			Vec3 me = mc().player.position();
			for (; layer >= area.minY; layer--) {
				BlockPos best = null;
				double near = Double.MAX_VALUE;
				for (int x = x0; x <= x1; x += n) {
					for (int z = z0; z <= z1; z += n) {
						BlockPos mid = new BlockPos(Math.min(x + n / 2, x1), layer, Math.min(z + n / 2, z1));
						double far = me.distanceToSqr(Vec3.atCenterOf(mid));
						if (far >= near) continue;
						BlockPos found = worth(mid) ? mid : null;
						for (int dx = 0; dx < n && found == null; dx++) {
							for (int dz = 0; dz < n && found == null; dz++) {
								BlockPos b = new BlockPos(x + dx, layer, z + dz);
								if (x + dx <= x1 && z + dz <= z1 && worth(b)) found = b;
							}
						}
						if (found == null) continue;
						best = found;
						near = far;
					}
				}
				if (best != null) return best;
			}
			return null;
		}

		@Override
		public void tick() {
			if (area == null) return;
			if (!playing()) {
				Walk.stop();
				return;
			}
			LocalPlayer p = mc().player;
			if (full.get() && p.getInventory().getFreeSlot() < 0) {
				done("Your inventory is full");
				return;
			}
			ItemStack held = p.getMainHandItem();
			if (worn.get() && held.isDamageableItem() && held.getMaxDamage() - held.getDamageValue() < 10) {
				done("Your tool is about to break");
				return;
			}
			if (target == null || !worth(target)) {
				target = next();
				tries = 0;
				if (target == null) {
					done(skipped.isEmpty() ? "The area is empty" : "Done, except for " + skipped.size() + " blocks it could not break");
					return;
				}
			}
			if (++tries > 400) {
				skipped.add(target);
				target = null;
				return;
			}
			Vec3 at = Vec3.atCenterOf(target).add(0, 0.5, 0);
			if (at.distanceTo(p.getEyePosition()) > Math.min(4, p.blockInteractionRange())) {
				Walk.to(at);
				return;
			}
			Walk.stop();
			Aim.at(at);
			if (!Aim.arrived(at)) return;
			if (best.get()) p.getInventory().setSelectedSlot(Help.AutoTool.best(mc().level.getBlockState(target), true));
			mc().gameMode.continueDestroyBlock(target, Direction.UP);
			Hands.swing();
		}

		void draw() {
			if (!enabled()) return;
			AABB b = area;
			if (b == null && mc().hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK)
				b = first == null ? new AABB(hit.getBlockPos()) : AABB.encapsulatingFullBlocks(first, hit.getBlockPos());
			if (b != null) Gizmos.cuboid(b.inflate(0.01), GizmoStyle.strokeAndFill(Anim.white(0.8f), 1.5f, Anim.white(0.06f)));
		}
	}

	/** Things a block works out by itself after it is placed, or that you set by clicking it. */
	private static final Set<String> LOOSE = Set.of("waterlogged", "powered", "power", "lit", "north", "east", "south", "west", "up", "down", "shape", "distance", "persistent", "delay", "open", "in_wall", "age",
		"stage", "occupied", "level", "note", "instrument", "triggered", "extended", "enabled", "locked", "mode", "inverted", "moisture", "snowy", "has_book", "has_record", "signal_fire", "attached", "bottom");

	static boolean same(BlockState want, BlockState is) {
		if (want.getBlock() != is.getBlock()) return false;
		for (Property<?> p : want.getProperties()) if (!LOOSE.contains(p.getName()) && !want.getValue(p).equals(is.getValue(p))) return false;
		return true;
	}

	static final class Builder extends Flag {
		final Setting.Text file = text("file", "File", "", "Newest in config/nyxclient/schematics", 80);
		final Setting.Choice turn = choice("turn", "Turned by", "0°", "90°", "180°", "270°");
		final Setting.Toggle walk = toggle("walk", "Walk by itself", true);
		final Setting.Slider each = slider("each", "Blocks per second", 10, 1, 40, 1, "");
		final Setting.Toggle show = toggle("show", "Show what is missing", true);
		private @Nullable Schematic plan;
		private @Nullable BlockPos origin, goal;
		private final Set<BlockPos> skipped = new HashSet<>();
		private final Set<String> lacking = new HashSet<>();
		private List<AABB> ghost = List.of();
		private float budget;
		private int look, stuck, left, patience, quiet;
		private String loaded = "";

		Builder() {
			super("builder", Category.WORLD, "Schematic Builder", "Builds a .litematic, .schem or .nbt file block by block", false);
		}

		@Override
		protected void onEnable() {
			plan = null;
			origin = goal = null;
			skipped.clear();
			lacking.clear();
			ghost = List.of();
			loaded = "";
			budget = look = stuck = patience = quiet = 0;
		}

		@Override
		protected void onDisable() {
			Walk.stop();
		}

		private void load() {
			String now = file.get() + turn.get();
			if (now.equals(loaded)) return;
			loaded = now;
			plan = null;
			try {
				Path f = Schematic.find(file.get());
				plan = Schematic.load(f, Rotation.values()[turn.index()]);
				say(f.getFileName() + ": " + plan.blocks.size() + " blocks. Click the block it should stand on");
			} catch (IOException e) {
				say(Lang.tr("Can't open a schematic: %s", e.getMessage()));
				List<String> all = Schematic.names();
				if (!all.isEmpty()) say(Lang.tr("There are: %s", String.join(", ", all)));
			}
		}

		/** Its middle comes above the clicked block. */
		private BlockPos place(BlockHitResult hit) {
			int x = 0, z = 0;
			for (BlockPos b : plan.blocks.keySet()) {
				x = Math.max(x, b.getX());
				z = Math.max(z, b.getZ());
			}
			return hit.getBlockPos().relative(hit.getDirection()).offset(-x / 2, 0, -z / 2);
		}

		boolean click(BlockHitResult hit) {
			if (!enabled() || plan == null || origin != null) return false;
			origin = place(hit);
			TreeMap<String, Integer> need = new TreeMap<>();
			for (BlockState s : plan.blocks.values()) if (!second(s)) need.merge(s.getBlock().getName().getString(), 1, Integer::sum);
			StringBuilder list = new StringBuilder();
			need.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(12).forEach(e -> list.append(!list.isEmpty() ? ", " : "").append(e.getValue()).append(' ').append(e.getKey()));
			say(Lang.tr("It takes %s", list + (need.size() > 12 ? " " + Lang.tr("and %s more kinds", need.size() - 12) : "")));
			return true;
		}

		/** The half that comes with the other one: tops of doors and heads of beds. */
		private static boolean second(BlockState s) {
			return s.getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).orElse(DoubleBlockHalf.LOWER) == DoubleBlockHalf.UPPER
				|| s.getOptionalValue(BlockStateProperties.BED_PART).orElse(BedPart.FOOT) == BedPart.HEAD || s.getBlock().asItem() == net.minecraft.world.item.Items.AIR;
		}

		private boolean open(BlockPos at, BlockState want) {
			return !second(want) && !skipped.contains(at) && Hands.replaceable(at) && !same(want, mc().level.getBlockState(at));
		}

		@Override
		public void tick() {
			if (mc().player == null) return;
			if (origin == null) load();
			if (plan == null || origin == null || !playing()) {
				Walk.stop();
				return;
			}
			if (look-- <= 0) survey();
			if (!enabled()) return;
			quiet++;
			budget = Math.min(budget + each.get() / 20, 3);
			boolean busy = false;
			while (budget >= 1) {
				int did = step();
				busy |= did >= 0;
				if (did <= 0) break;
				budget--;
				stuck = 0;
			}
			if (busy || goal == null || !walk.get()) {
				Walk.stop();
				return;
			}
			LocalPlayer p = mc().player;
			boolean mine = p.getBoundingBox().inflate(0.1).intersects(new AABB(goal));
			Vec3 to = Vec3.atBottomCenterOf(goal), way = to.subtract(p.position());
			if (mine) Walk.to(p.position().add(1, p.getAbilities().flying ? 1 : 0, 0.5));
			else if (way.horizontalDistance() > 2.5 || p.getAbilities().flying && Math.abs(way.y) > 2) Walk.to(to.subtract(way.multiply(1, 0, 1).normalize().scale(2)).add(0, 1, 0));
			else Walk.stop();
			if (++stuck == 200) say("The next blocks are out of reach: fly, or build yourself a way up");
			if (stuck > 100 && !lacking.isEmpty()) look = 0;
		}

		/** Every half second: what to walk to next, and what the picture shows. */
		private void survey() {
			look = 10;
			Vec3 me = mc().player.position();
			goal = null;
			left = 0;
			double near = Double.MAX_VALUE;
			List<BlockPos> close = new ArrayList<>();
			for (var e : plan.blocks.entrySet()) {
				BlockPos at = origin.offset(e.getKey());
				if (!mc().level.isLoaded(at) || !open(at, e.getValue())) continue;
				left++;
				double far = at.distToCenterSqr(me);
				if (far < 400) close.add(at);
				// Lower ones first, or there is nothing to build against.
				double order = at.getY() * 1e6 + far;
				if (order >= near || !supported(at)) continue;
				near = order;
				goal = at;
			}
			close.sort((a, b) -> Double.compare(a.distToCenterSqr(me), b.distToCenterSqr(me)));
			ghost = close.stream().limit(500).map(b -> new AABB(b).deflate(0.06)).toList();
			if (left > 0 || !mc().level.isLoaded(origin)) return;
			say(skipped.isEmpty() ? "It is built" : Lang.tr("Built, except for " + skipped.size() + " blocks") + (lacking.isEmpty() ? "" : ". " + Lang.tr("Missing: %s", String.join(", ", lacking))));
			setEnabled(false);
		}

		private static boolean supported(BlockPos at) {
			for (Direction d : Direction.values()) if (!Hands.replaceable(at.relative(d))) return true;
			return false;
		}

		/** 1 placed something, 0 is turning towards it, -1 has nothing in reach. */
		private int step() {
			LocalPlayer p = mc().player;
			BlockPos eye = BlockPos.containing(p.getEyePosition());
			int r = Mth.ceil(p.blockInteractionRange());
			List<BlockPos> near = new ArrayList<>();
			for (BlockPos b : BlockPos.betweenClosed(eye.offset(-r, -r, -r), eye.offset(r, r, r))) {
				BlockState want = plan.blocks.get(b.subtract(origin));
				if (want != null && open(b, want) && supported(b)) near.add(b.immutable());
			}
			near.sort((a, b) -> a.getY() != b.getY() ? a.getY() - b.getY() : Double.compare(a.distToCenterSqr(p.position()), b.distToCenterSqr(p.position())));
			// First what is at hand, then what has to come from the inventory. Turned the wrong way only when nothing else is left.
			for (int pass = 0; pass < 3; pass++) {
				if (pass == 2 && (near.isEmpty() || ++patience < 30)) return -1;
				for (BlockPos b : near) {
					BlockState want = plan.blocks.get(b.subtract(origin));
					if (pass == 0 && Hands.hotbar(want.getBlock().asItem()) < 0) continue;
					int did = put(b, want, pass == 2);
					if (did < 0) continue;
					patience = 0;
					return did;
				}
			}
			return -1;
		}

		private int put(BlockPos at, BlockState want, boolean anyway) {
			LocalPlayer p = mc().player;
			if (!Hands.free(at, want)) return -1;
			ItemStack item = new ItemStack(want.getBlock());
			Vec3 eye = p.getEyePosition();
			BlockHitResult fallback = null;
			for (int turn = -1; turn < 12; turn++) {
				float yaw = turn < 0 ? Aim.yaw() : turn % 4 * 90, pitch = turn < 0 ? Aim.pitch() : turn / 4 == 0 ? 0 : turn / 4 == 1 ? 89 : -89;
				for (Direction d : Direction.values()) {
					BlockPos next = at.relative(d);
					BlockState s = mc().level.getBlockState(next);
					if (s.canBeReplaced() || s.getShape(mc().level, next).isEmpty()) continue;
					// Slabs and stairs look at the height of the click, doors at its side.
					for (Direction off : Direction.values()) {
						if (off.getAxis() == d.getAxis()) continue;
						Vec3 hit = Vec3.atCenterOf(at).relative(d, 0.5).relative(off, 0.25);
						if (hit.distanceTo(eye) > p.blockInteractionRange()) continue;
						BlockHitResult click = new BlockHitResult(hit, d.getOpposite(), next, false);
						BlockState would = would(item, click, want, yaw, pitch);
						if (would == null || would.getBlock() != want.getBlock()) continue;
						if (fallback == null) fallback = click;
						if (!same(want, would)) continue;
						return use(at, want, click, turn < 0 ? null : new float[] {yaw, pitch});
					}
				}
			}
			return fallback == null || !anyway ? -1 : use(at, want, fallback, null);
		}

		private int use(BlockPos at, BlockState want, BlockHitResult click, float @Nullable [] turn) {
			LocalPlayer p = mc().player;
			int slot = take(at, want);
			if (slot < 0) return slot == -2 ? 0 : -1;
			if (turn != null) {
				Aim.to(turn[0], turn[1]);
				return 0;
			}
			quiet = 0;
			Input own = p.input.keyPresses, sneak = new Input(own.forward(), own.backward(), own.left(), own.right(), own.jump(), true, own.sprint());
			boolean[] ok = {false};
			// Sneaking, or doors and chests would open instead.
			p.input.keyPresses = sneak;
			p.connection.send(new ServerboundPlayerInputPacket(sneak));
			Hands.with(slot, () -> ok[0] = Hands.use(click.getLocation(), click.getBlockPos(), click.getDirection()));
			p.input.keyPresses = own;
			p.connection.send(new ServerboundPlayerInputPacket(own));
			return ok[0] ? 1 : -1;
		}

		private static @Nullable BlockState would(ItemStack item, BlockHitResult click, BlockState want, float yaw, float pitch) {
			LocalPlayer p = mc().player;
			float y = p.getYRot(), x = p.getXRot();
			p.setYRot(yaw);
			p.setXRot(pitch);
			try {
				return want.getBlock().getStateForPlacement(new BlockPlaceContext(p, InteractionHand.MAIN_HAND, item, click));
			} finally {
				p.setYRot(y);
				p.setXRot(x);
			}
		}

		/** Hotbar slot with the right block; -2 while it is on its way there, -1 when you have none. */
		private int take(BlockPos at, BlockState want) {
			LocalPlayer p = mc().player;
			var item = want.getBlock().asItem();
			int slot = item instanceof BlockItem ? Hands.hotbar(item) : -1;
			if (slot >= 0) return slot;
			var inv = p.getInventory();
			int to = inv.getSelectedSlot();
			if (p.getAbilities().instabuild) {
				ItemStack s = new ItemStack(item);
				inv.setItem(to, s);
				mc().gameMode.handleCreativeModeItemAdd(s, 36 + to);
				return to;
			}
			// The answer to the last block still says what was in that slot before.
			var me = p.connection.getPlayerInfo(p.getUUID());
			if (!Hands.canClick() || quiet < 4 + (me == null ? 0 : me.getLatency() / 25)) return -2;
			for (int i = 9; i < 36; i++) {
				if (!inv.getItem(i).is(item)) continue;
				quiet = 0;
				Hands.click(i, to, ContainerInput.SWAP);
				return -2;
			}
			skipped.add(at);
			if (lacking.add(want.getBlock().getName().getString())) say(Lang.tr("You have no %s", want.getBlock().getName().getString()));
			return -1;
		}

		void draw() {
			if (!enabled() || !show.get() || plan == null) return;
			if (origin != null) {
				for (AABB b : ghost) Gizmos.cuboid(b, GizmoStyle.stroke(Anim.white(0.45f), 1));
				return;
			}
			if (!(mc().hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
			BlockPos o = place(hit);
			int n = 0;
			int x = 0, y = 0, z = 0;
			for (BlockPos b : plan.blocks.keySet()) {
				if (n++ < 1500) Gizmos.cuboid(new AABB(o.offset(b)).deflate(0.06), GizmoStyle.stroke(Anim.white(0.35f), 1));
				x = Math.max(x, b.getX());
				y = Math.max(y, b.getY());
				z = Math.max(z, b.getZ());
			}
			Gizmos.cuboid(new AABB(Vec3.atLowerCornerOf(o), Vec3.atLowerCornerOf(o.offset(x + 1, y + 1, z + 1))), GizmoStyle.stroke(Anim.white(0.9f), 2));
		}
	}
}
