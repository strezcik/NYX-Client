package dev.nyxclient.compat;

import com.google.common.collect.Lists;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import dev.nyxclient.mixin.IntegratedServerAccess;
import io.netty.channel.socket.ServerSocketChannel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;

/** Small things 26.1 does in another way than 26.2. */
public final class Older {
	/** Parts of a vertex have a number here, shared by all mods, so this takes one from the end that is still free. */
	public static final VertexFormatElement UV3 = uv3();

	private Older() {
	}

	private static VertexFormatElement uv3() {
		int id = VertexFormatElement.MAX_COUNT - 1;
		while (VertexFormatElement.byId(id) != null) id--;
		return VertexFormatElement.register(id, 3, VertexFormatElement.Type.FLOAT, VertexFormatElement.Usage.UV, 2);
	}

	public static RenderPipeline.Builder samplers(RenderPipeline.Builder b, int count) {
		for (int i = 0; i < count; i++) b.withSampler("Sampler" + i);
		return b;
	}

	/** Closes a world again that was open for others, and leaves the owner in it. */
	public static void unpublish(IntegratedServer s) {
		s.execute(() -> {
			if (!s.isPublished()) return;
			var open = s.getConnection().channels;
			synchronized (open) {
				open.removeIf(c -> {
					if (!(c.channel() instanceof ServerSocketChannel)) return false;
					c.channel().close();
					return true;
				});
			}
			for (var p : Lists.newArrayList(s.getPlayerList().getPlayers())) {
				if (!s.isSingleplayerOwner(p.nameAndId())) p.connection.disconnect(Component.translatable("multiplayer.disconnect.server_shutdown"));
			}
			s.getPlayerList().setAllowCommandsForAllPlayers(false);
			((IntegratedServerAccess) s).nyx$port(-1);
		});
	}
}
