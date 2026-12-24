package dev.nyxclient.module.hud;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.module.HudModule;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Active potion effects as rows with a draining bar. Replaces vanilla's icons, see HudMixin. */
public final class Effects extends HudModule {
	private static final float W = 112, ROW = 26;
	private static final List<MobEffectInstance> SAMPLE = List.of(new MobEffectInstance(MobEffects.SPEED, 1800, 1), new MobEffectInstance(MobEffects.STRENGTH, 900));
	/** The longest time seen for each running effect, so the bar knows what full is. */
	private final Map<Holder<MobEffect>, Integer> full = new HashMap<>();

	public Effects() {
		super("effects", "Potion Effects", "Active effects with the time left", 0.87f, 0.12f, false);
	}

	private static List<MobEffectInstance> active() {
		var p = Minecraft.getInstance().player;
		if (p == null) return List.of();
		List<MobEffectInstance> out = new ArrayList<>(p.getActiveEffects());
		out.removeIf(e -> !e.showIcon());
		out.sort(Comparator.comparing(e -> e.getEffect().value().getDescriptionId()));
		return out;
	}

	private static List<MobEffectInstance> shown() {
		List<MobEffectInstance> a = active();
		return a.isEmpty() ? SAMPLE : a;
	}

	@Override
	public void tick() {
		List<MobEffectInstance> a = active();
		full.keySet().removeIf(k -> a.stream().noneMatch(e -> e.getEffect().equals(k)));
		for (MobEffectInstance e : a) full.merge(e.getEffect(), e.getDuration(), Math::max);
	}

	@Override
	public boolean visible() {
		return !active().isEmpty();
	}

	@Override
	public float width() {
		return W;
	}

	@Override
	public float height() {
		return shown().size() * (ROW + 3) - 3;
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		g.pose().pushMatrix();
		for (MobEffectInstance e : shown()) {
			box(g, W, ROW);
			g.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(e.getEffect()), 5, 4, 18, 18);
			String name = e.getEffect().value().getDisplayName().getString();
			if (e.getAmplifier() >= 1 && e.getAmplifier() <= 9) name += " " + Component.translatable("enchantment.level." + (e.getAmplifier() + 1)).getString();
			int s = e.getDuration() / 20;
			String time = e.isInfiniteDuration() ? Lang.tr("Infinite") : s >= 3600 ? Lang.tr(s / 3600 + "h " + s / 60 % 60 + "m") : String.format("%d:%02d", s / 60, s % 60);
			// The last ten seconds pulse.
			float a = !e.isInfiniteDuration() && s < 10 ? 0.6f + 0.35f * (float) Math.sin(System.currentTimeMillis() / 120.0) : 0.95f;
			float tw = Text.width(Face.MEDIUM, 7f, time, 0);
			Text.draw(g, Face.SEMIBOLD, 7.5f, Text.fit(Face.SEMIBOLD, 7.5f, name, W - 40 - tw), 28, 6, Anim.white(a), 0);
			Text.draw(g, Face.MEDIUM, 7f, time, W - 7 - tw, 6.4f, Anim.white(a * 0.65f), 0);
			float left = e.isInfiniteDuration() ? 1f : Anim.clamp01(e.getDuration() / (float) Math.max(1, full.getOrDefault(e.getEffect(), e.getDuration())));
			Glass.fill(g, 28, 18, W - 35, 2, 1, Anim.white(0.12f));
			Glass.fill(g, 28, 18, Math.max(2, (W - 35) * left), 2, 1, Anim.white(a * 0.9f));
			g.pose().translate(0, ROW + 3);
		}
		g.pose().popMatrix();
	}
}
