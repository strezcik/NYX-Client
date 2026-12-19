package dev.nyxclient.plus.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.nyxclient.plus.Plus;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class BoxMixin {
	@ModifyReturnValue(method = "getPickRadius", at = @At("RETURN"))
	private float nyx$bigger(float radius) {
		Entity self = (Entity) (Object) this;
		return self.level().isClientSide() ? radius + Plus.extraBox(self) : radius;
	}
}
