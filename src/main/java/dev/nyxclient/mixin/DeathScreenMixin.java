package dev.nyxclient.mixin;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.CoordSpoof;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.VanillaStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import dev.nyxclient.ui.Ui;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DeathScreen.class)
abstract class DeathScreenMixin extends Screen {
	@Shadow
	private int delayTicker;
	@Shadow
	@Final
	private @Nullable Component causeOfDeath;
	@Shadow
	@Final
	private LocalPlayer player;
	@Unique
	private final Anim nyx$in = new Anim(5f, 0f, Anim.Kind.OPEN).to(1f);

	protected DeathScreenMixin(Component title) {
		super(title);
	}

	/** Blurred and dark instead of red. */
	@Redirect(method = "extractDeathBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fillGradient(IIIIII)V"))
	private static void nyx$veil(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int top, int bottom) {
		if (!VanillaStyle.menu(Modules.MENU_DEATH)) {
			g.fillGradient(x0, y0, x1, y1, top, bottom);
			return;
		}
		if (Minecraft.getInstance().options.getMenuBackgroundBlurriness() >= 1f) g.blurBeforeThisStratum();
		g.fill(x0, y0, x1, y1, 0xA8050507);
	}

	/** Title, cause, where it happened, and a line that fills until the buttons work. */
	@Redirect(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/DeathScreen;visitText(Lnet/minecraft/client/gui/ActiveTextCollector;)V"))
	private void nyx$text(DeathScreen self, ActiveTextCollector out, GuiGraphicsExtractor g, int mx, int my, float a) {
		if (!VanillaStyle.menu(Modules.MENU_DEATH)) {
			visitText(out);
			return;
		}
		float t = nyx$in.get(), k = Ui.k(), cx = width / 2f / k, y = (height / 4f + 72) / k;
		Ui.push(g);
		nyx$line(g, Face.DISPLAY_BOLD, 34, title.getString(), cx, y - 84 + (1f - t) * 8f, t);
		if (causeOfDeath != null) nyx$line(g, Face.MEDIUM, 12, causeOfDeath.getString(), cx, y - 40, t * 0.9f);
		String where = CoordSpoof.x(player.getBlockX()) + "  " + player.getBlockY() + "  " + CoordSpoof.z(player.getBlockZ()) + "   \u00b7   " + dev.nyxclient.ui.Lang.tr("score " + player.getScore());
		nyx$line(g, Face.MEDIUM, 10, where, cx, y - 22, t * 0.5f);
		float ready = Anim.clamp01((delayTicker + a) / 20f);
		if (ready < 1f) VanillaStyle.bar(g, cx - 60, y - 5, 120, 2, ready, t);
		g.pose().popMatrix();
	}

	@Shadow
	protected abstract void visitText(ActiveTextCollector output);

	@Unique
	private static void nyx$line(GuiGraphicsExtractor g, Face face, float size, String s, float cx, float y, float a) {
		Text.draw(g, face, size, s, cx - Text.width(face, size, s, 0) / 2f, y, Anim.white(a), 0);
	}
}
