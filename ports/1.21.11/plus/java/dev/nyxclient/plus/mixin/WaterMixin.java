package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.nyxclient.plus.Move;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.sugar.Local;

/** Jesus: later versions ask the one who walks how high the water carries, 1.21.11 always takes the Strider's height. */
@Mixin(LiquidBlock.class)
abstract class WaterMixin {
	@ModifyExpressionValue(method = "getCollisionShape", at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/block/LiquidBlock;SHAPE_STABLE:Lnet/minecraft/world/phys/shapes/VoxelShape;"))
	private VoxelShape nyx$surface(VoxelShape shape, @Local(argsOnly = true) CollisionContext who) {
		return Move.JESUS.enabled() && who instanceof EntityCollisionContext e && e.getEntity() instanceof LocalPlayer p && !p.isShiftKeyDown() && p.fallDistance < 3 ? Shapes.box(0, 0, 0, 1, 0.875, 1) : shape;
	}
}
