package dev.nyxclient.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.nyxclient.Nyx;
import dev.nyxclient.module.Modules;
import dev.nyxclient.module.Setting;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector3f;

/** Horns, masks and wings worn by your own player model. Only you see them. */
public final class Accessories extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final Identifier WHITE = Identifier.fromNamespaceAndPath(Nyx.ID, "textures/white.png");
	private static final int BRIGHT = 0xF000F0;
	private static final Map<String, Item> ITEMS = new HashMap<>();

	/** The parts of one accessory: lit like the player, glowing, and the light around it, which stays white. */
	private static final class Item {
		final Shape solid = new Shape(), glow = new Shape(), shine = new Shape();
	}

	public Accessories(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
		var player = Minecraft.getInstance().player;
		if (state.id != Cosmetics.PREVIEW && (!Modules.COSMETICS.enabled() || player == null || state.id != player.getId()) || state.isInvisible || state.isSpectator) return;
		float time = state.ageInTicks / 20f;
		String head = Modules.HEAD_WEAR.get(), face = Modules.FACE_WEAR.get(), wings = Modules.WING_STYLE.get();
		if (!head.equals("Off") || !face.equals("Off")) {
			pose.pushPose();
			getParentModel().root().translateAndRotate(pose);
			getParentModel().head.translateAndRotate(pose);
			if (!face.equals("Off")) part(pose, out, light, face, Modules.FACE_LOOK, 0, 1, false);
			// Sits on top of a helmet instead of inside it.
			if (!state.headEquipment.isEmpty()) pose.translate(0, -1 / 16f, 0);
			if (head.equals("Halo")) {
				pose.translate(0, (float) Math.sin(time * 1.6) * 0.02f, 0);
				pose.rotate(Axis.XP.rotationDegrees(-7));
			}
			if (!head.equals("Off")) part(pose, out, light, head, Modules.HEAD_LOOK, 0, 1, false);
			pose.popPose();
		}
		if (wings.equals("Off") || state.isFallFlying || state.chestEquipment.has(DataComponents.GLIDER)) return;
		boolean preview = state.id == Cosmetics.PREVIEW;
		if (!preview) {
			boolean airborne = !player.onGround() && !player.isPassenger();
			float speed = airborne ? 8 : 1.4f, reach = airborne ? 0.5f : 0.1f;
			beat += (time - beatAt) * speed;
			beatAt = time;
			reachNow += (reach - reachNow) * 0.08f;
		}
		float flap = (float) Math.sin(preview ? time * 1.4f : beat), wide = preview ? 0.1f : reachNow, late = (float) Math.sin((preview ? time * 1.4f : beat) - 0.9);
		pose.pushPose();
		getParentModel().root().translateAndRotate(pose);
		getParentModel().body.translateAndRotate(pose);
		// Out through a cape instead of under it.
		pose.translate(0, 3 / 16f, (state.chestEquipment.isEmpty() ? 2.3f : 3.3f) / 16f + (state.showCape && state.skin.cape() != null ? 1.1f / 16f : 0));
		for (int side = -1; side <= 1; side += 2) {
			pose.pushPose();
			pose.translate(side * 0.8f / 16f, 0, 0);
			pose.rotate(Axis.YP.rotation(-side * (0.42f + flap * wide)));
			pose.scale(side, 1, 1);
			part(pose, out, light, wings, Modules.WING_LOOK, 0.25f + late * wide * 0.9f, 14, side < 0);
			pose.popPose();
		}
		pose.popPose();
	}

	private static float beat, beatAt, reachNow;

	private static void part(PoseStack pose, SubmitNodeCollector out, int light, String name, Setting.Choice look, float bend, float span, boolean mirrored) {
		Item item = ITEMS.computeIfAbsent(name, Accessories::build);
		boolean clear = look.get().equals("Clear");
		// Pure black would hide every edge.
		int rgb = look.get().equals("Black") ? 0xFF1C1C20 : 0xFFFFFFFF;
		float alpha = clear ? 0.34f : 1;
		if (!item.solid.empty()) {
			SubmitNodeCollector.CustomGeometryRenderer solid = (p, v) -> item.solid.draw(p, v, rgb, alpha, light, bend, span, mirrored, !clear || span > 1);
			if (clear) seeThrough(pose, out, RenderTypes.entityTranslucentCull(WHITE), solid);
			else out.submitCustomGeometry(pose, RenderTypes.entityCutoutCull(WHITE), solid);
		}
		if (!item.glow.empty()) seeThrough(pose, out, RenderTypes.entityTranslucentEmissive(WHITE), (p, v) -> item.glow.draw(p, v, rgb, alpha, BRIGHT, bend, span, mirrored, false));
		if (!item.shine.empty()) seeThrough(pose, out, RenderTypes.entityTranslucentEmissive(WHITE), (p, v) -> item.shine.draw(p, v, 0xFFFFFFFF, 1, BRIGHT, bend, span, mirrored, false));
	}

	/** After water and glass, which would leave a hole behind it otherwise; before them when the water lies in between. */
	private static void seeThrough(PoseStack pose, SubmitNodeCollector out, RenderType type, SubmitNodeCollector.CustomGeometryRenderer what) {
		Minecraft mc = Minecraft.getInstance();
		boolean apart = mc.player.isUnderWater() != (mc.gameRenderer.mainCamera().getFluidInCamera() == FogType.WATER);
		if (out instanceof SubmitNodeStorage nodes && !apart) nodes.order(0).afterTerrain.submit(new CustomFeatureRenderer.Submit(pose.last().copy(), type, what));
		else out.submitCustomGeometry(pose, apart ? BEHIND : type, what);
	}

	/** Leaves no depth, so the water drawn after it isn't cut out. */
	private static final RenderType BEHIND = RenderType.create("nyx_behind_water", RenderSetup.builder(RenderPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
		.withLocation(Identifier.fromNamespaceAndPath(Nyx.ID, "pipeline/behind_water")).withShaderDefine("ALPHA_CUTOUT", 0.1f).withBindGroupLayout(BindGroupLayouts.SAMPLER1)
		.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT)).withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false)).build()))
		.setOitPipelines(RenderPipelines.OIT_ENTITY_CULL).withTexture("Sampler0", WHITE).useLightmap().useOverlay().sortOnUpload().createRenderSetup());

	// ---- shapes; the head is the cube from -4 to 4 with its top at 8 ----

	private static Item build(String name) {
		Item i = new Item();
		switch (name) {
			case "Halo" -> {
				i.glow.ring(0, 11.4f, 0, 4.3f, 0.42f, true, 1.25f, 1);
				i.shine.ring(0, 11.4f, 0, 4.3f, 0.95f, true, 1, 0.16f);
				i.shine.ring(0, 11.4f, 0, 4.3f, 1.6f, true, 1, 0.07f);
			}
			case "Demon horns" -> horns(i.solid, false);
			case "Devil horns" -> horns(i.solid, true);
			case "Ram horns" -> ram(i.solid);
			case "Spiked crown" -> crown(i.solid);
			case "Oni mask" -> oni(i);
			case "Skull mask" -> skull(i);
			case "Gas mask" -> gas(i);
			case "Respirator" -> respirator(i);
			case "Visor" -> visor(i);
			case "Angel" -> angel(i.solid);
			case "Dragon" -> dragon(i.solid);
			default -> { }
		}
		return i;
	}

	/** Points along a curve with rings of growth: ridges that stand out and fade towards the tip. */
	private static void horn(Shape s, int n, float thick, float ridges, float depth, java.util.function.Function<Float, Vector3f> at) {
		float[] path = new float[n * 4];
		for (int k = 0; k < n; k++) {
			float t = k / (n - 1f);
			Vector3f p = at.apply(t);
			float ring = (float) Math.pow(Math.abs(Math.sin(t * ridges * Math.PI)), 0.6);
			path[k * 4] = p.x;
			path[k * 4 + 1] = p.y;
			path[k * 4 + 2] = p.z;
			path[k * 4 + 3] = Math.max(0.01f, thick * (float) Math.pow(1 - t, 0.75) * (1 - depth * (1 - ring) * Math.max(0, 1 - t * 1.25f)));
		}
		s.tube(16, 0.95f, 1, path);
	}

	/** Sweeping back over the head and up again, with two small ones in front; the devil's stand up and curl in. */
	private static void horns(Shape s, boolean devil) {
		for (int d = -1; d <= 1; d += 2) {
			int side = d;
			if (devil) {
				horn(s, 70, 1.35f, 13, 0.2f, t -> new Vector3f(side * (2.9f + 3.4f * (float) Math.sin(t * 2.5) - 0.7f * t * t * t), 7.2f + 8.6f * t, -2.2f - 1.9f * (float) Math.sin(t * Math.PI * 0.9)));
			} else {
				horn(s, 80, 1.5f, 16, 0.22f, t -> new Vector3f(side * (3 + 3.2f * (float) Math.sin(t * 1.9)), 7.1f + 3.6f * (float) Math.sin(t * 1.7) + 4.6f * t * t * t, -2.4f + 10.5f * t - 2.2f * t * t * t));
				horn(s, 36, 0.62f, 6, 0.15f, t -> new Vector3f(side * (1.5f + 0.9f * (float) Math.sin(t * 2)), 7.3f + 3.1f * t, -3.7f - 1.3f * (float) Math.sin(t * 2.4)));
			}
			// Where it grows out of the head.
			s.ball(side * (devil ? 2.9f : 3), 7.4f, devil ? -2.2f : -2.3f, 1.55f, 0.75f);
		}
	}

	/** A heavy spiral beside each ear. */
	private static void ram(Shape s) {
		for (int d = -1; d <= 1; d += 2) {
			int side = d;
			horn(s, 110, 1.75f, 24, 0.2f, t -> {
				double a = 1.9 - t * 7.3;
				float r = 3.5f * (1 - 0.62f * t);
				return new Vector3f(side * (4.1f + 2.4f * t * (float) Math.sqrt(t) + 0.9f * (float) Math.sin(t * Math.PI)), 5.2f + r * (float) Math.sin(a) - 0.6f * t, 0.9f - r * (float) Math.cos(a) - 0.6f * t);
			});
		}
	}

	/** A dark iron ring with long thorns, taller in front. */
	private static void crown(Shape s) {
		int n = 64;
		float[][] ring = {{4.75f, 7.1f}, {5.1f, 7.2f}, {5.1f, 8.1f}, {4.85f, 8.25f}, {4.65f, 8.1f}, {4.65f, 7.2f}, {4.75f, 7.1f}};
		float[] profile = new float[ring.length * 2];
		for (int i = 0; i < ring.length; i++) {
			profile[i * 2] = ring[i][0] + 0.55f;
			profile[i * 2 + 1] = ring[i][1];
		}
		s.lathe(n, 0.9f, profile);
		for (int k = 0; k < 14; k++) {
			double a = Math.PI * 2 * k / 14 - Math.PI / 2;
			float x = (float) Math.cos(a), z = (float) Math.sin(a), front = (float) Math.pow(Math.max(0, -z), 2);
			float h = (k % 2 == 0 ? 3.4f : 1.9f) + 2.4f * front * (k % 2 == 0 ? 1 : 0.4f);
			s.tube(4, 1, 1, x * 5.4f, 7.6f, z * 5.4f, 0.62f, x * 5.55f, 8.6f, z * 5.55f, 0.5f, x * (5.6f + h * 0.1f), 8.2f + h, z * (5.6f + h * 0.1f), 0.01f);
			s.ball(x * 5.62f, 7.65f, z * 5.62f, 0.24f, 1.25f);
		}
	}

	// ---- masks; s runs sideways around the head, y up, the eyes are at 4 ----

	private static float bump(float x, float y, float rx, float ry) {
		return (float) Math.exp(-(x * x / (rx * rx) + y * y / (ry * ry)));
	}

	/** Distance from a line between two points, as a soft ridge of this half width. */
	private static float ridge(float x, float y, float x0, float y0, float x1, float y1, float w) {
		float dx = x1 - x0, dy = y1 - y0, t = Math.clamp(((x - x0) * dx + (y - y0) * dy) / (dx * dx + dy * dy), 0, 1);
		float ex = x - x0 - dx * t, ey = y - y0 - dy * t;
		return (float) Math.exp(-(ex * ex + ey * ey) / (w * w));
	}

	private static float step(float v, float from, float to) {
		float t = Math.clamp((v - from) / (to - from), 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** 1 inside a slanted almond, 0 outside. */
	private static float eye(float a, float y, float x0, float y0, float w, float h, float slant) {
		float u = (a - x0) / w, v = (y - y0 - (a - x0) * slant) / h;
		return 1 - step(Math.abs(u) * Math.abs(u) + Math.abs(v), 0.8f, 1.05f);
	}

	/** A strap around the back of the head, to this far from the middle of the face. */
	private static void strap(Shape s, float y, float h, float back, float shade, float to) {
		int n = 44;
		Vector3f[][] p = new Vector3f[5][n + 1];
		float[][] sh = new float[5][n + 1];
		float[] up = {-1, 1, 1, -1, -1}, out = {0.28f, 0.28f, 0, 0, 0.28f};
		for (int c = 0; c <= n; c++) {
			float t = c / (float) n, side = t * 2 - 1, r = 4.62f;
			// From the front, along one side, around the back and along the other.
			float walk = side * (8 + 2 * r - to + 1.24f), a = Math.abs(walk), x, z;
			if (a < 4) {
				x = walk;
				z = r;
			} else if (a < 4 + 2 * r) {
				x = Math.signum(walk) * r;
				z = r - (a - 4);
			} else {
				x = Math.signum(walk) * (r - (a - 4 - 2 * r));
				z = -r;
			}
			boolean flank = a >= 4 && a < 4 + 2 * r;
			float yy = y + back * step(z, -3, 4.5f);
			for (int k = 0; k < 5; k++) {
				float o = out[k], cx = flank ? Math.signum(walk) : 0, cz = flank ? 0 : a < 4 ? 1 : -1;
				p[k][c] = new Vector3f(x + cx * o, yy + up[k] * h, z + cz * o);
				sh[k][c] = shade;
			}
		}
		s.grid(p, sh, 1);
	}

	/** A round part looking forwards from the face: rows of distance from the face and radius. */
	private static void turned(Shape s, float x, float y, float z, float dx, float dy, float dz, float shade, float... profile) {
		Vector3f dir = new Vector3f(dx, dy, dz).normalize(), u = new Vector3f(dir).cross(0, 1, 0).normalize(), v = new Vector3f(u).cross(dir);
		int rows = profile.length / 2, n = 32;
		Vector3f[][] p = new Vector3f[rows][n + 1];
		float[][] sh = new float[rows][n + 1];
		for (int r = 0; r < rows; r++) {
			for (int c = 0; c <= n; c++) {
				double a = Math.PI * 2 * (c % n) / n;
				float rad = profile[r * 2 + 1];
				p[r][c] = new Vector3f(x, y, z).add(new Vector3f(dir).mul(profile[r * 2])).add(new Vector3f(u).mul((float) Math.cos(a) * rad)).add(new Vector3f(v).mul((float) Math.sin(a) * rad));
				sh[r][c] = shade;
			}
		}
		s.grid(p, sh, 1);
	}

	/** How far a mask reaches to the sides at each height: cheeks, temples and a chin, as narrow as a real one. */
	private static final Shape.At ONI = (s, y) -> face(y, 2.0f, 3.65f, 3.2f), SKULL = (s, y) -> face(y, 2.15f, 3.8f, 3.3f), GAS = (s, y) -> face(y, 2.5f, 3.95f, 3.5f),
		HALF = (s, y) -> 2.15f + 1.0f * step(y, -1.2f, 1.6f) - 0.9f * step(y, 1.8f, 4);

	private static float face(float y, float chin, float cheeks, float brow) {
		return chin + (cheeks - chin) * (float) Math.sqrt(step(y, -2, 4.6f)) - (cheeks - brow) * step(y, 5, 8.4f);
	}

	/** Where something drawn for the full width lands on a narrow mask. */
	private static float fit(Shape.At wide, float x, float y) {
		return x * wide.get(0, y) / 4.9f;
	}

	private static void oni(Item i) {
		Shape.At relief = (s, y) -> {
			float a = Math.abs(s), mouth = y - (1.35f + 0.1f * a * a);
			float out = 0.25f;
			out += 1.15f * ridge(a, y, 0.75f, 4.75f, 3.5f, 6.5f, 0.75f);
			out += 0.35f * ridge(a, y, 0.5f, 5.6f, 2.2f, 7.3f, 0.35f) + 0.3f * ridge(a, y, 0, 5.6f, 0, 7.4f, 0.4f);
			out += 1.25f * bump(s, y - 3.35f, 0.62f, 0.95f) + 0.75f * bump(a - 0.8f, y - 3.05f, 0.42f, 0.42f) + 0.5f * ridge(a, y, 0, 3.4f, 0.1f, 5.2f, 0.5f);
			out += 0.85f * bump(a - 2.9f, y - 3.0f, 1.15f, 0.75f);
			out += 0.45f * ridge(a, y, 1.1f, 2.9f, 3.2f, 1.2f, 0.35f);
			out += 0.75f * bump(s, y + 0.5f, 1.3f, 0.75f);
			out -= 0.75f * eye(a, y, 1.95f, 4.25f, 1.15f, 0.55f, 0.32f);
			if (a < 3.1f) out += 0.4f * (float) Math.exp(-Math.pow(Math.abs(mouth) - 0.85f, 2) / 0.06) - 0.6f * (1 - step(Math.abs(mouth), 0.45f, 0.7f)) * (1 - step(a, 2.6f, 3));
			return out;
		};
		i.solid.mask(96, 80, 4.9f, ONI, (s, y) -> -1.25f + 0.085f * s * s, (s, y) -> 7.9f - 0.035f * s * s, relief, (s, y) -> {
			float a = Math.abs(s), mouth = y - (1.35f + 0.1f * a * a);
			float dark = Math.max(eye(a, y, 1.95f, 4.25f, 1.1f, 0.5f, 0.32f), (1 - step(Math.abs(mouth), 0.5f, 0.68f)) * (1 - step(a, 2.6f, 2.95f)));
			float lines = Math.max(0.5f * ridge(a, y, 1.2f, 5.9f, 2.9f, 7.2f, 0.14f), 0.45f * ridge(a, y, 3.6f, 4.2f, 4.9f, 5.3f, 0.16f));
			return Math.max(0.02f, 0.95f * (1 - dark) * (1 - lines));
		});
		for (int d = -1; d <= 1; d += 2) {
			int side = d;
			horn(i.solid, 50, 0.62f, 9, 0.2f, t -> new Vector3f(side * (1.7f + 1.3f * (float) Math.sin(t * 2.2)), 7 + 4.4f * t, -5.1f - 1.7f * (float) Math.sin(t * 2.3)));
			glint(i.shine, side * fit(ONI, 1.95f, 4.2f), 4.2f, 0.28f, 0.2f, side * 0.36f);
			// Tusks up from below, fangs down from above, small teeth between.
			tooth(i.solid, side * fit(ONI, 2.25f, 1.2f), 1.2f, 1.75f, 0.28f);
			tooth(i.solid, side * fit(ONI, 1.55f, 2.2f), 2.2f, -1.15f, 0.22f);
			for (int k = 0; k < 3; k++) {
				float x = side * (0.25f + 0.45f * k), up = 0.1f * x * x;
				tooth(i.solid, fit(ONI, x, 2), 2.02f + up, -0.62f, 0.15f);
				tooth(i.solid, fit(ONI, x, 0.75f), 0.75f + up, 0.5f, 0.14f);
			}
		}
		strap(i.solid, 4.9f, 0.16f, 0.5f, 0.5f, 3.3f);
	}

	private static void tooth(Shape s, float x, float y, float length, float r) {
		Vector3f p = Shape.around(x, y, 0.42f);
		s.tube(8, 1.85f, 1, p.x, p.y, p.z, r * 0.8f, p.x, p.y + length * 0.3f, p.z - 0.12f, r, p.x, p.y + length * 0.75f, p.z - 0.18f, r * 0.6f, p.x, p.y + length, p.z - 0.16f, 0.01f);
	}

	/** A small burning eye inside a dark socket. */
	private static void glint(Shape s, float x, float y, float w, float h, float slant) {
		for (int layer = 0; layer < 3; layer++) {
			float k = 1 + layer * 0.8f;
			int n = 20;
			Vector3f mid = new Vector3f(x, y, -5.16f - layer * 0.02f), last = null;
			for (int c = 0; c <= n; c++) {
				double a = Math.PI * 2 * (c % n) / n;
				float px = (float) Math.cos(a) * w * k;
				Vector3f at = new Vector3f(x + px, y + (float) Math.sin(a) * h * k + px * slant, mid.z);
				if (last != null) s.quad(mid, at, last, mid, 1, layer == 0 ? 1 : layer == 1 ? 0.22f : 0.1f);
				last = at;
			}
		}
	}

	private static void skull(Item i) {
		Shape.At relief = (s, y) -> {
			float a = Math.abs(s);
			float out = 0.35f + 0.55f * ridge(a, y, 0.9f, 5.55f, 3.1f, 5.5f, 0.6f) + 0.75f * ridge(a, y, 2.5f, 2.75f, 4.8f, 3.4f, 0.65f);
			out -= 1.0f * eye(a, y, 2, 4.3f, 1.45f, 1.3f, -0.1f);
			out -= 0.7f * (1 - step(Math.abs(s) * 1.6f + Math.abs(y - 2.75f) * 0.9f, 0.65f, 1));
			out -= 0.55f * bump(a - 3.5f, y - 1.3f, 0.9f, 0.9f);
			if (y < 2.1f) out += 0.25f * step(2.1f - y, 0, 0.3f) * (0.35f + 0.65f * (float) Math.pow(Math.abs(Math.cos(a * Math.PI / 0.82)), 0.5)) * (1 - step(a, 2.6f, 3.1f));
			out += 0.5f * bump(s, y + 0.6f, 1.6f, 0.6f);
			return out;
		};
		i.solid.mask(100, 84, 4.9f, SKULL, (s, y) -> -1.1f + 0.06f * s * s, (s, y) -> 8.35f - 0.03f * s * s, relief, (s, y) -> {
			float a = Math.abs(s);
			float dark = Math.max(eye(a, y, 2, 4.3f, 1.4f, 1.25f, -0.1f), 1 - step(Math.abs(s) * 1.6f + Math.abs(y - 2.75f) * 0.9f, 0.6f, 0.85f));
			float teeth = a < 2.95f && y < 1.95f && y > 0.05f ? Math.max(0.75f * (1 - step(Math.abs(a % 0.82f - 0.41f), 0.04f, 0.13f)), 0.9f * (1 - step(Math.abs(y - 1 - 0.02f * a * a), 0.05f, 0.14f))) : 0;
			float crack = 0.7f * Math.max(ridge(s, y, 0.9f, 8.2f, 1.5f, 7.2f, 0.07f), Math.max(ridge(s, y, 1.5f, 7.2f, 1.1f, 6.6f, 0.06f), ridge(s, y, 1.5f, 7.2f, 2.3f, 6.5f, 0.06f)));
			float hollow = 0.4f * bump(a - 3.6f, y - 1.4f, 0.8f, 0.9f);
			return Math.max(0.02f, (1 - Math.max(dark, Math.max(teeth, crack))) * (1 - hollow));
		});
		for (int d = -1; d <= 1; d += 2) glint(i.shine, d * fit(SKULL, 2, 4.2f), 4.2f, 0.22f, 0.22f, 0);
	}

	/** A dark pane in a thick ring, with a reflection. */
	private static void eyepiece(Item i, float x, float y, float r) {
		float dx = x * 0.06f;
		turned(i.solid, x, y, -4.7f, dx, 0, -1, 1.1f, 0, r + 0.45f, 0.7f, r + 0.45f, 0.95f, r + 0.3f, 1, r + 0.05f, 0.75f, r - 0.02f);
		turned(i.solid, x, y, -4.7f, dx, 0, -1, 0.07f, 0.72f, r, 0.86f, r * 0.8f, 0.95f, r * 0.45f, 0.98f, 0.01f);
		for (int k = 0; k < 6; k++) {
			double a = Math.PI * 2 * (k + 0.5) / 6;
			i.solid.ball(x + (float) Math.cos(a) * (r + 0.3f), y + (float) Math.sin(a) * (r + 0.3f), -5.65f, 0.13f, 1.35f);
		}
		// The window it mirrors.
		int n = 8;
		Vector3f[][] p = new Vector3f[2][n + 1];
		float[][] sh = new float[2][n + 1];
		for (int c = 0; c <= n; c++) {
			double a = Math.toRadians(105 + 60.0 * c / n);
			for (int k = 0; k < 2; k++) {
				float rr = r * (k == 0 ? 0.52f : 0.8f);
				p[k][c] = new Vector3f(x + (float) Math.cos(a) * rr, y + (float) Math.sin(a) * rr, -5.7f);
				sh[k][c] = 1.6f;
			}
		}
		i.solid.grid(p, sh, 1);
	}

	/** A round filter can with grooves and a grille. */
	private static void can(Shape s, float x, float y, float z, float dx, float dy, float dz, float r, float length) {
		turned(s, x, y, z, dx, dy, dz, 1.05f, 0, r * 0.62f, length * 0.3f, r * 0.62f, length * 0.32f, r, length * 0.5f, r, length * 0.52f, r * 0.9f, length * 0.58f, r * 0.9f, length * 0.6f, r, length * 0.78f, r, length * 0.8f, r * 0.9f, length * 0.86f, r * 0.9f, length * 0.88f, r, length, r, length + 0.02f, r * 0.86f, length - 0.08f, r * 0.84f);
		turned(s, x, y, z, dx, dy, dz, 0.3f, length - 0.1f, r * 0.85f, length - 0.1f, 0.01f);
		Vector3f dir = new Vector3f(dx, dy, dz).normalize(), u = new Vector3f(dir).cross(0, 1, 0).normalize(), v = new Vector3f(u).cross(dir);
		for (int ring = 0; ring < 3; ring++) {
			int n = ring == 0 ? 1 : ring * 6;
			for (int k = 0; k < n; k++) {
				double a = Math.PI * 2 * k / n;
				float d = r * 0.31f * ring;
				Vector3f at = new Vector3f(x, y, z).add(new Vector3f(dir).mul(length - 0.06f)).add(new Vector3f(u).mul((float) Math.cos(a) * d)).add(new Vector3f(v).mul((float) Math.sin(a) * d));
				s.ball(at.x, at.y, at.z, r * 0.1f, 1.2f);
			}
		}
	}

	private static void valve(Shape s) {
		turned(s, 0, 1.2f, -5.3f, 0, -0.18f, -1, 0.9f, 0, 1.5f, 0.75f, 1.5f, 0.9f, 1.35f, 1.1f, 1.35f, 1.25f, 1.2f, 1.3f, 0.95f, 1.1f, 0.9f);
		turned(s, 0, 1.2f, -5.3f, 0, -0.18f, -1, 0.3f, 1.12f, 0.92f, 1.12f, 0.01f);
		for (int k = -2; k <= 2; k++) s.box(-0.75f, 0.92f + k * 0.34f, -6.56f, 0.75f, 1.05f + k * 0.34f, -6.4f, 1.15f);
	}

	private static void gas(Item i) {
		i.solid.mask(72, 60, 4.9f, GAS, (s, y) -> -0.9f + 0.05f * s * s, (s, y) -> 7.4f - 0.03f * s * s, (s, y) -> {
			float a = Math.abs(s);
			return 0.2f + 0.75f * bump(s, y - 1.2f, 2, 1.5f) + 0.28f * ridge(a, y, 0, 3, 0, 7.3f, 0.45f) + 0.3f * ridge(a, y, 4.2f, 0, 4.3f, 7, 0.35f) + 0.25f * ridge(a, y, 1.6f, 2.2f, 4.2f, 1.4f, 0.3f)
				+ 0.22f * (1 - step(7.2f - 0.03f * s * s - y, 0.1f, 0.5f));
		}, (s, y) -> 0.78f - 0.3f * ridge(Math.abs(s), y, 4.75f, 0, 4.85f, 7, 0.12f));
		eyepiece(i, -1.75f, 4.35f, 1.12f);
		eyepiece(i, 1.75f, 4.35f, 1.12f);
		// The valve in front and one big filter on the left.
		valve(i.solid);
		can(i.solid, 2.3f, 0.8f, -4.8f, 0.8f, -0.35f, -0.8f, 1.15f, 1.9f);
		strap(i.solid, 5.8f, 0.3f, 1, 0.45f, 3.4f);
		strap(i.solid, 1.7f, 0.3f, -0.2f, 0.45f, 2.9f);
		for (int d = -1; d <= 1; d += 2) {
			i.solid.box(d * 4.75f - 0.2f, 5.35f, -2.2f, d * 4.75f + 0.2f, 6.3f, -1.1f, 1.3f);
			i.solid.box(d * 4.75f - 0.2f, 1.2f, -2.2f, d * 4.75f + 0.2f, 2.2f, -1.1f, 1.3f);
		}
	}

	private static void respirator(Item i) {
		i.solid.mask(72, 44, 4.9f, HALF, (s, y) -> -0.9f + 0.05f * s * s, (s, y) -> 3.9f - 0.085f * s * s + 0.6f * bump(s, 0, 1, 1), (s, y) -> {
			float a = Math.abs(s);
			return 0.2f + 1.05f * bump(s, y - 1.6f, 1.7f, 1.7f) + 0.35f * ridge(a, y, 1.5f, -0.6f, 1.9f, 3.4f, 0.32f) + 0.2f * ridge(a, y, 2.2f, 2.5f, 5, 2, 0.28f);
		}, (s, y) -> 0.85f - 0.35f * ridge(Math.abs(s), y, 1.95f, -0.7f, 2.35f, 3.2f, 0.11f));
		for (int d = -1; d <= 1; d += 2) {
			can(i.solid, d * 1.9f, 1, -4.9f, d * 0.95f, -0.25f, -0.75f, 1.1f, 1.7f);
			i.solid.box(d * 4.75f - 0.2f, 1.4f, -2.4f, d * 4.75f + 0.2f, 2.4f, -1.3f, 1.3f);
		}
		valve(i.solid);
		strap(i.solid, 1.9f, 0.28f, 0.5f, 0.45f, 2.6f);
	}

	/** One dark pane across the eyes with a line of light in it. */
	private static void visor(Item i) {
		i.solid.mask(80, 24, 5.6f, (s, y) -> 5.6f, (s, y) -> 3.05f + 0.022f * s * s - 0.35f * step(Math.abs(s), 0.5f, 2), (s, y) -> 5.3f - 0.012f * s * s, (s, y) -> {
			float a = Math.abs(s);
			return 0.05f + 0.3f * (float) Math.sqrt(Math.max(0, 1 - Math.pow((y - 4.2f) / 1.5f, 2))) * (1 - step(a, 4.2f, 5.4f)) + 0.12f * step(a, 4.7f, 4.9f);
		}, (s, y) -> Math.abs(s) > 4.8f ? 0.9f : 0.16f + 0.5f * ridge(s, y, -3.2f, 5.2f, -2.2f, 3.6f, 0.22f) + 0.25f * ridge(s, y, -2.5f, 5.2f, -1.6f, 3.7f, 0.12f));
		int n = 48;
		for (int layer = 0; layer < 3; layer++) {
			float h = layer == 0 ? 0.09f : layer == 1 ? 0.24f : 0.5f;
			Vector3f[][] p = new Vector3f[2][n + 1];
			float[][] sh = new float[2][n + 1];
			for (int c = 0; c <= n; c++) {
				float s = 4.4f - 8.8f * c / n, thin = 1 - step(Math.abs(s), 2.5f, 4.4f);
				p[0][c] = Shape.around(s, 4.1f - h * thin, 0.97f + layer * 0.02f);
				p[1][c] = Shape.around(s, 4.1f + h * thin, 0.97f + layer * 0.02f);
				sh[0][c] = sh[1][c] = 1.4f;
			}
			i.shine.grid(p, sh, layer == 0 ? 1 : layer == 1 ? 0.25f : 0.1f);
		}
		strap(i.solid, 4.2f, 0.3f, 0.2f, 0.5f, 4.4f);
	}

	// ---- wings, drawn for x > 0 from the shoulder at 0, 0 ----

	private static void feather(Shape s, float x, float y, float z, double angle, float length, float width, float shade) {
		int rows = 9;
		float dx = (float) Math.cos(angle), dy = (float) Math.sin(angle);
		for (int half = -1; half <= 1; half += 2) {
			Vector3f[][] p = new Vector3f[rows + 1][3];
			float[][] sh = new float[rows + 1][3];
			for (int r = 0; r <= rows; r++) {
				float t = r / (float) rows;
				float w = width * (float) (Math.pow(Math.min(1, t * 2.5 + 0.25), 0.6) * Math.sqrt(Math.max(0, 1 - Math.pow(t, 5))));
				float curve = t * t * length * 0.1f;
				for (int c = 0; c < 3; c++) {
					float off = half * w * c / 2f;
					p[r][c] = new Vector3f(x + dx * length * t - dy * off + dy * curve, y + dy * length * t + dx * off - dx * curve, z - 0.28f * c / 2f * w - 0.5f * (float) Math.sin(t * 3));
					sh[r][c] = shade * (0.8f + 0.2f * t) * (c == 0 ? 0.9f : c == 1 ? 1 : 0.93f);
				}
			}
			s.grid(p, sh, 1);
		}
	}

	private static void angel(Shape s) {
		// Long outer feathers fan out from the wrist, the inner ones hang from the arm, short ones cover the roots.
		for (int i = 0; i < 9; i++) {
			float t = i / 8f;
			feather(s, 8.6f - 3.4f * t, 6.4f - 0.7f * t, i * 0.09f, Math.toRadians(38 - 112 * Math.pow(t, 0.8)), 11.5f - 1.2f * Math.abs(t - 0.4f) - 1.5f * t, 1.15f, 1);
		}
		for (int i = 0; i < 8; i++) {
			float t = i / 7f;
			feather(s, 5 - 4.4f * t, 5.4f - 4 * t, 0.8f + i * 0.09f, Math.toRadians(-76 - 16 * t), 9.4f - 3.6f * t, 1.15f, 0.97f);
		}
		for (int i = 0; i < 13; i++) {
			float t = i / 12f, x = t < 0.45f ? 8.8f - 4 * t / 0.45f : 4.8f - 4.4f * (t - 0.45f) / 0.55f, y = t < 0.45f ? 6.6f - 0.8f * t : 6 - 4.4f * (t - 0.45f) / 0.55f;
			feather(s, x, y, -0.45f + i * 0.05f, Math.toRadians(20 - 108 * Math.pow(t, 0.7)), 5.2f - 1.2f * t, 1, 0.92f);
			feather(s, x, y + 0.2f, -0.85f + i * 0.04f, Math.toRadians(28 - 112 * Math.pow(t, 0.7)), 2.9f, 0.85f, 1.05f);
		}
		s.tube(10, 1, 1, 0, 0.6f, -0.4f, 1, 2.4f, 3.6f, -0.5f, 0.95f, 4.8f, 6, -0.6f, 0.9f, 7, 7, -0.6f, 0.75f, 9.2f, 6.9f, -0.5f, 0.4f, 9.8f, 6.7f, -0.5f, 0.05f);
	}

	private static void dragon(Shape s) {
		float wx = 7, wy = 8.5f;
		float[][] tips = {{19, 10}, {18, 2}, {13.5f, -5}, {7.5f, -8.5f}, {0.4f, -6}};
		for (int f = 0; f + 1 < tips.length; f++) {
			int rows = 10, cols = 12;
			Vector3f[][] p = new Vector3f[rows + 1][cols + 1];
			float[][] sh = new float[rows + 1][cols + 1];
			for (int r = 0; r <= rows; r++) {
				float k = r / (float) rows;
				for (int c = 0; c <= cols; c++) {
					float u = c / (float) cols, sag = (float) Math.sin(u * Math.PI), reach = k * (1 - 0.2f * sag);
					Vector3f a = finger(wx, wy, tips[f], reach), b = f + 2 == tips.length ? new Vector3f(wx, wy, 0).lerp(new Vector3f(0.3f, 0.5f, 0), Math.min(1, reach * 1.6f)).lerp(new Vector3f(tips[f + 1][0], tips[f + 1][1], 0), Math.max(0, (reach - 0.62f) / 0.38f)) : finger(wx, wy, tips[f + 1], reach);
					p[r][c] = a.lerp(b, u).add(0, 0, sag * k * 1.1f);
					sh[r][c] = 0.42f + 0.2f * k + 0.1f * (1 - sag);
				}
			}
			s.grid(p, sh, 1);
		}
		for (int f = 0; f + 1 < tips.length; f++) {
			int n = 9;
			float[] path = new float[n * 4];
			for (int k = 0; k < n; k++) {
				float t = k / (n - 1f);
				Vector3f at = finger(wx, wy, tips[f], t);
				path[k * 4] = at.x;
				path[k * 4 + 1] = at.y;
				path[k * 4 + 2] = at.z;
				path[k * 4 + 3] = 0.42f * (1 - t) + 0.07f;
			}
			s.tube(8, 1, 1, path);
		}
		s.tube(10, 1, 1, 0, 0, 0, 0.95f, 1.6f, 2, 0, 0.85f, 3.6f, 5.2f, 0, 0.7f, 5.4f, 7.2f, 0, 0.62f, wx, wy, 0, 0.6f);
		s.ball(wx, wy, 0, 0.72f, 1);
		s.tube(8, 1.25f, 1, wx, wy, 0, 0.5f, wx + 0.1f, wy + 1.3f, -0.2f, 0.38f, wx + 0.6f, wy + 2.5f, -0.5f, 0.03f);
	}

	/** A finger bone bows outwards a little on its way to the tip. */
	private static Vector3f finger(float x, float y, float[] tip, float t) {
		float dx = tip[0] - x, dy = tip[1] - y, bow = (float) Math.sin(t * Math.PI) * 0.09f;
		return new Vector3f(x + dx * t - dy * bow, y + dy * t + dx * bow, 0);
	}
}
