package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.module.impl.AutoReconnect;
import dev.nyxclient.ui.Lang;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reconnect buttons, and the countdown of Auto Reconnect. */
@Mixin(DisconnectedScreen.class)
abstract class DisconnectedMixin extends Screen {
	@Shadow
	@Final
	private LinearLayout layout;
	@Shadow
	@Final
	private DisconnectionDetails details;
	@Unique
	private @Nullable Button nyx$join, nyx$stop;

	protected DisconnectedMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/layouts/LinearLayout;arrangeElements()V"))
	private void nyx$buttons(CallbackInfo ci) {
		if (!AutoReconnect.known()) return;
		Modules.AUTO_RECONNECT.lost(title.getString() + " " + details.reason().getString());
		boolean counts = Modules.AUTO_RECONNECT.seconds() >= 0;
		if (!counts && !Modules.RECONNECT.enabled()) return;
		nyx$join = layout.addChild(Button.builder(nyx$label(), b -> AutoReconnect.join()).width(200).build());
		if (counts) nyx$stop = layout.addChild(Button.builder(Component.literal(Lang.tr("Stop trying")), b -> {
			Modules.AUTO_RECONNECT.stop();
			b.active = false;
			nyx$join.setMessage(nyx$label());
		}).width(200).build());
	}

	@Unique
	private static Component nyx$label() {
		int s = Modules.AUTO_RECONNECT.seconds();
		return Component.literal(s < 0 ? Lang.tr("Reconnect") : Lang.tr("Reconnecting in %s s", s));
	}

	@Override
	public void tick() {
		if (nyx$join == null) return;
		Modules.AUTO_RECONNECT.count();
		if (nyx$stop != null && nyx$stop.active) nyx$join.setMessage(nyx$label());
	}
}
