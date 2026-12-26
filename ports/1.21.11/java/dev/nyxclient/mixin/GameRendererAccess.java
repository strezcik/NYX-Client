package dev.nyxclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererAccess {
	@Invoker("bobHurt")
	void nyx$bobHurt(PoseStack pose, float partialTicks);

	@Invoker("bobView")
	void nyx$bobView(PoseStack pose, float partialTicks);

	@Invoker("getFov")
	float nyx$fov(Camera camera, float partialTicks, boolean world);
}
