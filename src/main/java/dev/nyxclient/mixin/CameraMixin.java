package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.CameraGlide;
import dev.nyxclient.ui.StreamGuard;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow
	private Vec3 position;
	@Shadow
	private Entity entity;
	@Shadow
	private boolean detached;
	@Shadow
	private float xRot;
	@Shadow
	private float yRot;

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	protected abstract void move(float forwards, float up, float right);

	@Shadow
	private float getMaxZoom(float distance) {
		throw new AssertionError();
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void nyx$zoom(float partialTicks, CallbackInfoReturnable<Float> cir) {
		float f = Modules.ZOOM.factor();
		if (Math.abs(f - 1f) > 0.001f) cir.setReturnValue(cir.getReturnValueF() / f);
	}

	/** Freelook turns the camera only; the first call that isn't the minecart one follows the player. */
	@Redirect(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 1))
	private void nyx$freelook(Camera self, float yRot, float xRot) {
		if (Modules.FREELOOK.held()) setRotation(Modules.FREELOOK.yaw, Modules.FREELOOK.pitch);
		else setRotation(yRot, xRot);
	}

	@Unique
	private final CameraGlide nyx$glide = new CameraGlide();
	@Unique
	private Vec3 nyx$eye = Vec3.ZERO;

	@Inject(method = "alignWithEntity", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Camera;detached:Z", opcode = Opcodes.PUTFIELD, ordinal = 0))
	private void nyx$eye(float partialTicks, CallbackInfo ci) {
		nyx$eye = position;
	}

	/** Last of all, once every view has been set up. */
	@Inject(method = "alignWithEntity", at = @At("RETURN"), order = 2000)
	private void nyx$glide(float partialTicks, CallbackInfo ci) {
		if (StreamGuard.clean()) return;
		boolean behind = detached && !CameraGlide.free;
		int mode = Minecraft.getInstance().options.getCameraType().ordinal() + (Modules.FREELOOK.held() ? 10 : 0) + (CameraGlide.free ? 100 : 0);
		if (!nyx$glide.step(mode, entity, nyx$eye, behind ? Vec3.ZERO : position.subtract(nyx$eye), yRot, xRot, behind ? (float) position.distanceTo(nyx$eye) : 0)) return;
		setRotation(nyx$glide.yaw, nyx$glide.pitch);
		setPosition(nyx$eye.add(nyx$glide.offset));
		if (nyx$glide.distance > 0.01f) move(-getMaxZoom(nyx$glide.distance), 0, 0);
		// From inside the head there is nothing to see of it.
		detached = position.distanceToSqr(nyx$eye) > 0.6;
	}
}
