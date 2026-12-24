package dev.nyxclient.mixin;

import org.spongepowered.asm.mixin.Shadow;
import dev.nyxclient.ui.KillFx;
import dev.nyxclient.ui.BlockFx;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import dev.nyxclient.ui.Instant;
import dev.nyxclient.Stats;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Feeds the profile stats: blocks broken and placed, and what the player hit. */
@Mixin(MultiPlayerGameMode.class)
abstract class GameModeMixin {
	@Unique
	private boolean nyx$block;

	@Inject(method = "destroyBlock", at = @At("RETURN"))
	private void nyx$broke(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ()) Stats.count("broken", 1);
	}

	@WrapMethod(method = "destroyBlock")
	private boolean nyx$shrink(BlockPos pos, Operation<Boolean> original) {
		var level = net.minecraft.client.Minecraft.getInstance().level;
		var was = level.getBlockState(pos);
		boolean broke = original.call(pos);
		if (broke) BlockFx.broke(pos, was);
		return broke;
	}

	@Shadow
	private float destroyProgress;

	@Inject(method = "continueDestroyBlock", at = @At("RETURN"))
	private void nyx$mining(BlockPos pos, net.minecraft.core.Direction side, CallbackInfoReturnable<Boolean> cir) {
		BlockFx.mining(pos, destroyProgress);
	}

	@Inject(method = "useItemOn", at = @At("HEAD"))
	private void nyx$placing(LocalPlayer player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		nyx$block = player.getItemInHand(hand).getItem() instanceof BlockItem;
	}

	@Inject(method = "useItemOn", at = @At("RETURN"))
	private void nyx$placed(LocalPlayer player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
		if (nyx$block && cir.getReturnValue().consumesAction()) Stats.count("placed", 1);
	}

	@Inject(method = "attack", at = @At("HEAD"))
	private void nyx$hit(Player player, Entity entity, CallbackInfo ci) {
		Stats.attacked(entity);
		dev.nyxclient.module.hud.Combat.attacked(entity);
		KillFx.hit(entity);
	}

	@Inject(method = "attack", at = @At("RETURN"))
	private void nyx$gone(Player player, Entity entity, CallbackInfo ci) {
		Instant.hit(entity);
	}

	@WrapMethod(method = "performUseItemOn")
	private InteractionResult nyx$anchor(LocalPlayer player, InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
		var before = player.level().getBlockState(hit.getBlockPos());
		InteractionResult result;
		BlockFx.placing(true);
		try {
			result = original.call(player, hand, hit);
		} finally {
			BlockFx.placing(false);
		}
		Instant.used(hit.getBlockPos(), before, result);
		return result;
	}
}
