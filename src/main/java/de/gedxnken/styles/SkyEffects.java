package de.gedxnken.styles;

import java.util.Random;

import net.minecraft.client.MinecraftClient;

/** Planet, Polarlichter und Sternschnuppen. Liegen hinter der Landschaft. */
final class SkyEffects {
	private static final double RADIUS = 50;
	private static final double[] PLANET = direction(Math.toRadians(140), Math.toRadians(32));
	private static final double PLANET_SIZE = 6.5;
	private static final double[] SUN = normalize(0.35, 0.35, -0.8);
	private static final int AURORA_STEPS = 280;
	/** Abstände der Vorhänge, damit in jeder Richtung etwas zu sehen ist. */
	private static final double[] AURORA_DEPTH = {-80, -46, -12, 32, 70};
	/** Hält alles innerhalb der Sichtweite; auf den Blickwinkel hat es keinen Einfluss. */
	private static final double AURORA_SCALE = 0.6;
	/** Höhe im Vorhang, Helligkeit, Farbe: rosa Saum, Sauerstoff-Grün, oben rötlich-violett. */
	private static final double[][] AURORA_ROWS = {{0, 0, 0xC86AA0}, {0.03, 0.55, 0x9CF0A8}, {0.10, 1, 0x4DFF9A},
			{0.32, 0.52, 0x35E08C}, {0.62, 0.2, 0x4C8FA8}, {1, 0, 0x7A3F9E}};
	private static final long STAR_SLOT_MS = 1700;
	private static final long STAR_MS = 900;

	private SkyEffects() {
	}

	static void render() {
		if (!SkyRenderer.outdoors(MinecraftClient.getInstance())) {
			return;
		}

		StyleConfig config = StyleConfig.get();
		long now = System.currentTimeMillis();

		if (config.aurora) {
			Draw.paint(Draw.SKY_GLOW, buffer -> aurora(buffer, now % 10_000_000 / 1000.0));
		}

		if (config.planet) {
			// Hintere Ringhälfte, Kugel, vordere Ringhälfte.
			Draw.paint(Draw.SKY_GLOW, SkyEffects::behindPlanet);
			Draw.paint(Draw.SKY_SOLID, SkyEffects::sphere);
			Draw.paint(Draw.SKY_GLOW, buffer -> ring(buffer, true));
		}

		if (config.shootingStars) {
			Draw.paint(Draw.SKY_GLOW, buffer -> shootingStars(buffer, now));
		}
	}

	static void behindPlanet(Mesh buffer) {
		StyleConfig.with("planet", () -> halo(sized(buffer)));
		ring(buffer, false);
	}

	private static Mesh sized(Mesh buffer) {
		return buffer.scaled(PLANET[0] * RADIUS, PLANET[1] * RADIUS, PLANET[2] * RADIUS, StyleConfig.get().tune("planet.size"));
	}

	private static double[] direction(double yaw, double elevation) {
		return new double[] {Math.cos(yaw) * Math.cos(elevation), Math.sin(elevation),
				Math.sin(yaw) * Math.cos(elevation)};
	}

	private static double[] normalize(double x, double y, double z) {
		double length = Math.sqrt(x * x + y * y + z * z);
		return new double[] {x / length, y / length, z / length};
	}

	private static double[] cross(double[] a, double[] b) {
		return normalize(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
	}

	private static double dot(double[] a, double[] b) {
		return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
	}

	/**
	 * Polarlicht: gefaltete Vorhänge, die waagerecht über den Himmel laufen. Feine senkrechte Strahlen
	 * wandern an ihnen entlang, unten sitzt eine scharfe Kante, nach oben läuft das Licht aus.
	 */
	static void aurora(Mesh buffer, double seconds) {
		double time = seconds * StyleConfig.get().tune("aurora.speed");
		double strength = StyleConfig.get().auroraStrength / 100.0;

		for (int curtain = 0; curtain < AURORA_DEPTH.length; curtain++) {
			double[] previous = null;

			for (int i = 0; i <= AURORA_STEPS; i++) {
				double t = (double) i / AURORA_STEPS;
				double[] now = auroraColumn(curtain, t, time);

				if (previous != null) {
					for (int row = 1; row < AURORA_ROWS.length; row++) {
						double[] low = AURORA_ROWS[row - 1];
						double[] high = AURORA_ROWS[row];
						int lowColor = auroraColor(row - 1, t);
						int highColor = auroraColor(row, t);
						auroraPoint(buffer, previous, low, strength, lowColor);
						auroraPoint(buffer, now, low, strength, lowColor);
						auroraPoint(buffer, now, high, strength, highColor);
						auroraPoint(buffer, previous, high, strength, highColor);
					}
				}

				previous = now;
			}
		}
	}

	/** x, Unterkante, z, Höhe und Helligkeit einer senkrechten Linie im Vorhang. */
	private static double[] auroraColumn(int curtain, double t, double time) {
		double along = (t - 0.5) * 210;
		double drift = time * 0.035;
		double phase = curtain * 2.3;
		// Große Schleifen, darüber kleinere Falten.
		double fold = 13 * Math.sin(along * 0.035 + drift + phase) + 5 * Math.sin(along * 0.105 - drift * 2.1 + phase)
				+ 1.6 * Math.sin(along * 0.33 + drift * 4 + phase);
		double x = along + 6 * Math.sin(along * 0.09 + drift * 1.4 + phase * 2);
		double z = AURORA_DEPTH[curtain] + fold;
		double base = 21 + curtain % 2 * 4 + 1.5 * Math.sin(along * 0.05 + phase - drift);

		double rays = 0.55 + 0.45 * noise(along * 1.1 + time * 0.55 + curtain * 40);
		double fine = 0.7 + 0.3 * noise(along * 3.7 - time * 0.9 + curtain * 90);
		double patches = Math.max(0, noise(along * 0.055 + time * 0.045 + curtain * 17) * 1.5 - 0.22);
		double ends = Math.sin(Math.PI * t);
		double height = 17 + 12 * noise(along * 0.5 + time * 0.25 + curtain * 60);
		return new double[] {x * AURORA_SCALE, base * AURORA_SCALE, z * AURORA_SCALE, height * AURORA_SCALE, 0.95 * rays * fine * patches * ends};
	}

	/** Mit eigener Farbe bleibt nur der untere Saum heller. */
	private static int auroraColor(int row, double t) {
		if (!StyleConfig.get().hasOwn("aurora")) {
			return (int) AURORA_ROWS[row][2];
		}

		int rgb = StyleConfig.get().rgb("aurora", t);
		return row < 2 ? StyleEffects.white(rgb) : rgb;
	}

	private static void auroraPoint(Mesh buffer, double[] column, double[] row, double strength, int rgb) {
		StyleEffects.vertex(buffer, column[0], column[1] + column[3] * row[0], column[2],
				column[4] * row[1] * strength, rgb);
	}

	/** Weiches Zufallsrauschen (0..1) entlang einer Linie. */
	private static double noise(double x) {
		long cell = (long) Math.floor(x);
		double part = x - cell;
		part = part * part * (3 - 2 * part);
		return random(cell) * (1 - part) + random(cell + 1) * part;
	}

	private static double random(long cell) {
		long h = cell * 0x9E3779B97F4A7C15L;
		h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
		return ((h ^ h >>> 29) & 0xFFFF) / 65535.0;
	}

	private static void point(Mesh buffer, double[] direction, double alpha, int rgb) {
		StyleEffects.vertex(buffer, direction[0] * RADIUS, direction[1] * RADIUS, direction[2] * RADIUS, alpha, rgb);
	}

	/** Weicher Schein um den Planeten. */
	private static void halo(Mesh buffer) {
		double[] right = cross(PLANET, new double[] {0, 1, 0});
		double[] up = cross(right, PLANET);
		int segments = 48;
		int rgb = StyleConfig.get().rgb("planet", 0);

		for (int i = 0; i < segments; i++) {
			for (int k = 0; k < 4; k++) {
				double angle = (i + (k == 1 || k == 2 ? 1 : 0)) * 2 * Math.PI / segments;
				double size = PLANET_SIZE * (k < 2 ? 0.95 : 1.45);
				double x = Math.cos(angle) * size;
				double y = Math.sin(angle) * size;
				StyleEffects.vertex(buffer, PLANET[0] * RADIUS + right[0] * x + up[0] * y,
						PLANET[1] * RADIUS + right[1] * x + up[1] * y, PLANET[2] * RADIUS + right[2] * x + up[2] * y,
						k < 2 ? 0.45 : 0, rgb);
			}
		}
	}

	static void sphere(Mesh out) {
		Mesh buffer = sized(out);
		int rows = 24;
		int columns = 40;

		for (int row = 0; row < rows; row++) {
			for (int column = 0; column < columns; column++) {
				double[][] normals = new double[4][];
				double facing = 0;

				for (int k = 0; k < 4; k++) {
					double theta = (row + (k == 1 || k == 2 ? 1 : 0)) * Math.PI / rows;
					double phi = (column + (k >= 2 ? 1 : 0)) * 2 * Math.PI / columns;
					normals[k] = new double[] {Math.sin(theta) * Math.cos(phi), Math.cos(theta),
							Math.sin(theta) * Math.sin(phi)};
					facing = Math.min(facing, dot(normals[k], PLANET));
				}

				// Ohne Tiefentest darf nur die zugewandte Seite gezeichnet werden.
				if (facing > -0.02) {
					continue;
				}

				for (double[] normal : normals) {
					double band = 0.5 + 0.5 * Math.sin(normal[1] * 14 + Math.sin(normal[0] * 4) * 0.8);
					double light = 0.10 + 0.90 * Math.max(0, dot(normal, SUN));
					double rim = Math.pow(1 - Math.min(1, Math.abs(dot(normal, PLANET))), 3) * 0.5;
					int red = channel((0.35 + 0.35 * band) * light + rim * 0.4);
					int green = channel((0.16 + 0.22 * band) * light + rim * 0.7);
					int blue = channel((0.55 + 0.25 * band) * light + rim);
					StyleEffects.vertex(buffer, PLANET[0] * RADIUS + normal[0] * PLANET_SIZE,
							PLANET[1] * RADIUS + normal[1] * PLANET_SIZE, PLANET[2] * RADIUS + normal[2] * PLANET_SIZE, 1,
							red << 16 | green << 8 | blue);
				}
			}
		}
	}

	private static int channel(double value) {
		return (int) (Math.max(0, Math.min(1, value)) * 255);
	}

	static void ring(Mesh out, boolean front) {
		Mesh buffer = sized(out);
		double[] axis = normalize(0.35, 1, 0.25);
		double[] u = cross(axis, new double[] {1, 0, 0});
		double[] v = cross(axis, u);
		int segments = 96;

		for (int i = 0; i < segments; i++) {
			double middle = (i + 0.5) * 2 * Math.PI / segments;
			double toward = -(Math.cos(middle) * dot(u, PLANET) + Math.sin(middle) * dot(v, PLANET));

			if (toward > 0 != front) {
				continue;
			}

			boolean own = StyleConfig.get().hasOwn("planet");
			int rgb = StyleConfig.get().rgb("planet", (double) i / segments);
			band(buffer, u, v, i, segments, 1.35, 1.62, 0.55, own ? rgb : 0xB48CFF);
			band(buffer, u, v, i, segments, 1.68, 1.95, 0.4, own ? StyleEffects.white(rgb) : 0x7FE7FF);
			band(buffer, u, v, i, segments, 1.98, 2.1, 0.25, own ? rgb : 0xFF8CE0);
		}
	}

	private static void band(Mesh buffer, double[] u, double[] v, int segment, int segments, double inner,
			double outer, double alpha, int rgb) {
		for (int k = 0; k < 4; k++) {
			double angle = (segment + (k == 1 || k == 2 ? 1 : 0)) * 2 * Math.PI / segments;
			double size = PLANET_SIZE * (k < 2 ? inner : outer);
			double x = Math.cos(angle) * size;
			double y = Math.sin(angle) * size;
			StyleEffects.vertex(buffer, PLANET[0] * RADIUS + u[0] * x + v[0] * y, PLANET[1] * RADIUS + u[1] * x + v[1] * y,
					PLANET[2] * RADIUS + u[2] * x + v[2] * y, alpha, rgb);
		}
	}

	/** Alle paar Sekunden eine; Ort und Bahn folgen aus dem Zeitabschnitt. */
	static void shootingStars(Mesh out, long now) {
		StyleConfig.with("shootingStars", () -> flyingStars(out, now));
	}

	private static void flyingStars(Mesh buffer, long now) {
		long slot = now / STAR_SLOT_MS;
		Random random = new Random(slot * 7919);
		double t = (double) (now % STAR_SLOT_MS) / STAR_MS;

		if (t > 1 || random.nextInt(3) == 0) {
			return;
		}

		shootingStar(buffer, random, t);
	}

	/** Eine einzelne für die Vorschau, immer an derselben Stelle. */
	static void star(Mesh buffer, double t) {
		if (t <= 1) {
			star(buffer, -Math.PI / 2 - 0.4, 0.45, 0.8, 0.25, t);
		}
	}

	private static void shootingStar(Mesh buffer, Random random, double t) {
		double yaw = random.nextDouble() * 2 * Math.PI;
		double elevation = 0.5 + random.nextDouble() * 0.7;
		double turn = (random.nextBoolean() ? 1 : -1) * (0.35 + random.nextDouble() * 0.35);
		double fall = 0.12 + random.nextDouble() * 0.2;
		star(buffer, yaw, elevation, turn, fall, t);
	}

	private static void star(Mesh buffer, double yaw, double elevation, double turn, double fall, double t) {
		double tail = Math.max(0, t - 0.28);
		double[] head = direction(yaw + turn * t, elevation - fall * t);
		double[] end = direction(yaw + turn * tail, elevation - fall * tail);
		double[] along = normalize(head[0] - end[0], head[1] - end[1], head[2] - end[2]);
		double[] side = cross(along, head);
		double alpha = Math.sin(Math.PI * Math.min(1, t));

		for (int layer = 0; layer < 2; layer++) {
			double width = layer == 0 ? 0.0028 : 0.009;
			int rgb = layer == 0 ? 0xFFFFFF : StyleConfig.get().rgb("shootingStars", 0);
			double strength = alpha * (layer == 0 ? 1 : 0.4);
			point(buffer, shift(end, side, 0), 0, rgb);
			point(buffer, shift(head, side, -width), strength, rgb);
			point(buffer, shift(head, along, width * 2), strength, rgb);
			point(buffer, shift(head, side, width), strength, rgb);
		}
	}

	private static double[] shift(double[] from, double[] direction, double amount) {
		return new double[] {from[0] + direction[0] * amount, from[1] + direction[1] * amount,
				from[2] + direction[2] * amount};
	}
}
