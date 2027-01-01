package de.gedxnken.styles;

import java.util.Arrays;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Baut einen Flügel in einer flachen Ebene: u zeigt vom Körper weg, v nach oben, w nach hinten. Beim Ablegen wird die
 * Ebene gebogen, für die Haltung gedreht und für die andere Seite gespiegelt. Farben sind ARGB.
 */
final class WingBuilder {
	private static final Vector3f LIGHT = new Vector3f(-0.35f, 0.75f, 0.55f).normalize();
	private static final double ROOT = 0.065;

	/** Haltung: open 0 angelegt bis 1 gespreizt, flap -1 bis 1, lag derselbe Schlag etwas später für die Spitzen, flying im Gleitflug. */
	record Pose(double open, double flap, double lag, boolean flying, double time) {
	}

	@FunctionalInterface
	interface Surface {
		double[] at(double s, double t);
	}

	@FunctionalInterface
	interface Dye {
		int at(double s, double t);
	}

	/** Felder oben im Bild, je 64 mal 256. */
	private static final int SHADOW = 12;
	private static final int LIGHT_DOT = 13;
	private static final int BEAM = 14;
	private static final int DISC = 15;
	private static final int FLAME = 16;
	private static final int WHITE = 17;
	private static final int SOFT = 25;

	/** Oberflächen unten im Bild; jede deckt den ganzen Flügel ab. */
	static final int HIDE = 0;
	static final int METAL = 1;
	static final int CRYSTAL = 2;
	static final int GRAIN = 3;

	/** Gesammelte Flächen einer Seite: je Ecke x, y, z, Bildstelle und Farbe. */
	private static final class Batch {
		float[] points = new float[20480];
		int[] colors = new int[4096];
		boolean[] shadows = new boolean[1024];
		int size;

		void add(Vector3f point, float u, float v, int color) {
			if (size == colors.length) {
				points = Arrays.copyOf(points, points.length * 2);
				colors = Arrays.copyOf(colors, colors.length * 2);
				shadows = Arrays.copyOf(shadows, shadows.length * 2);
			}

			int i = size * 5;
			points[i] = point.x;
			points[i + 1] = point.y;
			points[i + 2] = point.z;
			points[i + 3] = u;
			points[i + 4] = v;
			colors[size++] = color;
		}

		/** Von vorn gesehen liegt alles umgekehrt übereinander, und die Schatten fallen auf die andere Seite. */
		void play(Mesh out, boolean behind) {
			int quads = size / 4;

			for (int n = 0; n < quads; n++) {
				int quad = behind ? n : quads - 1 - n;

				if (shadows[quad] && !behind) {
					continue;
				}

				for (int k = quad * 4; k < quad * 4 + 4; k++) {
					int i = k * 5;
					out.add(points[i], points[i + 1], points[i + 2], colors[k], points[i + 3], points[i + 4]);
				}
			}
		}
	}

	private final Vector3f point = new Vector3f();
	private final Vector3f normal = new Vector3f();
	private final Batch[] solid = {new Batch(), new Batch()};
	private final Batch[] glow = {new Batch(), new Batch()};
	private final Matrix4f base;
	private final double brightness;
	final Pose pose;
	final double time;
	private final double angle;
	private final double angleCos;
	private final double angleSin;
	private final double curve;
	private final double turnCos;
	private final double turnSin;
	/** Zusätzliche Drehung in der Ebene und Verschiebung, für mehrere Flügelpaare. */
	private double partCos = 1;
	private double partSin;
	private double partScale = 1;
	private double partV;
	private double partW;
	/** Leuchtet im Dunkeln und bekommt keine Schattierung. */
	boolean bright;
	int material = GRAIN;
	/** Wie stark der Glanz ist, der über den Flügel wandert. */
	double gloss = 0.10;
	/** Schein und schwebende Teilchen, 1 ist normal. */
	double aura = 1;
	double dust = 1;
	/** Federn werfen einen Schatten auf die darunter. */
	Shade shadows = Shade.NONE;
	/** Mehr Abschnitte pro Feder, damit Muster scharf bleiben. */
	int detail = 1;

	WingBuilder(Matrix4f base, double brightness, Pose pose) {
		this.base = base;
		this.brightness = brightness;
		this.pose = pose;
		time = pose.time();
		double open = pose.open();
		angle = Math.toRadians(66 - 52 * open) - pose.flap() * 0.42;
		angleCos = Math.cos(angle);
		angleSin = Math.sin(angle);
		curve = 0.42 - 0.30 * open - pose.lag() * 0.42;
		double turn = Math.toRadians(-34 * (1 - open));
		turnCos = Math.cos(turn);
		turnSin = Math.sin(turn);
	}

	void part(double degrees, double scale, double v, double w) {
		partCos = Math.cos(Math.toRadians(degrees));
		partSin = Math.sin(Math.toRadians(degrees));
		partScale = scale;
		partV = v;
		partW = w;
	}

	/** camera ist der Blickpunkt, gemessen vom Rücken aus. */
	void playSolid(Mesh out, Vector3f camera) {
		play(solid, out, camera);
	}

	void playGlow(Mesh out, Vector3f camera) {
		play(glow, out, camera);
	}

	private void play(Batch[] sides, Mesh out, Vector3f camera) {
		double[] middle = place(new double[] {0.6, 0.2, 0});
		double end = angle + curve * 0.6;
		int first = camera.x > 0 ? 0 : 1;

		// Der entferntere Flügel kommt zuerst.
		for (int i = 0; i < 2; i++) {
			int index = i == 0 ? first : 1 - first;
			int side = index * 2 - 1;
			double facing = -Math.sin(end) * side * (camera.x - middle[0] * side) + Math.cos(end) * (camera.z - middle[2]);
			sides[index].play(out, facing > 0);
		}
	}

	private double[] place(double[] p) {
		double pu = (p[0] * partCos - p[1] * partSin) * partScale;
		double pv = (p[0] * partSin + p[1] * partCos) * partScale + partV;
		double u = pu * turnCos - pv * turnSin;
		double v = pu * turnSin + pv * turnCos;
		double w = p[2] * partScale + partW;
		double end = angle + curve * u;
		double sin = Math.sin(end);
		double cos = Math.cos(end);
		double x = Math.abs(curve) < 1e-4 ? u * angleCos : (sin - angleSin) / curve;
		double z = Math.abs(curve) < 1e-4 ? u * angleSin : (angleCos - cos) / curve;
		return new double[] {ROOT + x - sin * w, v, z + cos * w};
	}

	static float slotU(int slot, double x) {
		return (float) ((slot * 64 + 0.75 + 62.5 * x) / 2048);
	}

	static float slotV(double s) {
		return (float) ((0.75 + 254.5 * (1 - s)) / 2304);
	}

	private float skinU(double[] p) {
		return (float) ((material * 512 + 4 + 504 * Math.max(0, Math.min(1, (p[0] + 0.35) / 2.3))) / 2048);
	}

	private static float skinV(double[] p) {
		return (float) ((260 + 504 * Math.max(0, Math.min(1, (1.3 - p[1]) / 2.3))) / 2304);
	}

	/** Eine flache Fläche auf beiden Flügeln, jede Ecke mit eigener Farbe, mit der gewählten Oberfläche. */
	void quad(boolean glowing, double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd) {
		if (glowing) {
			float u = slotU(WHITE, 0.5);
			float v = slotV(0.5);
			quad(true, a, b, c, d, ca, cb, cc, cd, u, v, u, v, u, v, u, v);
		} else {
			quad(false, a, b, c, d, ca, cb, cc, cd, skinU(a), skinV(a), skinU(b), skinV(b), skinU(c), skinV(c), skinU(d), skinV(d));
		}
	}

	private void quad(boolean glowing, double[] a, double[] b, double[] c, double[] d, int ca, int cb, int cc, int cd, float... uv) {
		double[][] corners = {place(a), place(b), place(c), place(d)};
		double[] facing = cross(corners[0], corners[2], corners[1], corners[3]);
		emit(glowing, false, corners, new double[][] {facing, facing, facing, facing}, new int[] {ca, cb, cc, cd}, uv);
	}

	private static double[] cross(double[] a, double[] c, double[] b, double[] d) {
		double ux = c[0] - a[0];
		double uy = c[1] - a[1];
		double uz = c[2] - a[2];
		double vx = d[0] - b[0];
		double vy = d[1] - b[1];
		double vz = d[2] - b[2];
		return new double[] {uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx};
	}

	/** corners und normals liegen schon auf dem rechten Flügel, hier entsteht auch der linke. */
	private void emit(boolean glowing, boolean shadow, double[][] corners, double[][] normals, int[] colors, float[] uv) {
		double[] sheen = new double[4];

		if (!glowing && !shadow && gloss > 0) {
			for (int i = 0; i < 4; i++) {
				// Ein schmales Lichtband zieht alle paar Sekunden schräg über den Flügel.
				double wave = Math.max(0, Math.sin((corners[i][0] * 1.1 + corners[i][1] * 0.7) * 1.5 - time * 0.9));
				double narrow = wave * wave * wave * wave;
				sheen[i] = narrow * narrow * narrow * gloss * brightness;
			}
		}

		for (int side = 0; side < 2; side++) {
			int mirror = side * 2 - 1;
			Batch batch = (glowing ? glow : solid)[side];
			int quad = batch.size / 4;

			for (int i = 0; i < 4; i++) {
				int color = colors[i];

				if (!glowing && !bright && !shadow) {
					double[] n = normals[i];
					base.transformDirection(normal.set((float) (n[0] * mirror), (float) n[1], (float) n[2]));
					double length = normal.length();
					double lit = length < 1e-9 ? 0.5 : Math.abs(normal.dot(LIGHT)) / length;
					double square = lit * lit * lit * lit;
					color = lit(color, (0.70 + 0.42 * lit) * brightness + sheen[i] * 1.8, square * square * square * 0.12 * brightness + sheen[i] * 0.30);
				}

				base.transformPosition(point.set((float) (corners[i][0] * mirror), (float) corners[i][1], (float) corners[i][2]));
				batch.add(point, uv[i * 2], uv[i * 2 + 1], color);
			}

			batch.shadows[quad] = shadow;
		}
	}

	private static int lit(int color, double shade, double shine) {
		int result = color & 0xFF000000;

		for (int shift = 0; shift < 24; shift += 8) {
			result |= (int) Math.min(255, (color >> shift & 255) * shade + 255 * shine) << shift;
		}

		return result;
	}

	/** Gitterfläche; s und t laufen von 0 bis 1. */
	void surface(boolean glowing, int rows, int columns, Surface shape, Dye dye) {
		double[][][] raw = new double[rows + 1][columns + 1][];
		double[][][] points = new double[rows + 1][columns + 1][];
		double[][][] normals = new double[rows + 1][columns + 1][];
		int[][] colors = new int[rows + 1][columns + 1];

		for (int i = 0; i <= rows; i++) {
			for (int j = 0; j <= columns; j++) {
				raw[i][j] = shape.at((double) i / rows, (double) j / columns);
				points[i][j] = place(raw[i][j]);
				colors[i][j] = dye.at((double) i / rows, (double) j / columns);
			}
		}

		for (int i = 0; i <= rows; i++) {
			for (int j = 0; j <= columns; j++) {
				// Richtung aus den Nachbarn, damit das Licht weich über die Fläche läuft.
				normals[i][j] = cross(points[Math.max(0, i - 1)][j], points[Math.min(rows, i + 1)][j], points[i][Math.max(0, j - 1)],
						points[i][Math.min(columns, j + 1)]);
			}
		}

		float white = slotU(WHITE, 0.5);
		float middle = slotV(0.5);

		for (int i = 0; i < rows; i++) {
			for (int j = 0; j < columns; j++) {
				int[][] at = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
				double[][] corners = new double[4][];
				double[][] facing = new double[4][];
				int[] dyes = new int[4];
				float[] uv = new float[8];
				int seen = 0;

				for (int k = 0; k < 4; k++) {
					corners[k] = points[at[k][0]][at[k][1]];
					facing[k] = normals[at[k][0]][at[k][1]];
					dyes[k] = colors[at[k][0]][at[k][1]];
					seen |= dyes[k] >>> 24;
					double[] p = raw[at[k][0]][at[k][1]];
					uv[k * 2] = glowing ? white : skinU(p);
					uv[k * 2 + 1] = glowing ? middle : skinV(p);
				}

				if (seen != 0) {
					emit(glowing, false, corners, facing, dyes, uv);
				}
			}
		}
	}

	/** Wohin der Schatten einer Feder fällt: auf die Nachbarin weiter außen oder auf die Lage darunter. */
	enum Shade {
		NONE, BESIDE, BELOW
	}

	/** Ganze gemalte Flügel im Bild, je 512 mal 512. */
	static final int MORPHO = 4;
	static final int FAIRY = 10;
	static final int GLASS = 12;

	/** Ein ganzer gemalter Flügel auf einer leicht gewölbten Fläche. wave bewegt den Rand. */
	void sheet(boolean glowing, int picture, double scale, double w, double wave, Dye dye) {
		int cells = 16;
		double[][][] points = new double[cells + 1][cells + 1][];
		int[][] colors = new int[cells + 1][cells + 1];

		for (int i = 0; i <= cells; i++) {
			for (int j = 0; j <= cells; j++) {
				double u = -0.05 + 1.5 * i / cells;
				double v = 1.05 - 2.1 * j / cells;
				double far = Math.hypot(u, v);
				points[i][j] = place(new double[] {u * scale, v * scale, w + 0.05 * Math.sin(Math.min(3.1, far * 2.4))
						+ wave * far * far * Math.sin(time * 2.6 - far * 3 + v)});
				colors[i][j] = dye.at(Math.min(1, far / 1.35), 0.5 + v / 2.1);
			}
		}

		double[][][] normals = new double[cells + 1][cells + 1][];

		for (int i = 0; i <= cells; i++) {
			for (int j = 0; j <= cells; j++) {
				normals[i][j] = cross(points[Math.max(0, i - 1)][j], points[Math.min(cells, i + 1)][j], points[i][Math.max(0, j - 1)],
						points[i][Math.min(cells, j + 1)]);
			}
		}

		for (int i = 0; i < cells; i++) {
			for (int j = 0; j < cells; j++) {
				float left = sheetU(picture, (double) i / cells);
				float right = sheetU(picture, (i + 1.0) / cells);
				float top = sheetV(picture, (double) j / cells);
				float bottom = sheetV(picture, (j + 1.0) / cells);
				emit(glowing, false, new double[][] {points[i][j], points[i + 1][j], points[i + 1][j + 1], points[i][j + 1]},
						new double[][] {normals[i][j], normals[i + 1][j], normals[i + 1][j + 1], normals[i][j + 1]},
						new int[] {colors[i][j], colors[i + 1][j], colors[i + 1][j + 1], colors[i][j + 1]},
						new float[] {left, top, right, top, right, bottom, left, bottom});
			}
		}
	}

	private static float sheetU(int picture, double part) {
		return (float) ((picture % 4 * 512 + 0.5 + 511 * part) / 2048);
	}

	private static float sheetV(int picture, double part) {
		return (float) ((256 + picture / 4 * 512 + 0.5 + 511 * part) / 2304);
	}

	/** Weicher Schein hinter dem Flügel. */
	void halo(double u, double v, double radius, int rgb, double alpha) {
		if (aura > 0) {
			card(true, SOFT, new double[] {u, v, -0.01}, new double[] {radius, 0, 0}, new double[] {0, radius, 0}, alpha(rgb, alpha * aura));
		}
	}

	/** Form der Federspitze. */
	enum Tip {
		ROUND(0, 6, 1.62), POINTED(6, 4, 1.66), DOWN(10, 2, 1.25), SHARP(18, 1, 1.12), WISP(FLAME, 1, 1.25), PEACOCK(23, 1, 1.06), EYE(24, 1, 1);

		private final int slot;
		private final int variants;
		private final double card;

		Tip(int slot, int variants, double card) {
			this.slot = slot;
			this.variants = variants;
			this.card = card;
		}
	}

	/**
	 * Eine gemalte Feder auf einem gebogenen Streifen, die Vorderkante zeigt nach außen. dye bekommt s vom Kiel zur Spitze
	 * und t 0 (Mitte) bis 1 (Rand).
	 */
	void feather(boolean glowing, double u, double v, double w, double degrees, double length, double width, double bend, Tip tip,
			Dye dye) {
		int steps = (length > 0.34 ? 5 : length > 0.15 ? 3 : 2) * detail;
		int slot = tip.slot + (int) (noise((int) (u * 911 + length * 577 + w * 3001)) * tip.variants);
		// Lage des Kiels im Bild.
		double keel = slot < 10 ? 0.42 : 0.5;
		double card = width * tip.card;

		if (shadows == Shade.BELOW && !glowing) {
			double radians = Math.toRadians(degrees);
			strip(false, true, u + Math.cos(radians) * 0.012, v + Math.sin(radians) * 0.012, w - 0.0016, degrees, length * 1.05, card * 1.05,
					bend, SHADOW, keel, Math.max(2, steps / detail), (s, x) -> bright ? 0x30000000 : 0x60000000);
		}

		strip(glowing, false, u, v, w, degrees, length, card, bend, slot, keel, steps, dye);
	}

	private void strip(boolean glowing, boolean shadow, double u, double v, double w, double degrees, double length, double card,
			double bend, int slot, double keel, int steps, Dye dye) {
		double[][][] points = new double[steps + 1][3][];
		double[][][] normals = new double[steps + 1][3][];
		int[][] colors = new int[steps + 1][3];
		// Die Seite unter der Nachbarfeder liegt im Schatten.
		double covered = shadows == Shade.BESIDE ? bright ? 0.80 : 0.58 : 1;
		double[] across = {-keel, 0, 1 - keel};
		double x = u;
		double y = v;

		for (int i = 0; i <= steps; i++) {
			double s = (double) i / steps;
			double direction = Math.toRadians(degrees + bend * s);
			double cos = Math.cos(direction);
			double sin = Math.sin(direction);

			for (int k = 0; k < 3; k++) {
				double lift = k == 1 ? card * 0.075 : 0;
				points[i][k] = place(new double[] {x + sin * across[k] * card, y - cos * across[k] * card, w + lift});
			}

			colors[i][0] = dye.at(s, 1);
			colors[i][1] = dye.at(s, 0);
			colors[i][2] = shade(colors[i][0], covered + (1 - covered) * Math.pow(s, 4));
			x += cos * length / steps;
			y += sin * length / steps;
		}

		for (int i = 0; i <= steps; i++) {
			double[] before = points[Math.max(0, i - 1)][1];
			double[] after = points[Math.min(steps, i + 1)][1];
			double[] n = cross(before, after, points[i][0], points[i][2]);
			double size = Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);

			for (int k = 0; k < 3; k++) {
				// Gewölbt: zum Rand hin kippt das Licht weg.
				double tilt = (k - 1) * 0.42 * size / card;
				double[] a = points[i][0];
				double[] c = points[i][2];
				normals[i][k] = new double[] {n[0] + (c[0] - a[0]) * tilt, n[1] + (c[1] - a[1]) * tilt, n[2] + (c[2] - a[2]) * tilt};
			}
		}

		float[] us = {slotU(slot, 0), slotU(slot, keel), slotU(slot, 1)};

		for (int i = 0; i < steps; i++) {
			float low = slotV((double) i / steps);
			float high = slotV((double) (i + 1) / steps);

			for (int k = 0; k < 2; k++) {
				emit(glowing, shadow, new double[][] {points[i][k], points[i + 1][k], points[i + 1][k + 1], points[i][k + 1]},
						new double[][] {normals[i][k], normals[i + 1][k], normals[i + 1][k + 1], normals[i][k + 1]},
						new int[] {colors[i][k], colors[i + 1][k], colors[i + 1][k + 1], colors[i][k + 1]},
						new float[] {us[k], low, us[k], high, us[k + 1], high, us[k + 1], low});
			}
		}
	}

	/** Vierkantiger Stab entlang der Punkte, wird zum Ende hin dünner. */
	void tube(double[][] path, double from, double to, int color) {
		double[][][] rings = new double[path.length][4][];

		for (int i = 0; i < path.length; i++) {
			double[] before = path[Math.max(0, i - 1)];
			double[] after = path[Math.min(path.length - 1, i + 1)];
			double length = Math.max(1e-6, Math.hypot(after[0] - before[0], after[1] - before[1]));
			double nx = -(after[1] - before[1]) / length;
			double ny = (after[0] - before[0]) / length;
			double radius = from + (to - from) * i / (path.length - 1);

			for (int k = 0; k < 4; k++) {
				double side = k == 0 ? 1 : k == 2 ? -1 : 0;
				double depth = k == 1 ? 1 : k == 3 ? -1 : 0;
				rings[i][k] = new double[] {path[i][0] + nx * side * radius, path[i][1] + ny * side * radius, path[i][2] + depth * radius};
			}
		}

		for (int i = 0; i + 1 < path.length; i++) {
			for (int k = 0; k < 4; k++) {
				int n = (k + 1) % 4;
				quad(false, rings[i][k], rings[i + 1][k], rings[i + 1][n], rings[i][n], color, color, color, color);
			}
		}
	}

	/** Flaches Band entlang der Punkte. */
	void ribbon(boolean glowing, double[][] path, double from, double to, int start, int end) {
		double[] left = null;
		double[] right = null;
		int color = start;

		for (int i = 0; i < path.length; i++) {
			double[] before = path[Math.max(0, i - 1)];
			double[] after = path[Math.min(path.length - 1, i + 1)];
			double length = Math.max(1e-6, Math.hypot(after[0] - before[0], after[1] - before[1]));
			double part = (double) i / (path.length - 1);
			double half = (from + (to - from) * part) / 2;
			double nx = -(after[1] - before[1]) / length * half;
			double ny = (after[0] - before[0]) / length * half;
			double[] nextLeft = {path[i][0] + nx, path[i][1] + ny, path[i][2]};
			double[] nextRight = {path[i][0] - nx, path[i][1] - ny, path[i][2]};
			int next = mix(start, end, part);

			if (left != null) {
				if (glowing) {
					float middle = slotV(0.5);
					quad(true, left, nextLeft, nextRight, right, color, next, next, color, slotU(BEAM, 0), middle, slotU(BEAM, 0), middle,
							slotU(BEAM, 1), middle, slotU(BEAM, 1), middle);
				} else {
					quad(false, left, nextLeft, nextRight, right, color, next, next, color);
				}
			}

			left = nextLeft;
			right = nextRight;
			color = next;
		}
	}

	/** Neonlinie: heller Kern und weicher Schein. */
	void neon(double[][] path, double width, int color, double alpha) {
		ribbon(true, path, width * 6, width * 6, alpha(color, alpha * 0.9), alpha(color, alpha * 0.9));
		ribbon(true, path, width * 2.4, width * 2.4, alpha(0xFFFFFF, alpha * 0.55), alpha(0xFFFFFF, alpha * 0.55));
	}

	/** Länglicher Kristall mit sechs Seiten. */
	void gem(double u, double v, double w, double degrees, double length, double width, int root, int middle, int top) {
		double cos = Math.cos(Math.toRadians(degrees));
		double sin = Math.sin(Math.toRadians(degrees));
		double[] foot = {u, v, w};
		double[] head = {u + cos * length, v + sin * length, w};
		double[][] low = new double[6][];
		double[][] high = new double[6][];

		for (int k = 0; k < 6; k++) {
			double around = Math.PI / 3 * k;
			double across = Math.cos(around) * width / 2;
			double deep = Math.sin(around) * width * 0.38;
			double a = length * 0.22;
			double b = length * 0.68;
			low[k] = new double[] {u + cos * a - sin * across, v + sin * a + cos * across, w + deep};
			high[k] = new double[] {u + cos * b - sin * across * 0.86, v + sin * b + cos * across * 0.86, w + deep * 0.86};
		}

		for (int k = 0; k < 6; k++) {
			int n = (k + 1) % 6;
			// Jede Seite etwas anders, damit die Kanten auch im Schatten zu sehen sind.
			double facet = 0.80 + 0.28 * ((k * 5 % 6) / 5.0);
			int a = shade(root, facet);
			int b = shade(middle, facet);
			int c = shade(top, facet);
			quad(false, foot, low[k], low[n], foot, a, b, b, a);
			quad(false, low[k], high[k], high[n], low[n], b, c, c, b);
			quad(false, high[k], head, head, high[n], c, shade(top, facet * 1.2), shade(top, facet * 1.2), c);
		}
	}

	/** Platte aus einem gewölbten Umriss (Punkte u, v), hinten mit schmaler Fase. */
	void plate(double w, double thick, int color, int edge, double... outline) {
		int count = outline.length / 2;
		double middleU = 0;
		double middleV = 0;

		for (int i = 0; i < count; i++) {
			middleU += outline[i * 2] / count;
			middleV += outline[i * 2 + 1] / count;
		}

		double[] front = {middleU, middleV, w};
		double[] back = {middleU, middleV, w + thick};
		double inset = 0.80;

		for (int i = 0; i < count; i++) {
			int n = (i + 1) % count;
			double[] a = {outline[i * 2], outline[i * 2 + 1], w};
			double[] b = {outline[n * 2], outline[n * 2 + 1], w};
			double[] c = {middleU + (b[0] - middleU) * inset, middleV + (b[1] - middleV) * inset, w + thick};
			double[] d = {middleU + (a[0] - middleU) * inset, middleV + (a[1] - middleV) * inset, w + thick};
			quad(false, front, a, b, front, color, color, color, color);
			quad(false, a, b, c, d, edge, edge, edge, edge);
			quad(false, back, d, c, back, color, color, color, color);
		}
	}

	/** Runder Fleck, am Rand in der zweiten Farbe. */
	void dot(boolean glowing, double u, double v, double w, double radius, int middle, int rim) {
		if (glowing) {
			card(true, LIGHT_DOT, new double[] {u, v, w}, new double[] {radius * 1.8, 0, 0}, new double[] {0, radius * 1.8, 0}, middle);
		} else {
			card(false, DISC, new double[] {u, v, w}, new double[] {radius * 1.06, 0, 0}, new double[] {0, radius * 1.06, 0}, rim);

			if (middle != rim) {
				card(false, DISC, new double[] {u, v, w + 0.0012}, new double[] {radius * 0.72, 0, 0}, new double[] {0, radius * 0.72, 0}, middle);
			}
		}
	}

	/** Leuchtpunkt mit weichem Rand, in zwei Ebenen quer zueinander, damit er von überall zu sehen ist. */
	void spark(double u, double v, double w, double radius, int rgb, double alpha) {
		int color = alpha(mix(rgb, 0xFFFFFF, 0.25), alpha);
		double reach = radius * 1.7;
		card(true, LIGHT_DOT, new double[] {u, v, w}, new double[] {reach, 0, 0}, new double[] {0, reach, 0}, color);
		card(true, LIGHT_DOT, new double[] {u, v, w}, new double[] {0, 0, reach}, new double[] {0, reach, 0}, color);
	}

	private void card(boolean glowing, int slot, double[] at, double[] right, double[] up, int color) {
		double[][] corners = new double[4][3];

		for (int i = 0; i < 4; i++) {
			int x = i == 0 || i == 3 ? -1 : 1;
			int y = i < 2 ? -1 : 1;

			for (int k = 0; k < 3; k++) {
				corners[i][k] = at[k] + right[k] * x + up[k] * y;
			}
		}

		quad(glowing, corners[0], corners[1], corners[2], corners[3], color, color, color, color, slotU(slot, 0), slotV(0), slotU(slot, 1),
				slotV(0), slotU(slot, 1), slotV(1), slotU(slot, 0), slotV(1));
	}

	/** Punkte auf einer weichen Kurve durch alle Stützpunkte (je u, v). */
	static double[][] path(int steps, double w, double... knots) {
		double[][] result = new double[steps + 1][];

		for (int i = 0; i <= steps; i++) {
			double[] point = along((double) i / steps, knots);
			result[i] = new double[] {point[0], point[1], w};
		}

		return result;
	}

	static double[] along(double part, double... knots) {
		int count = knots.length / 2;
		double place = Math.max(0, Math.min(1, part)) * (count - 1);
		int i = Math.min(count - 2, (int) place);
		double t = place - i;
		double[] result = new double[2];

		for (int k = 0; k < 2; k++) {
			double b = knots[i * 2 + k];
			double c = knots[i * 2 + 2 + k];
			double a = i == 0 ? 2 * b - c : knots[i * 2 - 2 + k];
			double d = i + 2 >= count ? 2 * c - b : knots[i * 2 + 4 + k];
			result[k] = 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
		}

		return result;
	}

	/** Immer derselbe Zufallswert (0..1) zur selben Nummer. */
	static double noise(int seed) {
		double value = Math.sin(seed * 12.9898 + 4.1) * 43758.5453;
		return value - Math.floor(value);
	}

	static int mix(int from, int to, double part) {
		double keep = Math.max(0, Math.min(1, part));
		int result = 0;

		for (int shift = 0; shift < 32; shift += 8) {
			result |= (int) ((from >>> shift & 255) * (1 - keep) + (to >>> shift & 255) * keep) << shift;
		}

		return result;
	}

	static int shade(int color, double factor) {
		int result = color & 0xFF000000;

		for (int shift = 0; shift < 24; shift += 8) {
			result |= (int) Math.min(255, (color >> shift & 255) * factor) << shift;
		}

		return result;
	}

	static int alpha(int rgb, double alpha) {
		return StyleConfig.argb(alpha, rgb);
	}
}
