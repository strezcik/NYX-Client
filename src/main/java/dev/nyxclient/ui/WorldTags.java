package dev.nyxclient.ui;

import dev.nyxclient.module.Modules;
import dev.nyxclient.ui.text.Face;
import dev.nyxclient.ui.text.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Nametags and damage numbers: HUD drawing placed on things in the world. */
public final class WorldTags {
	private record Name(Entity entity, Vec3 pos, Component name, @Nullable Component below, double distance) {
	}

	private record Damage(Vec3 pos, String text, boolean heal, float side, long at) {
	}

	private static final long DAMAGE_MS = 900;
	private static final List<Name> NAMES = new ArrayList<>();
	private static final List<Damage> DAMAGE = new ArrayList<>();
	private static final Map<LivingEntity, Float> HEALTH = new WeakHashMap<>();

	/** Nyx+: every name, through walls, also of those who sneak. */
	public static boolean far;

	private WorldTags() {
	}

	/** Called while the level is prepared, for every name vanilla would have shown. */
	public static void name(Entity e, Vec3 pos, Component name, @Nullable Component below, double distance) {
		NAMES.add(new Name(e, pos, name, below, distance));
	}

	/** Before the level is prepared: a frame without HUD would otherwise pile names up. */
	public static void clearNames() {
		NAMES.clear();
	}

	/** Spots health changes nearby; the server tells clients everyone's health. */
	public static void tick(Minecraft mc) {
		if (!Modules.DAMAGE.enabled() || mc.level == null || mc.player == null) {
			HEALTH.clear();
			DAMAGE.clear();
			return;
		}
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof LivingEntity l) || e == mc.player || e.distanceToSqr(mc.player) > 32 * 32) continue;
			float now = l.getHealth();
			Float before = HEALTH.put(l, now);
			if (before == null || Math.abs(now - before) < 0.05f) continue;
			boolean heal = now > before;
			if (heal && !Modules.DAMAGE_HEAL.get()) continue;
			float d = Math.abs(now - before);
			String text = (heal ? "+" : "") + (d >= 10 || d == Math.round(d) ? String.valueOf(Math.round(d)) : String.format(java.util.Locale.ROOT, "%.1f", d));
			DAMAGE.add(new Damage(e.position().add(0, e.getBbHeight() * 0.8, 0), text, heal, (float) (Math.random() * 2 - 1), System.currentTimeMillis()));
		}
	}

	public static void draw(GuiGraphicsExtractor g) {
		if (NAMES.isEmpty() && DAMAGE.isEmpty()) return;
		WorldView.begin();
		NAMES.sort(Comparator.comparingDouble(Name::distance).reversed());
		for (Name n : NAMES) drawName(g, n);
		long now = System.currentTimeMillis();
		DAMAGE.removeIf(d -> now - d.at > DAMAGE_MS);
		for (Damage d : DAMAGE) drawDamage(g, d, (now - d.at) / (float) DAMAGE_MS);
	}

	private static void drawDamage(GuiGraphicsExtractor g, Damage d, float t) {
		WorldView.Spot s = WorldView.project(d.pos);
		if (s == null) return;
		float out = 1 - (1 - t) * (1 - t), size = Modules.DAMAGE_SIZE.get() * (t < 0.12f ? 0.6f + 0.4f * t / 0.12f : 1f);
		float a = t > 0.6f ? 1 - (t - 0.6f) / 0.4f : 1f;
		float k = Math.clamp(s.scale() / 60f, 0.6f, 1.6f);
		g.pose().pushMatrix();
		g.pose().translate(s.x() + d.side * 14 * out * k, s.y() - 18 * out * k);
		g.pose().scale(k, k);
		float w = Text.width(Face.SEMIBOLD, size, d.text, 0);
		Text.draw(g, Face.SEMIBOLD, size, d.text, -w / 2f + 0.6f, 0.6f, Anim.alpha(a * 0.6f) << 24, 0);
		Text.draw(g, Face.SEMIBOLD, size, d.text, -w / 2f, 0, d.heal ? Anim.white(a * 0.6f) : Palette.argb(Modules.DAMAGE_COLOR, a), 0);
		g.pose().popMatrix();
	}

	private static void drawName(GuiGraphicsExtractor g, Name n) {
		WorldView.Spot s = WorldView.project(n.pos);
		if (s == null) return;
		Minecraft mc = Minecraft.getInstance();
		// Like vanilla: sneaking players hide behind walls, others show through them faintly.
		boolean seen = mc.player == null || n.entity == mc.player || mc.player.hasLineOfSight(n.entity);
		if (!seen && !far && n.entity.isDiscrete()) return;
		float a = seen || far ? 1f : 0.45f;
		String extra = extra(mc, n.entity);
		boolean was = VanillaStyle.active;
		VanillaStyle.active = true;
		float nw = mc.font.width(n.name), ew = extra.isEmpty() ? 0 : Text.width(Face.MEDIUM, 6.5f, extra, 0) + 5;
		float w = nw + ew + 8, h = 12;
		float k = Math.clamp(s.scale() * 0.025f, 0.55f, 1.6f) * Modules.TAGS_SIZE.get();
		g.pose().pushMatrix();
		g.pose().translate(s.x(), s.y());
		g.pose().scale(k, k);
		g.pose().translate(-w / 2f, -h);
		if (Modules.TAGS_GLASS.get()) {
			Glass.fill(g, 0, 0, w, h, 4, Anim.alpha(0.6f * a) << 24 | 0x0B0B0E);
			Glass.stroke(g, 0, 0, w, h, 4, Anim.white(0.12f * a));
		}
		g.text(mc.font, n.name, 4, 2, Anim.white(a), false);
		if (ew > 0) Text.draw(g, Face.MEDIUM, 6.5f, extra, 4 + nw + 5, 2.6f, Anim.white(0.6f * a), 0);
		if (n.below != null) g.centeredText(mc.font, n.below, Math.round(w / 2f), 14, Anim.white(0.8f * a));
		g.pose().popMatrix();
		VanillaStyle.active = was;
	}

	private static String extra(Minecraft mc, Entity e) {
		StringBuilder b = new StringBuilder(Modules.FRIENDS.is(e) ? Lang.tr("friend") : "");
		if (Modules.TAGS_HEALTH.get() && e instanceof LivingEntity l) b.append(b.isEmpty() ? "" : "  ").append(Lang.tr((int) Math.ceil(l.getHealth() + l.getAbsorptionAmount()) + " hp"));
		if (Modules.TAGS_PING.get() && e instanceof Player && mc.getConnection() != null) {
			var info = mc.getConnection().getPlayerInfo(e.getUUID());
			if (info != null && info.getLatency() > 0) b.append(b.isEmpty() ? "" : "  ").append(info.getLatency()).append(" ms");
		}
		return b.toString();
	}
}
