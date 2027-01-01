package de.gedxnken.styles;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Ein starres Teil: rechnet Eckpunkte um und schattiert Flächen nach ihrer Richtung. */
final class ModelPart {
	private static final Vector3f LIGHT = new Vector3f(-0.35f, 0.75f, 0.55f).normalize();

	private final Mesh out;
	private final Matrix4f matrix;
	private final double brightness;
	/** Leuchtende Flächen bekommen keine Schattierung. */
	boolean glow;

	ModelPart(Mesh out, Matrix4f base, Matrix4f local, double brightness) {
		this.out = out;
		this.matrix = new Matrix4f(base).mul(local);
		this.brightness = brightness;
	}

	void box(float x1, float y1, float z1, float x2, float y2, float z2, int rgb) {
		quad(rgb, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, 1);
		quad(rgb, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, 1);
		quad(rgb, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, 1);
		quad(rgb, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, 1);
		quad(rgb, x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, 1);
		quad(rgb, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, 1);
	}

	/** facing -1 heißt: die Ecken laufen von außen gesehen im Uhrzeigersinn. */
	void quad(int rgb, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
			float dx, float dy, float dz, int facing) {
		Vector3f a = matrix.transformPosition(new Vector3f(ax, ay, az));
		Vector3f b = matrix.transformPosition(new Vector3f(bx, by, bz));
		Vector3f c = matrix.transformPosition(new Vector3f(cx, cy, cz));
		Vector3f d = matrix.transformPosition(new Vector3f(dx, dy, dz));
		int color = 0xFF000000 | rgb;

		if (!glow) {
			Vector3f normal = new Vector3f(c).sub(a).cross(new Vector3f(d).sub(b)).mul(facing);
			double lit = normal.lengthSquared() < 1e-14 ? 0 : normal.normalize().dot(LIGHT);
			double shine = Math.pow(Math.max(0, lit), 8) * 0.45;
			double shade = (0.5 + 0.4 * lit) * brightness;
			color = 0xFF000000 | channel(rgb >> 16, shade, shine) << 16 | channel(rgb >> 8, shade, shine) << 8
					| channel(rgb, shade, shine);
		}

		for (Vector3f corner : new Vector3f[] {a, b, c, d}) {
			out.add(corner.x, corner.y, corner.z, color);
		}
	}

	private static int channel(int value, double shade, double shine) {
		return (int) Math.max(0, Math.min(255, (value & 255) * shade + 255 * shine));
	}
}
