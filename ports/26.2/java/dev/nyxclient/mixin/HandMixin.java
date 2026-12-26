package dev.nyxclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.nyxclient.module.Modules;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hand View, Low Totem and Low Shield. */
@Mixin(ItemInHandRenderer.class)
abstract class HandMixin {
	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	private void nyx$place(AbstractClientPlayer player, float partialTicks, float xRot, InteractionHand hand, float attack,
			ItemStack item, float inverseArmHeight, PoseStack pose, SubmitNodeCollector nodes, int light, CallbackInfo ci) {
		pose.pushPose();
		if (Modules.LOW_TOTEM.enabled() && item.is(Items.TOTEM_OF_UNDYING)) pose.translate(0, -0.5f * Modules.TOTEM_LOWER.get() / 100, 0);
		if (Modules.LOW_SHIELD.enabled() && item.is(Items.SHIELD)) {
			boolean blocking = player.isUsingItem() && player.getUsedItemHand() == hand;
			pose.translate(0, -0.5f * (blocking ? Modules.SHIELD_BLOCKING : Modules.SHIELD_LOWER).get() / 100, 0);
		}
		if (!Modules.HAND.enabled()) return;
		// Vanilla drops the swing while eating or blocking; 1.7 showed both.
		if (Modules.OLD_SWING.get() && attack > 0 && player.isUsingItem()) {
			float k = (float) Math.sin(Math.sqrt(attack) * Math.PI);
			pose.translate(0, -0.1f * k, -0.1f * k);
			pose.rotateDegrees(Axis.XP, -25f * k);
		}
	}

	@Inject(method = "submitArmWithItem", at = @At("RETURN"))
	private void nyx$done(AbstractClientPlayer player, float partialTicks, float xRot, InteractionHand hand, float attack,
			ItemStack item, float inverseArmHeight, PoseStack pose, SubmitNodeCollector nodes, int light, CallbackInfo ci) {
		pose.popPose();
	}

	/** After all of vanilla's own moves, so an item turns where it is held instead of around your eyes. */
	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void nyx$item(AbstractClientPlayer player, float partialTicks, float xRot, InteractionHand hand, float attack,
			ItemStack item, float inverseArmHeight, PoseStack pose, SubmitNodeCollector nodes, int light, CallbackInfo ci) {
		nyx$pose(player, hand, pose, 0);
		float s = Modules.LOW_TOTEM.enabled() && item.is(Items.TOTEM_OF_UNDYING) ? Modules.TOTEM_SIZE.get() / 100
			: Modules.LOW_SHIELD.enabled() && item.is(Items.SHIELD) ? Modules.SHIELD_SIZE.get() / 100 : 1;
		pose.scale(s, s, s);
	}

	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;renderPlayerArm(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IFFLnet/minecraft/world/entity/HumanoidArm;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;)V"))
	private void nyx$arm(AbstractClientPlayer player, float partialTicks, float xRot, InteractionHand hand, float attack,
			ItemStack item, float inverseArmHeight, PoseStack pose, SubmitNodeCollector nodes, int light, CallbackInfo ci) {
		nyx$pose(player, hand, pose, 1);
	}

	/** arm 1: the bare arm is still at your eyes here, so it turns around the place where its hand will be. */
	@Unique
	private static void nyx$pose(AbstractClientPlayer player, InteractionHand hand, PoseStack pose, int arm) {
		boolean main = hand == InteractionHand.MAIN_HAND;
		if (!Modules.HAND.enabled() || !(main ? Modules.HAND_MAIN : Modules.HAND_OFF).get()) return;
		float side = (player.getMainArm() == HumanoidArm.RIGHT) == main ? 1 : -1, turn = main || Modules.HAND_MIRROR.get() ? side : -side;
		pose.translate(Modules.HAND_X.get() * turn + 0.64f * side * arm, Modules.HAND_Y.get() - 0.6f * arm, -Modules.HAND_Z.get() - 0.72f * arm);
		pose.rotateDegrees(Axis.ZP, Modules.HAND_ROLL.get() * turn);
		pose.rotateDegrees(Axis.XP, Modules.HAND_PITCH.get());
		pose.rotateDegrees(Axis.YP, Modules.HAND_YAW.get() * turn);
		float s = Modules.HAND_SIZE.get();
		pose.scale(s, s, s);
		pose.translate(-0.64f * side * arm, 0.6f * arm, 0.72f * arm);
	}
}
