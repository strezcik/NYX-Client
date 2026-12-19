package dev.nyxclient.module.hud;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Where you are playing. */
public final class Server extends TextHud {
	public Server() {
		super("server", "Server Info", "Server name and players online", '\ue153', 0.008f, 0.46f, false);
	}

	private @Nullable FaviconTexture icon;
	private byte @Nullable [] iconBytes;

	/** The server's own icon. */
	@Override
	protected @Nullable Identifier image() {
		ServerData s = Minecraft.getInstance().getCurrentServer();
		byte[] bytes = s == null ? null : s.getIconBytes();
		if (!Arrays.equals(bytes, iconBytes)) {
			iconBytes = bytes;
			if (icon != null) icon.close();
			icon = null;
			if (bytes != null) {
				FaviconTexture fresh = FaviconTexture.forServer(Minecraft.getInstance().getTextureManager(), "nyx-hud");
				try {
					fresh.upload(NativeImage.read(bytes));
					icon = fresh;
				} catch (Exception e) {
					fresh.close();
				}
			}
		}
		return icon == null ? null : icon.textureLocation();
	}

	@Override
	protected @Nullable String text(boolean preview) {
		Minecraft mc = Minecraft.getInstance();
		ServerData s = mc.getCurrentServer();
		if (s == null || mc.getConnection() == null) return preview ? "My Server  |  24 online" : null;
		return s.name + "  |  " + mc.getConnection().getOnlinePlayers().size() + " online";
	}
}
