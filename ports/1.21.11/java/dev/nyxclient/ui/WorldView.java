package dev.nyxclient.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.nyxclient.mixin.GameRendererAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/** Turns world positions into screen positions, so HUD drawing can sit on things in the world. */
public final class WorldView {
	private static final Matrix4f MATRIX = new Matrix4f();
	private static Vec3 camera = Vec3.ZERO;
	private static float zoom;

	/** In GUI units; scale is how many GUI units one block takes at that distance. */
	public record Spot(float x, float y, float scale) {
	}

	private WorldView() {
	}

	/** Once a frame, before project(): the same matrices the level is drawn with, view bobbing included. */
	public static void begin() {
		GameRenderer r = Minecraft.getInstance().gameRenderer;
		var cam = r.getMainCamera();
		float partial = cam.getPartialTickTime();
		PoseStack bob = new PoseStack();
		((GameRendererAccess) r).nyx$bobHurt(bob, partial);
		if (Minecraft.getInstance().options.bobView().get()) ((GameRendererAccess) r).nyx$bobView(bob, partial);
		Matrix4f projection = r.getProjectionMatrix(((GameRendererAccess) r).nyx$fov(cam, partial, true));
		zoom = Math.abs(projection.m11());
		MATRIX.set(projection).mul(bob.last().pose()).rotate(cam.rotation().conjugate(new Quaternionf()));
		camera = cam.position();
	}

	/** Null if it is behind the camera. */
	public static @Nullable Spot project(Vec3 p) {
		Vector4f v = MATRIX.transform(new Vector4f((float) (p.x - camera.x), (float) (p.y - camera.y), (float) (p.z - camera.z), 1f));
		if (v.w <= 0.05f) return null;
		var win = Minecraft.getInstance().getWindow();
		float w = win.getGuiScaledWidth(), h = win.getGuiScaledHeight();
		return new Spot((v.x / v.w * 0.5f + 0.5f) * w, (0.5f - v.y / v.w * 0.5f) * h, h * 0.5f * zoom / v.w);
	}
}
