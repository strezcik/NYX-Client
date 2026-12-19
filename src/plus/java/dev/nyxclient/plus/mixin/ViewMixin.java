package dev.nyxclient.plus.mixin;

import dev.nyxclient.plus.See;
import dev.nyxclient.ui.CameraGlide;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class ViewMixin {
	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("RETURN"))
	private void nyx$freecam(float partial, CallbackInfo ci) {
		CameraGlide.free = See.FREECAM.enabled();
		if (!CameraGlide.free) return;
		setRotation(See.FREECAM.yaw, See.FREECAM.pitch);
		setPosition(See.FREECAM.eye(partial));
		// Away from the body, so it is drawn.
		detached = true;
	}
}
