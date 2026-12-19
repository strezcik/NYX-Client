package dev.nyxclient.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** A small mesh built in code: skin pixels as units, y up, the player facing -z. One color, shaded per point. */
final class Shape {
	private static final int STRIDE = 8;
	/** x, y, z, normal x, y, z, shade (1 = the color, above 1 = towards white), alpha; four points per quad. */
	private float[] data = new float[STRIDE * 256];
	private int size;
	/** Four points per face, as numbers of points in data; null until it is first drawn. */
	private int @Nullable [] corners;
	/** For the frame being drawn: where each point is, its normal in front and behind, and its color. */
	private float[] placed;
	private int[] colors;
	private final Vector3f moved = new Vector3f();

	/**
	 * bend: how far a wing curls back at its tip, in radians; 0 for stiff things. mirrored: the pose flips left and right.
	 * The game shades what it takes for the back of a face as if turned away, so corners must run the right way round;
	 * with both sides every face is drawn twice, each with its own light, and nothing can be looked through from any angle.
	 */
	void draw(PoseStack.Pose pose, VertexConsumer out, int rgb, float opacity, int light, float bend, float span, boolean mirrored, boolean both) {
		if (corners == null) pack();
		int points = size / STRIDE, sides = both ? 2 : 1;
		for (int i = 0; i < points; i++) point(pose, i, rgb, opacity, bend, span, both);
		for (int q = 0; q < corners.length; q += 4) {
			for (int face = 0; face < sides; face++) {
				boolean turned = (face == 0) != mirrored;
				for (int c = 0; c < 4; c++) {
					int i = corners[q + (turned ? 3 - c : c)], at = i * 9, n = at + 3 + 3 * face;
					out.addVertex(placed[at], placed[at + 1], placed[at + 2], colors[i], 0.5f, 0.5f, OverlayTexture.NO_OVERLAY, light, placed[n], placed[n + 1], placed[n + 2]);
				}
			}
		}
	}

	/** Neighbouring faces share their corners: every point is kept, and worked out per frame, only once. */
	private void pack() {
		int[] index = new int[size / STRIDE];
		float[] kept = new float[size];
		Map<List<Float>, Integer> known = new HashMap<>();
		for (int i = 0; i < index.length; i++) {
			List<Float> key = new ArrayList<>(STRIDE);
			for (int k = 0; k < STRIDE; k++) key.add(data[i * STRIDE + k]);
			int at = known.computeIfAbsent(key, k -> known.size());
			index[i] = at;
			System.arraycopy(data, i * STRIDE, kept, at * STRIDE, STRIDE);
		}
		size = known.size() * STRIDE;
		data = Arrays.copyOf(kept, size);
		placed = new float[known.size() * 9];
		colors = new int[known.size()];
		corners = index;
	}

	private void point(PoseStack.Pose pose, int point, int rgb, float opacity, float bend, float span, boolean both) {
		int i = point * STRIDE, at = point * 9;
		float x = data[i], z = data[i + 2], nx = data[i + 3], ny = data[i + 4], nz = data[i + 5];
		if (bend != 0) {
			double a = bend * Math.clamp(x / span, 0, 1);
			float c = (float) Math.cos(a), s = (float) Math.sin(a), x1 = c * x - s * z;
			z = s * x + c * z;
			x = x1;
			float n1 = c * nx - s * nz;
			nz = s * nx + c * nz;
			nx = n1;
		}
		float shade = data[i + 6];
		int c = shade <= 1 ? ARGB.scaleRGB(rgb, Math.max(0, shade)) : ARGB.srgbLerp(Math.min(1, shade - 1), rgb, 0xFFFFFF);
		colors[point] = Anim.alpha(data[i + 7] * opacity) << 24 | c & 0xFFFFFF;
		put(at, pose.pose().transformPosition(x / 16, -data[i + 1] / 16, z / 16, moved));
		for (int face = 0; face < (both ? 2 : 1); face++) {
			float side = face == 0 ? 1 : -1;
			// Thin wings catch light from above all over, so white ones stay white.
			put(at + 3 + 3 * face, pose.transformNormal(nx * side, -(span > 1 ? ny * side * 0.5f + 1.1f : ny * side), nz * side, moved));
		}
	}

	private void put(int at, Vector3f v) {
		placed[at] = v.x;
		placed[at + 1] = v.y;
		placed[at + 2] = v.z;
	}

	boolean empty() {
		return size == 0;
	}

	private void point(Vector3f p, Vector3f n, float shade, float alpha) {
		if (size + STRIDE > data.length) data = Arrays.copyOf(data, data.length * 2);
		float l = n.length() < 1e-5f ? 1 : n.length();
		for (float v : new float[] {p.x, p.y, p.z, n.x / l, n.y / l, n.z / l, shade, alpha}) data[size++] = v;
	}

	void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, float shade, float alpha) {
		Vector3f n = new Vector3f(c).sub(a).cross(new Vector3f(d).sub(b));
		point(a, n, shade, alpha);
		point(b, n, shade, alpha);
		point(c, n, shade, alpha);
		point(d, n, shade, alpha);
	}

	/** A surface from a grid of points with smooth normals. */
	void grid(Vector3f[][] p, float[][] shade, float alpha) {
		int rows = p.length, cols = p[0].length;
		Vector3f[][] n = new Vector3f[rows][cols];
		boolean round = p[0][0].distance(p[0][cols - 1]) < 1e-3f;
		for (int r = 0; r < rows; r++) {
			for (int c = 0; c < cols; c++) {
				int left = c > 0 ? c - 1 : round ? cols - 2 : 0, right = c < cols - 1 ? c + 1 : round ? 1 : cols - 1;
				Vector3f across = new Vector3f(p[r][right]).sub(p[r][left]), along = new Vector3f(p[Math.min(rows - 1, r + 1)][c]).sub(p[Math.max(0, r - 1)][c]);
				n[r][c] = along.cross(across);
			}
		}
		for (int r = 0; r + 1 < rows; r++) {
			for (int c = 0; c + 1 < cols; c++) {
				point(p[r][c], n[r][c], shade[r][c], alpha);
				point(p[r + 1][c], n[r + 1][c], shade[r + 1][c], alpha);
				point(p[r + 1][c + 1], n[r + 1][c + 1], shade[r + 1][c + 1], alpha);
				point(p[r][c + 1], n[r][c + 1], shade[r][c + 1], alpha);
			}
		}
	}

	/** A round body along a path; path holds x, y, z, radius per stop. */
	void tube(int sides, float shade, float alpha, float... path) {
		int rows = path.length / 4;
		Vector3f[][] p = new Vector3f[rows][sides + 1];
		float[][] s = new float[rows][sides + 1];
		Vector3f side = null;
		for (int r = 0; r < rows; r++) {
			int a = Math.max(0, r - 1) * 4, b = Math.min(rows - 1, r + 1) * 4;
			Vector3f dir = new Vector3f(path[b] - path[a], path[b + 1] - path[a + 1], path[b + 2] - path[a + 2]).normalize();
			// Carrying the side along keeps the tube from twisting.
			if (side == null) side = Math.abs(dir.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
			side.sub(new Vector3f(dir).mul(side.dot(dir))).normalize();
			Vector3f other = new Vector3f(dir).cross(side);
			for (int c = 0; c <= sides; c++) {
				double t = Math.PI * 2 * (c % sides) / sides;
				float rad = path[r * 4 + 3];
				p[r][c] = new Vector3f(path[r * 4], path[r * 4 + 1], path[r * 4 + 2]).add(new Vector3f(side).mul((float) Math.cos(t) * rad)).add(new Vector3f(other).mul((float) Math.sin(t) * rad));
				s[r][c] = shade;
			}
		}
		grid(p, s, alpha);
	}

	/** Turned around the upright axis; profile holds radius, height per stop. */
	void lathe(int sides, float shade, float... profile) {
		int rows = profile.length / 2;
		Vector3f[][] p = new Vector3f[rows][sides + 1];
		float[][] s = new float[rows][sides + 1];
		for (int r = 0; r < rows; r++) {
			for (int c = 0; c <= sides; c++) {
				double t = Math.PI * 2 * (c % sides) / sides;
				p[r][c] = new Vector3f((float) Math.cos(t) * profile[r * 2], profile[r * 2 + 1], (float) Math.sin(t) * profile[r * 2]);
				s[r][c] = shade;
			}
		}
		grid(p, s, 1);
	}

	/** A ring; flat lies down like a halo, otherwise it stands facing the front like a glasses rim. */
	void ring(float x, float y, float z, float radius, float thick, boolean flat, float shade, float alpha) {
		int n = 40, sides = 10;
		Vector3f[][] p = new Vector3f[n + 1][sides + 1];
		float[][] s = new float[n + 1][sides + 1];
		for (int i = 0; i <= n; i++) {
			double a = Math.PI * 2 * (i % n) / n;
			for (int c = 0; c <= sides; c++) {
				double t = Math.PI * 2 * (c % sides) / sides;
				float r = radius + (float) Math.cos(t) * thick, up = (float) Math.sin(t) * thick;
				float u = (float) Math.cos(a) * r, v = (float) Math.sin(a) * r;
				p[i][c] = flat ? new Vector3f(x + u, y + up, z + v) : new Vector3f(x + u, y + v, z + up);
				s[i][c] = shade;
			}
		}
		grid(p, s, alpha);
	}

	void ball(float x, float y, float z, float radius, float shade) {
		float[] path = new float[9 * 4];
		for (int i = 0; i < 9; i++) {
			double t = Math.PI * i / 8;
			path[i * 4] = x;
			path[i * 4 + 1] = y - (float) Math.cos(t) * radius;
			path[i * 4 + 2] = z;
			path[i * 4 + 3] = (float) Math.sin(t) * radius;
		}
		tube(10, shade, 1, path);
	}

	/** A block between two corners. */
	void box(float x0, float y0, float z0, float x1, float y1, float z1, float shade) {
		Vector3f[] p = new Vector3f[8];
		for (int i = 0; i < 8; i++) p[i] = new Vector3f((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1);
		int[][] faces = {{0, 2, 3, 1}, {5, 7, 6, 4}, {4, 6, 2, 0}, {1, 3, 7, 5}, {2, 6, 7, 3}, {0, 1, 5, 4}};
		for (int[] f : faces) quad(p[f[0]], p[f[1]], p[f[2]], p[f[3]], shade, 1);
	}

	/** Something worked out for every point of a sheet. */
	interface At {
		float get(float s, float y);
	}

	/** Where a sheet lies: s runs around the head from the middle of the face, in pixels; out is how far it stands off. */
	static Vector3f around(float s, float y, float out) {
		float flat = 3.5f, r = 1.25f + out, a = Math.abs(s), corner = 1.25f * (float) Math.PI / 2, x, z;
		if (a < flat) {
			x = a;
			z = -(flat + r);
		} else if (a < flat + corner) {
			double t = (a - flat) / 1.25;
			x = flat + r * (float) Math.sin(t);
			z = -flat - r * (float) Math.cos(t);
		} else {
			x = flat + r;
			z = -flat + a - flat - corner;
		}
		// A little fuller in the middle than the flat head under it.
		return new Vector3f(Math.signum(s) * x, y, z - 0.35f * Math.max(0, 1 - s * s / 20));
	}

	/** A sculpted face: a fine grid from -width to width and between bottom and top, squeezed to wide, pushed out by relief, closed at the rim. */
	void mask(int cols, int rows, float width, At wide, At bottom, At top, At relief, At tone) {
		Vector3f[][] p = new Vector3f[rows + 1][cols + 1];
		float[][] shade = new float[rows + 1][cols + 1];
		for (int r = 0; r <= rows; r++) {
			for (int c = 0; c <= cols; c++) {
				float s = (c / (float) cols * 2 - 1) * width, lo = bottom.get(s, 0), hi = top.get(s, 0), y = lo + (hi - lo) * r / rows;
				p[r][c] = around(s * wide.get(s, y) / width, y, relief.get(s, y) + 0.5f * (1 - s * s / (width * width)));
				shade[r][c] = tone.get(s, y);
			}
		}
		grid(p, shade, 1);
		int n = 2 * (cols + rows);
		Vector3f[][] rim = new Vector3f[2][n + 1];
		float[][] one = new float[2][n + 1];
		for (int i = 0; i <= n; i++) {
			int k = i % n, r = k < cols ? 0 : k < cols + rows ? k - cols : k < 2 * cols + rows ? rows : n - k, c = k < cols ? k : k < cols + rows ? cols : k < 2 * cols + rows ? 2 * cols + rows - k : 0;
			float s = (c / (float) cols * 2 - 1) * width;
			rim[0][i] = p[r][c];
			rim[1][i] = around(s * wide.get(s, p[r][c].y) / width, p[r][c].y, -0.6f);
			one[0][i] = one[1][i] = 0.75f;
		}
		grid(rim, one, 1);
	}
}
