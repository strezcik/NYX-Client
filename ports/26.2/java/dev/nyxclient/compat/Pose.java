package dev.nyxclient.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Quaternionf;

/** What PoseStack can do since 26.3; the class tweaker gives it to the older one. */
public interface Pose {
	default void rotate(Quaternionf by) {
		((PoseStack) this).mulPose(by);
	}

	default void rotate(Axis axis, float radians) {
		((PoseStack) this).mulPose(axis.rotation(radians));
	}

	default void rotateDegrees(Axis axis, float degrees) {
		((PoseStack) this).mulPose(axis.rotationDegrees(degrees));
	}
}
