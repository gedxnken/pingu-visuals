package de.gedxnken.styles;

import java.util.function.DoubleUnaryOperator;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Runde Grundformen mit weichem Licht, aus denen die Figuren geknetet sind. */
final class Clay {
	private static final Vector3f LIGHT = new Vector3f(-0.35f, 0.75f, 0.55f).normalize();

	private final Mesh out;
	private final double brightness;
	private Matrix4f matrix;
	/** Wie stark die Oberfläche glänzt. */
	double shine = 0.18;

	Clay(Mesh out, Matrix4f matrix, double brightness) {
		this.out = out;
		this.matrix = matrix;
		this.brightness = brightness;
	}

	/** Führt run in einem gedrehten Gelenk aus. Winkel im Bogenmaß. */
	void joint(double x, double y, double z, double pitch, double yaw, double roll, Runnable run) {
		Matrix4f before = matrix;
		matrix = new Matrix4f(before).translate((float) x, (float) y, (float) z).rotateZ((float) roll).rotateY((float) yaw).rotateX((float) pitch);

		try {
			run.run();
		} finally {
			matrix = before;
		}
	}

	void scaled(double x, double y, double z, Runnable run) {
		Matrix4f before = matrix;
		matrix = new Matrix4f(before).scale((float) x, (float) y, (float) z);

		try {
			run.run();
		} finally {
			matrix = before;
		}
	}

	interface Dye {
		/** u läuft rundherum, v von unten nach oben, beide 0 bis 1. */
		int at(double u, double v);
	}

	void ball(double x, double y, double z, double radius, int color) {
		ball(x, y, z, radius, radius, radius, color);
	}

	void ball(double x, double y, double z, double rx, double ry, double rz, int color) {
		lump(x, y, z, rx, ry, rz, 1, (u, v) -> color);
	}

	/** boxy 1 ist eine Kugel, kleinere Werte werden kantiger wie ein rund geschliffener Quader. */
	void lump(double x, double y, double z, double rx, double ry, double rz, double boxy, Dye dye) {
		// Kleine Teile brauchen weniger Flächen.
		double largest = Math.max(rx, Math.max(ry, rz));
		int around = largest < 0.05 ? 8 : largest < 0.12 ? 12 : 20;
		int high = largest < 0.05 ? 5 : largest < 0.12 ? 8 : 14;
		lathe(around, high, dye, (v, angle) -> {
			double up = (v - 0.5) * Math.PI;
			double flat = power(Math.cos(up), boxy);
			return new double[] {x + rx * flat * power(Math.cos(angle), boxy), y + ry * power(Math.sin(up), boxy), z + rz * flat * power(Math.sin(angle), boxy)};
		});
	}

	private static double power(double value, double exponent) {
		return exponent == 1 ? value : Math.signum(value) * Math.pow(Math.abs(value), exponent);
	}

	/** Gedrehte Form: Höhe und Radius in Paaren von unten nach oben. */
	void turned(double x, double z, Dye dye, double... profile) {
		int rows = profile.length / 2 - 1;
		int fine = rows * 3;
		lathe(20, fine, dye, (v, angle) -> {
			double[] at = WingBuilder.along(v, profile);
			double radius = Math.max(0, at[1]);
			return new double[] {x + Math.cos(angle) * radius, at[0], z + Math.sin(angle) * radius};
		});
	}

	/** Stehender Schlauch, der sich nach vorn und hinten biegt. Beide Kurven laufen von 0 unten bis 1 oben. */
	void bent(double tall, DoubleUnaryOperator bow, DoubleUnaryOperator thick, int color) {
		lathe(20, 26, (u, v) -> color, (v, angle) -> {
			// Die Enden schließen sich rund.
			double radius = thick.applyAsDouble(v) * Math.sqrt(Math.min(1, Math.min(v, 1 - v) * 12));
			return new double[] {Math.cos(angle) * radius, v * tall, bow.applyAsDouble(v) + Math.sin(angle) * radius};
		});
	}

	/** Runder Stab zwischen zwei Punkten mit runden Enden. */
	void limb(double x1, double y1, double z1, double x2, double y2, double z2, double from, double to, int color) {
		Vector3f axis = new Vector3f((float) (x2 - x1), (float) (y2 - y1), (float) (z2 - z1));
		double length = axis.length();

		if (length < 1e-6) {
			return;
		}

		axis.normalize();
		Vector3f side = Math.abs(axis.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
		side.cross(axis).normalize();
		Vector3f other = new Vector3f(axis).cross(side);
		boolean thin = Math.max(from, to) < 0.035;
		lathe(thin ? 6 : 12, 8, (u, v) -> color, (v, angle) -> {
			// Enden als Halbkugeln, dazwischen gerade.
			double along = v < 0.25 ? -from * Math.cos(v * 2 * Math.PI) : v > 0.75 ? length + to * Math.sin((v - 0.75) * 2 * Math.PI) : (v - 0.25) * 2 * length;
			double radius = v < 0.25 ? from * Math.sin(v * 2 * Math.PI) : v > 0.75 ? to * Math.cos((v - 0.75) * 2 * Math.PI) : from + (to - from) * (v - 0.25) * 2;
			double a = Math.cos(angle) * radius;
			double b = Math.sin(angle) * radius;
			return new double[] {x1 + axis.x * along + side.x * a + other.x * b, y1 + axis.y * along + side.y * a + other.y * b,
					z1 + axis.z * along + side.z * a + other.z * b};
		});
	}

	/** Flache Platte in der xy-Ebene, Blick nach +z. */
	void tile(double halfWide, double halfHigh, int color) {
		float x = (float) halfWide;
		float y = (float) halfHigh;
		int lit = lit(color, matrix.transformDirection(new Vector3f(0, 0, 1)).normalize());
		add(matrix.transformPosition(new Vector3f(-x, -y, 0)), lit);
		add(matrix.transformPosition(new Vector3f(x, -y, 0)), lit);
		add(matrix.transformPosition(new Vector3f(x, y, 0)), lit);
		add(matrix.transformPosition(new Vector3f(-x, y, 0)), lit);
	}

	private interface Shape {
		double[] at(double v, double angle);
	}

	private void lathe(int around, int high, Dye dye, Shape shape) {
		Vector3f[][] points = new Vector3f[high + 1][around];

		for (int i = 0; i <= high; i++) {
			for (int j = 0; j < around; j++) {
				double[] p = shape.at((double) i / high, j * 2 * Math.PI / around);
				points[i][j] = matrix.transformPosition(new Vector3f((float) p[0], (float) p[1], (float) p[2]));
			}
		}

		Vector3f center = new Vector3f();

		for (Vector3f[] row : points) {
			for (Vector3f point : row) {
				center.add(point);
			}
		}

		center.mul(1f / ((high + 1) * around));
		int[][] colors = new int[high + 1][around];
		Vector3f across = new Vector3f();
		Vector3f up = new Vector3f();
		Vector3f normal = new Vector3f();
		Vector3f away = new Vector3f();

		for (int i = 0; i <= high; i++) {
			for (int j = 0; j < around; j++) {
				points[i][(j + 1) % around].sub(points[i][(j + around - 1) % around], across);
				points[Math.min(high, i + 1)][j].sub(points[Math.max(0, i - 1)][j], up);
				across.cross(up, normal);
				points[i][j].sub(center, away);

				if (normal.lengthSquared() < 1e-14) {
					normal.set(away);
				}

				if (normal.dot(away) < 0) {
					normal.negate();
				}

				normal.normalize();
				colors[i][j] = lit(dye.at((double) j / around, (double) i / high), normal);
			}
		}

		for (int i = 0; i < high; i++) {
			for (int j = 0; j < around; j++) {
				int k = (j + 1) % around;
				add(points[i][j], colors[i][j]);
				add(points[i][k], colors[i][k]);
				add(points[i + 1][k], colors[i + 1][k]);
				add(points[i + 1][j], colors[i + 1][j]);
			}
		}
	}

	private void add(Vector3f point, int color) {
		out.add(point.x, point.y, point.z, color);
	}

	private int lit(int rgb, Vector3f normal) {
		double lit = normal.dot(LIGHT);
		double shade = (0.66 + 0.34 * lit) * brightness;
		double gloss = Math.pow(Math.max(0, lit), 18) * shine * brightness;
		int result = 0xFF;

		for (int shift = 16; shift >= 0; shift -= 8) {
			result = result << 8 | (int) Math.max(0, Math.min(255, (rgb >> shift & 255) * shade + 255 * gloss));
		}

		return result;
	}
}
