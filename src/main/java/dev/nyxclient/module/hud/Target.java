package dev.nyxclient.module.hud;

import dev.nyxclient.ui.Lang;
import dev.nyxclient.module.HudModule;
import dev.nyxclient.module.Setting;
import dev.nyxclient.ui.Anim;
import dev.nyxclient.ui.Glass;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.phys.EntityHitResult;
import org.jspecify.annotations.Nullable;

/** Who you are fighting or looking at: health, distance and gear. */
public final class Target extends HudModule {
	private static final float W = 132;
	private static final EquipmentSlot[] GEAR = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private final Setting.Toggle look = add(new Setting.Toggle("look", "Also who you look at", true));
	private final Setting.Toggle gear = add(new Setting.Toggle("gear", "Armor and held items", true));
	private final Setting.Toggle distance = add(new Setting.Toggle("distance", "Distance", true));
	private final Setting.Slider stay = add(new Setting.Slider("stay", "Stay for", 3, 1, 10, 1, " s"));
	private @Nullable LivingEntity shown;
	private long seen;
	private final Anim health = new Anim(10f, 1f, Anim.Kind.HUD), trail = new Anim(3f, 1f, Anim.Kind.HUD), in = new Anim(14f, 0f, Anim.Kind.HUD);

	public Target() {
		super("target", "Target Info", "Health, distance and gear of who you fight", 0.56f, 0.56f, false);
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		LivingEntity hit = Combat.last(), at = look.get() && mc.hitResult instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity l && !l.isInvisible() ? l : null;
		LivingEntity next = hit != null ? hit : at;
		if (next != null) {
			if (next != shown) {
				health.snap(part(next));
				trail.snap(part(next));
			}
			shown = next;
			seen = now;
		}
		if (shown != null && (mc.level == null || shown.level() != mc.level || shown.isRemoved() && now - seen > 600 || now - seen > stay.get() * 1000 + 400)) shown = null;
	}

	@Override
	protected void onDisable() {
		shown = null;
	}

	private static float part(LivingEntity e) {
		return Anim.clamp01(e.getHealth() / Math.max(1, e.getMaxHealth()));
	}

	@Override
	public boolean visible() {
		in.to(shown != null && System.currentTimeMillis() - seen < stay.get() * 1000 ? 1 : 0);
		return shown != null && in.get() > 0.02f;
	}

	@Override
	public float width() {
		return W;
	}

	@Override
	public float height() {
		return gear.get() ? 56 : 38;
	}

	@Override
	public void draw(GuiGraphicsExtractor g, boolean preview) {
		LivingEntity e = shown != null ? shown : preview ? Minecraft.getInstance().player : null;
		float a = preview ? 1 : in.get();
		g.pose().pushMatrix();
		float s = 0.94f + 0.06f * a;
		g.pose().translate(W / 2, height() / 2).scale(s, s).translate(-W / 2, -height() / 2);
		box(g, W, height());
		Glass.fill(g, 7, 7, 24, 24, 5, Anim.white(0.07f * a));
		if (e instanceof AbstractClientPlayer p) PlayerFaceExtractor.extractRenderState(g, p.getSkin(), 9, 9, 20);
		else if (e != null) {
			ItemStack egg = SpawnEggItem.byId(e.getType()).map(ItemStack::new).orElse(ItemStack.EMPTY);
			if (egg.isEmpty()) Text.icon(g, '\ue0ac', 13, 19, 19, Anim.white(0.6f * a));
			else Items.draw(g, egg, 11, 11);
		}
		String name = e == null ? Lang.tr("Target") : e.getName().getString(), far = e == null || !distance.get() || Minecraft.getInstance().player == null ? ""
			: String.format(Locale.ROOT, "%.1f m", e.distanceTo(Minecraft.getInstance().player));
		float fw = far.isEmpty() ? 0 : Text.width(Face.MEDIUM, 7, far, 0) + 6;
		Text.draw(g, Face.SEMIBOLD, 9, Text.fit(Face.SEMIBOLD, 9, name, W - 45 - fw), 37, 8, Anim.white(0.95f * a), 0);
		if (fw > 0) Text.draw(g, Face.MEDIUM, 7, far, W - 8 - fw + 6, 9.5f, Anim.white(0.5f * a), 0);
		float part = e == null ? 0.7f : part(e), bw = W - 45;
		float now = health.to(part).get();
		trail.to(part);
		Glass.fill(g, 37, 22, bw, 4, 2, Anim.white(0.12f * a));
		Glass.fill(g, 37, 22, bw * Math.max(now, trail.get()), 4, 2, Anim.white(0.35f * a));
		if (now > 0.01f) Glass.fill(g, 37, 22, Math.max(4, bw * now), 4, 2, Anim.white(0.95f * a));
		String hp = e == null ? "14 / 20" : number(e.getHealth() + e.getAbsorptionAmount()) + " / " + number(e.getMaxHealth());
		Text.draw(g, Face.MEDIUM, 6.5f, hp, 37, 28.5f, Anim.white(0.55f * a), 0);
		if (gear.get()) {
			float x = 8;
			for (EquipmentSlot slot : GEAR) {
				ItemStack i = e == null ? ItemStack.EMPTY : e.getItemBySlot(slot);
				Glass.fill(g, x - 1, 37, 18, 16, 4, Anim.white(0.04f * a));
				if (!i.isEmpty()) {
					g.pose().pushMatrix();
					g.pose().translate(x + 1, 38).scale(0.875f, 0.875f);
					g.item(i, 0, 0);
					g.pose().popMatrix();
				}
				x += 20;
			}
		}
		g.pose().popMatrix();
	}

	private static String number(float v) {
		return v >= 100 ? String.valueOf(Math.round(v)) : String.format(Locale.ROOT, "%.1f", v).replace(".0", "");
	}
}
