package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Fast Crystals and Fast Anchors: what you blow up leaves your screen before the server answers. */
public final class Instant {
	private record Gone(EndCrystal crystal, long until) {
	}

	/** Crystals taken away early; they come back when the server never does the same. */
	private static final List<Gone> WAITING = new ArrayList<>();

	private Instant() {
	}

	public static void hit(Entity e) {
		if (Modules.FAST_CRYSTALS.enabled()) remove(e);
	}

	public static void remove(Entity e) {
		Minecraft mc = Minecraft.getInstance();
		if (!(e instanceof EndCrystal crystal) || e.isRemoved() || mc.level == null) return;
		mc.level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
		var me = mc.player.connection.getPlayerInfo(mc.player.getUUID());
		WAITING.add(new Gone(crystal, System.currentTimeMillis() + 600 + 2L * (me == null ? 0 : me.getLatency())));
	}

	/** The server took these away, so nothing has to come back. */
	public static void confirmed(int id) {
		WAITING.removeIf(g -> g.crystal.getId() == id);
	}

	public static void tick(Minecraft mc) {
		if (WAITING.isEmpty()) return;
		long now = System.currentTimeMillis();
		WAITING.removeIf(g -> {
			EndCrystal old = g.crystal;
			if (old.level() != mc.level) return true;
			if (g.until > now) return false;
			if (mc.level.getEntity(old.getId()) != null) return true;
			EndCrystal back = new EndCrystal(mc.level, old.getX(), old.getY(), old.getZ());
			back.setId(old.getId());
			back.setUUID(old.getUUID());
			back.setShowBottom(old.showsBottom());
			back.setBeamTarget(old.getBeamTarget());
			mc.level.addEntity(back);
			return true;
		});
	}

	/** Inside the game's own prediction, so an anchor the server keeps comes back by itself, with or without No Ghost Blocks. */
	public static void used(BlockPos pos, BlockState before, InteractionResult result) {
		var level = Minecraft.getInstance().level;
		// Charging it answers with success; only blowing up or setting the spawn ends here.
		if (!Modules.FAST_ANCHORS.enabled() || !before.is(Blocks.RESPAWN_ANCHOR) || before.getValue(RespawnAnchorBlock.CHARGE) == 0 || result != InteractionResult.CONSUME) return;
		if (Minecraft.getInstance().player.isSpectator() || level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.RESPAWN_ANCHOR_WORKS, pos)) return;
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), 11);
	}
}
