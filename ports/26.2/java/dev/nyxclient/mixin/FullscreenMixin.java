package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.Window;
import dev.nyxclient.ui.StreamGuard;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Fullscreen without taking the monitor away from other windows, for as long as Stream Guard needs its own on top. */
@Mixin(Window.class)
abstract class FullscreenMixin {
	@Unique
	private boolean nyx$soft;

	@ModifyExpressionValue(method = "setMode", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwGetWindowMonitor(J)J", remap = false))
	private long nyx$was(long monitor) {
		return nyx$soft ? 1 : monitor;
	}

	@WrapOperation(method = "setMode", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSetWindowMonitor(JJIIIII)V", remap = false))
	private void nyx$mode(long window, long monitor, int x, int y, int w, int h, int rate, Operation<Void> original) {
		boolean soft = monitor != 0 && StreamGuard.borderless;
		if (soft != nyx$soft) GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_DECORATED, soft ? GLFW.GLFW_FALSE : GLFW.GLFW_TRUE);
		nyx$soft = soft;
		var mode = soft ? GLFW.glfwGetVideoMode(monitor) : null;
		if (mode == null) {
			original.call(window, monitor, x, y, w, h, rate);
			return;
		}
		int[] left = {0}, top = {0};
		GLFW.glfwGetMonitorPos(monitor, left, top);
		original.call(window, 0L, left[0], top[0], mode.width(), mode.height(), -1);
	}
}
