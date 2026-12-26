package dev.nyxclient.test.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The test window opens out of the way and never takes the keyboard. */
@Mixin(Minecraft.class)
abstract class QuietWindow {
	@WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwShowWindow(J)V"))
	private void nyx$quiet(long window, Operation<Void> original) {
		GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_FOCUS_ON_SHOW, 0);
		GLFW.glfwSetWindowPos(window, -8000, -8000);
		original.call(window);
	}
}
