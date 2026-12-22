package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.ChatExtras;
import dev.nyxclient.ui.NyxChat;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
	@Shadow
	private int chatScrollbarPos;

	@Unique
	private boolean nyx$wasActive;
	@Unique
	private @org.jspecify.annotations.Nullable Boolean nyx$wasPlain;
	@Unique
	private int nyx$scrollBefore;

	@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V", at = @At("HEAD"))
	private void nyx$begin(GuiGraphicsExtractor g, Font font, int ticks, int mx, int my, ChatComponent.DisplayMode mode, boolean insertions, CallbackInfo ci) {
		NyxChat.drawing = g;
		nyx$wasActive = VanillaStyle.active;
		nyx$wasPlain = VanillaStyle.plain;
		VanillaStyle.active = NyxChat.font();
		VanillaStyle.plain = !VanillaStyle.active;
		VanillaStyle.textSize = 9.2f;
	}

	@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V", at = @At("RETURN"))
	private void nyx$end(GuiGraphicsExtractor g, Font font, int ticks, int mx, int my, ChatComponent.DisplayMode mode, boolean insertions, CallbackInfo ci) {
		NyxChat.finish();
		NyxChat.drawing = null;
		VanillaStyle.active = nyx$wasActive;
		VanillaStyle.plain = nyx$wasPlain;
		VanillaStyle.textSize = 10.2f;
	}

	@ModifyVariable(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V", at = @At("HEAD"), argsOnly = true)
	private ChatComponent.ChatGraphicsAccess nyx$wrap(ChatComponent.ChatGraphicsAccess access) {
		return NyxChat.drawing != null && NyxChat.look() ? NyxChat.wrap(access, NyxChat.drawing) : access;
	}

	@ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true)
	private Component nyx$incoming(Component contents, @Local(argsOnly = true) GuiMessageSource source) {
		return ChatExtras.incoming(contents, source);
	}

	/** Keeps far more than vanilla's 100 lines. */
	@ModifyConstant(method = {"addMessageToDisplayQueue", "addMessageToQueue"}, constant = @Constant(intValue = 100))
	private int nyx$history(int vanilla) {
		return Modules.CHAT.enabled() && Modules.CHAT_HISTORY.get() ? 5000 : vanilla;
	}

	@Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"), cancellable = true)
	private void nyx$arrived(GuiMessage message, CallbackInfo ci) {
		if (!ChatExtras.shown(message)) {
			ci.cancel();
			return;
		}
		if (chatScrollbarPos == 0) NyxChat.newMessage();
	}

	@Inject(method = "scrollChat", at = @At("HEAD"))
	private void nyx$scrollStart(int dir, CallbackInfo ci) {
		nyx$scrollBefore = chatScrollbarPos;
	}

	@Inject(method = "scrollChat", at = @At("RETURN"))
	private void nyx$scrollEnd(int dir, CallbackInfo ci) {
		NyxChat.scrolled(chatScrollbarPos - nyx$scrollBefore);
	}
}
