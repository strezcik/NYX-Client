package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Health, hunger, armour and air as slim filling bars instead of rows of icons. */
public final class NyxHud {
	private static final char HEART = '\ue0f2', FOOD = '\ue2f6', SHIELD = '\ue158', AIR = '\ue1b0';
	private static final Anim HP = new Anim(10f, 1f, Anim.Kind.HUD), HP_GHOST = new Anim(2.5f, 1f, Anim.Kind.HUD);
	private static final Anim FOOD_A = new Anim(10f, 1f, Anim.Kind.HUD), SAT = new Anim(8f, 1f, Anim.Kind.HUD);
	private static final Anim ARMOR = new Anim(10f, 1f, Anim.Kind.HUD), AIR_A = new Anim(12f, 1f, Anim.Kind.HUD), AIR_SHOW = new Anim(8f, 0f, Anim.Kind.HUD);

	private static final int WHITE = 0xFFFFFF, RED = 0xFF3B3B, GOLD = 0xFFD24A, AMBER = 0xFFA63D;

	private NyxHud() {
	}

	/** Green while healthy, through yellow at half to red. */
	private static int health(float part) {
		return part > 0.5f ? ARGB.srgbLerp(Anim.clamp01((part - 0.5f) / 0.35f), 0xFFD83D, 0x4FE07A) : ARGB.srgbLerp(Anim.clamp01((part - 0.2f) / 0.3f), RED, 0xFFD83D);
	}

	public static void draw(GuiGraphicsExtractor g, Player p) {
		int xl = g.guiWidth() / 2 - 91, xr = g.guiWidth() / 2 + 91, y = g.guiHeight() - 39;
		float max = Math.max(1f, p.getMaxHealth()), absorb = p.getAbsorptionAmount(), total = max + absorb;
		float hp = HP.to(p.getHealth() / total).get();
		// The lost part lingers and drains slowly after a hit; a heal shows at once.
		float cur = p.getHealth() / total;
		float ghost = HP_GHOST.get() < cur ? HP_GHOST.snap(cur).get() : HP_GHOST.to(cur).get();
		float part = p.getHealth() / max;
		boolean color = Modules.BARS.enabled(), danger = part <= (color ? Modules.BARS_LOW.get() / 100f : 0.25f);
		float low = danger ? 0.7f + 0.3f * (float) Math.sin(Sky.seconds() * 9f) : 1f;
		int hue = color ? health(part) : WHITE;
		row(g, xl, y, false, HEART, Math.max(p.getHealth() > 0 ? 1 : 0, Math.round(p.getHealth())) + "", low, hue, danger);
		float bx = xl + 22, bw = 59;
		if (color && danger) Glass.glow(g, bx, y + 2, bw, 5, 2.5f, 9, Anim.alpha(0.75f * low) << 24 | RED);
		track(g, bx, y + 2, bw, 5);
		// On a colored bar the part just lost is bright white, so every hit shows.
		fill(g, bx, y + 2, bw * Math.max(hp, ghost), 5, color ? 0.85f : 0.3f, WHITE);
		fill(g, bx, y + 2, bw * hp, 5, color ? 0.95f : 0.92f * low, hue);
		if (absorb > 0) fill(g, bx + bw * (p.getHealth() / total), y + 2, bw * (absorb / total), 5, color ? 0.95f : 0.5f, color ? GOLD : WHITE);

		int armor = p.getArmorValue();
		float a = ARMOR.to(armor / 20f).get();
		if (armor > 0 || a > 0.01f) {
			Text.icon(g, SHIELD, 6, xl + 4, y - 4.5f, Anim.white(0.75f));
			track(g, bx, y - 6, bw, 3);
			fill(g, bx, y - 6, bw * a, 3, 0.8f, WHITE);
		}

		boolean riding = p.getVehicle() instanceof LivingEntity v && v.showVehicleHealth();
		if (!riding) {
			var food = p.getFoodData();
			float f = FOOD_A.to(food.getFoodLevel() / 20f).get();
			float sat = SAT.to(Math.min(food.getSaturationLevel(), food.getFoodLevel()) / 20f).get();
			float hungry = p.hasEffect(MobEffects.HUNGER) ? 0.5f : 1f;
			// From 6 down the player can't sprint any more.
			boolean starving = color && food.getFoodLevel() <= 6;
			int foodHue = !color ? WHITE : starving ? RED : AMBER;
			row(g, xr - 81, y, true, FOOD, food.getFoodLevel() + "", hungry, foodHue, starving);
			float fx = xr - 81;
			track(g, fx, y + 2, bw, 5);
			// Fills from the right, mirroring health.
			fill(g, fx + bw * (1 - f), y + 2, bw * f, 5, 0.92f * hungry, foodHue);
			if (sat > 0.01f) fill(g, fx + bw * (1 - sat), y + 5.5f, bw * sat, 1.5f, color ? 0.6f : 0.35f, color ? 0xFFF1C9 : WHITE);
		}

		int maxAir = p.getMaxAirSupply();
		int air = Math.clamp(p.getAirSupply(), 0, maxAir);
		float show = AIR_SHOW.to(p.isEyeInFluid(FluidTags.WATER) || air < maxAir ? 1f : 0f).get();
		if (show > 0.01f) {
			float ar = AIR_A.to(air / (float) maxAir).get();
			float ay = y - (riding ? 0 : 8);
			Text.icon(g, AIR, 6, xr - 4, ay + 1.5f, Anim.white(0.75f * show));
			track(g, xr - 81, ay, bw, 3, show);
			fill(g, xr - 81 + bw * (1 - ar), ay, bw * ar, 3, 0.8f * show, color ? 0x6CC4FF : WHITE);
		}
	}

	/** The icon and the number at the outer end of a bar. */
	private static void row(GuiGraphicsExtractor g, float x0, float y, boolean right, char icon, String value, float alpha, int rgb, boolean warn) {
		float iconX = right ? x0 + 81 - 4 : x0 + 4;
		Text.icon(g, icon, 8, iconX, y + 4.5f, Anim.alpha(0.5f + 0.4f * alpha) << 24 | rgb);
		float w = Text.width(Face.SEMIBOLD, 7.5f, value, 0);
		float tx = right ? x0 + 81 - 10 - w : x0 + 10;
		Text.draw(g, Face.SEMIBOLD, 7.5f, value, tx, y, Anim.white(warn ? 1f : 0.85f), 0);
	}

	private static void track(GuiGraphicsExtractor g, float x, float y, float w, float h) {
		track(g, x, y, w, h, 1f);
	}

	private static void track(GuiGraphicsExtractor g, float x, float y, float w, float h, float a) {
		Glass.fill(g, x - 1, y - 1, w + 2, h + 2, (h + 2) / 2f, Anim.alpha(0.45f * a) << 24 | 0x0B0B0E);
		Glass.fill(g, x, y, w, h, h / 2f, Anim.white(0.1f * a));
	}

	private static void fill(GuiGraphicsExtractor g, float x, float y, float w, float h, float a, int rgb) {
		if (w < 0.5f) return;
		Glass.fill(g, x, y, w, h, Math.min(h, w) / 2f, Anim.alpha(Anim.clamp01(a)) << 24 | rgb);
	}
}
