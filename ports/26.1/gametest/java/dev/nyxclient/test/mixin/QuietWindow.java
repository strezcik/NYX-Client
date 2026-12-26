package dev.nyxclient.test.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The test window opens out of the way and never takes the keyboard. */
@Mixin(Window.class)
abstract class QuietWindow {
	@WrapOperation(method = "createGlfwWindow", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J"))
	private static long nyx$quiet(int w, int h, CharSequence title, long monitor, long share, Operation<Long> original) {
		GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, 0);
		GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, 0);
		GLFW.glfwWindowHint(GLFW.GLFW_POSITION_X, -8000);
		GLFW.glfwWindowHint(GLFW.GLFW_POSITION_Y, -8000);
		return original.call(w, h, title, monitor, share);
	}
}
