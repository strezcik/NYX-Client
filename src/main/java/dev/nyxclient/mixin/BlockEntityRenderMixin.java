package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Savings;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockEntityRenderMixin {
	@Shadow
	private Vec3 cameraPos;

	@Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
	private void nyx$skip(BlockEntity entity, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, boolean global, CallbackInfoReturnable<BlockEntityRenderState> cir) {
		if (!Modules.PERFORMANCE.enabled()) return;
		if (entity instanceof PistonMovingBlockEntity) {
			float far = Modules.PERF_PISTONS.get();
			if (entity.getBlockPos().distToCenterSqr(cameraPos) > far * far) cir.setReturnValue(null);
		} else if (!global && Savings.hidden(entity.getBlockPos())) cir.setReturnValue(null);
	}
}
