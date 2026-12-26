package dev.nyxclient.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.component.ItemContainerContents;
import org.joml.Vector3f;

/** Small things older versions do in another way. */
public final class Old {
	private Old() {
	}

	public static boolean isKeyDown(int key) {
		return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key);
	}

	public static void copyColor(RenderTarget from, RenderTarget to) {
		RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(from.getColorTexture(), to.getColorTexture(), 0, 0, 0, 0, 0, to.width, to.height);
	}

	public static Vector3f color(int rgb) {
		return new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
	}

	public static int size(ItemContainerContents held) {
		return (int) held.allItemsCopyStream().count();
	}
}
