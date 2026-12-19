package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Boss bars as slim white bars with their name in Inter. */
@Mixin(BossHealthOverlay.class)
abstract class BossBarMixin {
	@Unique
	private boolean nyx$textWas;

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void nyx$begin(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (Modules.BOSS_BAR.enabled() && Modules.BOSS_BAR_HIDE.get()) {
			ci.cancel();
			return;
		}
		nyx$textWas = VanillaStyle.active;
		VanillaStyle.active = Modules.BOSS_BAR.enabled();
		g.pose().pushMatrix();
		g.pose().translate(0, Modules.COMPASS.bossBarShift());
	}

	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void nyx$end(GuiGraphicsExtractor g, CallbackInfo ci) {
		VanillaStyle.active = nyx$textWas;
		g.pose().popMatrix();
	}

	@Inject(method = "extractBar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IILnet/minecraft/world/BossEvent;)V", at = @At("HEAD"), cancellable = true)
	private void nyx$bar(GuiGraphicsExtractor g, int x, int y, BossEvent event, CallbackInfo ci) {
		if (!Modules.BOSS_BAR.enabled()) return;
		ci.cancel();
		float w = 182, h = 4, p = Anim.clamp01(event.getProgress());
		Glass.fill(g, x, y + 1, w, h, 2, Anim.alpha(0.6f) << 24 | 0x0B0B0E);
		Glass.stroke(g, x, y + 1, w, h, 2, Anim.white(0.14f));
		if (p > 0) Glass.fill(g, x, y + 1, Math.max(h, w * p), h, 2, Anim.white(0.92f));
		int parts = switch (event.getOverlay()) {
			case PROGRESS -> 0;
			case NOTCHED_6 -> 6;
			case NOTCHED_10 -> 10;
			case NOTCHED_12 -> 12;
			case NOTCHED_20 -> 20;
		};
		for (int i = 1; i < parts; i++) Glass.fill(g, x + w * i / parts - 0.5f, y + 1, 1, h, 0, Anim.alpha(0.75f) << 24 | 0x0B0B0E);
	}
}
