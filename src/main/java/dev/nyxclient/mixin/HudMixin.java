package dev.nyxclient.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.NyxHud;
import dev.nyxclient.ui.WorldTags;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.injection.Redirect;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class HudMixin {
	@Unique
	private boolean nyx$was;

	/** The hotbar and xp bar are drawn in Nyx glass. */
	@Inject(method = "extractHotbarAndDecorations", at = @At("HEAD"))
	private void nyx$begin(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
		VanillaStyle.hud = VanillaStyle.on(Modules.HOTBAR, Modules.HOTBAR_BAR);
	}

	@Inject(method = "extractHotbarAndDecorations", at = @At("RETURN"))
	private void nyx$end(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
		VanillaStyle.hud = false;
	}

	/** Nyx's own HUD elements, above the hotbar and under chat and titles. */
	@Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractBossOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", shift = At.Shift.AFTER))
	private void nyx$elements(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
		dev.nyxclient.ui.HudLayer.draw(g);
	}

	/** Hearts, hunger, armour and air become bars. */
	@Inject(method = "extractPlayerHealth", at = @At("HEAD"), cancellable = true)
	private void nyx$bars(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!VanillaStyle.on(Modules.HOTBAR, Modules.HOTBAR_HEALTH) || !(Minecraft.getInstance().getCameraEntity() instanceof Player p)) return;
		NyxHud.draw(g, p);
		ci.cancel();
	}

	/** The held item's name, the action bar and titles in Inter. */
	@Inject(method = {"extractSelectedItemName", "extractOverlayMessage", "extractTitle"}, at = @At("HEAD"))
	private void nyx$textOn(CallbackInfo ci) {
		nyx$was = VanillaStyle.active;
		VanillaStyle.active = !VanillaStyle.plain();
	}

	@Inject(method = {"extractSelectedItemName", "extractOverlayMessage", "extractTitle"}, at = @At("RETURN"))
	private void nyx$textOff(CallbackInfo ci) {
		VanillaStyle.active = nyx$was;
	}

	@Inject(method = "extractVignette", at = @At("HEAD"), cancellable = true)
	private void nyx$vignette(CallbackInfo ci) {
		if (Modules.OVERLAYS.enabled() && Modules.NO_VIGNETTE.get()) ci.cancel();
	}

	/** Pumpkin and powder snow frost. */
	@Inject(method = "extractTextureOverlay", at = @At("HEAD"), cancellable = true)
	private void nyx$cover(CallbackInfo ci) {
		if (Modules.OVERLAYS.enabled() && Modules.NO_PUMPKIN.get()) ci.cancel();
	}

	@Inject(method = {"extractPortalOverlay", "extractConfusionOverlay"}, at = @At("HEAD"), cancellable = true)
	private void nyx$swirl(CallbackInfo ci) {
		if (Modules.OVERLAYS.enabled() && Modules.NO_PORTAL.get()) ci.cancel();
	}

	/** Names and damage numbers sit under everything else on the HUD. */
	@Inject(method = "extractCrosshair", at = @At("HEAD"))
	private void nyx$tags(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
		dev.nyxclient.ui.ChunkMarks.icons(g);
		dev.nyxclient.ui.WorldLabels.draw(g);
		WorldTags.draw(g);
	}

	/** Only the cross itself; the attack indicator under it stays vanilla's. */
	@Redirect(method = "extractCrosshair", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V", ordinal = 0))
	private void nyx$crosshair(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier id, int x, int y, int w, int h) {
		if (!Modules.CROSSHAIR.draw(g)) g.blitSprite(pipeline, id, x, y, w, h);
	}

	/** Nyx's effect rows replace the icons in the corner. */
	@Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
	private void nyx$effects(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
		if (dev.nyxclient.module.Modules.EFFECTS.enabled()) ci.cancel();
	}
}
