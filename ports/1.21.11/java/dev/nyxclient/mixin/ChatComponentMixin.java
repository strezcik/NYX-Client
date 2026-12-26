package dev.nyxclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.ChatExtras;
import dev.nyxclient.ui.NyxChat;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import dev.nyxclient.compat.GuiMessageSource;
import net.minecraft.client.GuiMessageTag;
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

	@Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;IIIZZ)V", at = @At("HEAD"))
	private void nyx$begin(GuiGraphics g, Font font, int ticks, int mx, int my, boolean focused, boolean insertions, CallbackInfo ci) {
		NyxChat.drawing = g;
		nyx$wasActive = VanillaStyle.active;
		nyx$wasPlain = VanillaStyle.plain;
		VanillaStyle.active = NyxChat.font();
		VanillaStyle.plain = !VanillaStyle.active;
		VanillaStyle.textSize = 9.2f;
	}

	@Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;IIIZZ)V", at = @At("RETURN"))
	private void nyx$end(GuiGraphics g, Font font, int ticks, int mx, int my, boolean focused, boolean insertions, CallbackInfo ci) {
		NyxChat.finish();
		NyxChat.drawing = null;
		VanillaStyle.active = nyx$wasActive;
		VanillaStyle.plain = nyx$wasPlain;
		VanillaStyle.textSize = 10.2f;
	}

	@ModifyVariable(method = "render(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IIZ)V", at = @At("HEAD"), argsOnly = true)
	private ChatComponent.ChatGraphicsAccess nyx$wrap(ChatComponent.ChatGraphicsAccess access) {
		return NyxChat.drawing != null && NyxChat.look() ? NyxChat.wrap(access, NyxChat.drawing) : access;
	}

	@ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", at = @At("HEAD"), argsOnly = true)
	private Component nyx$incoming(Component contents, @Local(argsOnly = true) GuiMessageTag tag) {
		return ChatExtras.incoming(contents, GuiMessageSource.of(tag));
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

	@ModifyExpressionValue(method = "addMessageToDisplayQueue", at = @At(value = "NEW", target = "net/minecraft/client/GuiMessage$Line"))
	private GuiMessage.Line nyx$belongs(GuiMessage.Line line, @Local(argsOnly = true) GuiMessage message) {
		line.nyx$parent(message);
		return line;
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
