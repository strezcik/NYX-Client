package dev.nyxclient.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nyxclient.ui.ChatExtras;
import dev.nyxclient.ui.NyxChat;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
abstract class ChatScreenMixin extends Screen {
	@Shadow
	protected EditBox input;

	protected ChatScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("HEAD"))
	private void nyx$open(CallbackInfo ci) {
		NyxChat.OPEN.snap(0f).to(1f);
	}

	/** Room inside the bar: text starts clear of its rounded edge and stops before the send glyph. */
	@Inject(method = "init", at = @At("RETURN"))
	private void nyx$inset(CallbackInfo ci) {
		if (!VanillaStyle.enabled()) return;
		input.setX(9);
		input.setWidth(width - 9 - 24);
	}

	@Unique
	private boolean nyx$overSend(double x, double y) {
		return VanillaStyle.enabled() && x >= width - 22 && x <= width - 2 && y >= height - 15 && y <= height;
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void nyx$hover(GuiGraphicsExtractor g, int mx, int my, float a, CallbackInfo ci) {
		NyxChat.sendHover = nyx$overSend(mx, my);
	}

	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void nyx$extras(GuiGraphicsExtractor g, int mx, int my, float a, CallbackInfo ci) {
		ChatExtras.draw(g, height, mx, my, input.getValue());
	}

	/** Sums are answered here and never sent. */
	@Inject(method = "handleChatInput", at = @At("HEAD"), cancellable = true)
	private void nyx$calc(String msg, boolean addToRecent, CallbackInfo ci) {
		if (ChatExtras.submitted(msg)) ci.cancel();
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void nyx$tabs(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		boolean used = event.button() == InputConstants.MOUSE_BUTTON_LEFT && ChatExtras.click(height, event.x(), event.y(), input.getValue())
			|| event.button() == InputConstants.MOUSE_BUTTON_RIGHT && ChatExtras.copy(height, event.x(), event.y());
		if (used) cir.setReturnValue(true);
	}

	/** The send glyph sends, exactly as Enter does. */
	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void nyx$send(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || !nyx$overSend(event.x(), event.y())) return;
		keyPressed(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
		cir.setReturnValue(true);
	}

	/** The flat black input strip becomes a glass bar that rises in. */
	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V", ordinal = 0))
	private void nyx$bar(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
		if (VanillaStyle.enabled()) NyxChat.inputBar(g, x1 + 2, y1 + 2);
		else g.fill(x0, y0, x1, y1, color);
	}
}
