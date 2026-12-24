package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.WorldLayer;
import dev.nyxclient.ui.WorldTags;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
	@Inject(method = "extract", at = @At("HEAD"))
	private void nyx$begin(DeltaTracker delta, Camera camera, float partialTicks, CallbackInfo ci) {
		WorldTags.clearNames();
		dev.nyxclient.ui.BlockFx.frame();
	}

	/** A section with a block still moving into place is redrawn when it got there. */
	@Inject(method = "setSectionDirty(IIIZ)V", at = @At("HEAD"), cancellable = true)
	private void nyx$settling(int x, int y, int z, boolean playerChanged, CallbackInfo ci) {
		if (dev.nyxclient.ui.BlockFx.holds(x, y, z)) ci.cancel();
	}

	@Inject(method = "extractBlockDestroyAnimation", at = @At("RETURN"))
	private void nyx$noCracks(Camera camera, LevelRenderState state, CallbackInfo ci) {
		if (dev.nyxclient.ui.BlockFx.hidesCracks()) state.blockBreakingRenderStates.clear();
	}

	@Inject(method = "extractBlockOutline", at = @At("RETURN"))
	private void nyx$outline(Camera camera, LevelRenderState state, CallbackInfo ci) {
		var outline = state.blockOutlineRenderState;
		var player = Minecraft.getInstance().player;
		if (player != null && player.isSpectator()) {
			state.blockOutlineRenderState = null;
			return;
		}
		if (!Modules.OUTLINE.enabled() || outline == null || Minecraft.getInstance().gui.hud.isHidden()) return;
		state.blockOutlineRenderState = null;
		try (var ignored = ((LevelExtractor) (Object) this).collectPerFrameMainThreadGizmos()) {
			WorldLayer.blockOutline(outline.pos(), outline.shape());
		}
	}

	@Inject(method = "extractGizmos", at = @At("HEAD"))
	private void nyx$world(CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		// Asked for by name: a picture taken in the middle of a tick has another collector set.
		try (var ignored = ((LevelExtractor) (Object) this).collectPerFrameMainThreadGizmos()) {
			WorldLayer.draw(mc, mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
		}
	}
}
