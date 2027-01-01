package de.gedxnken.styles;

import static de.gedxnken.styles.WingBuilder.along;
import static de.gedxnken.styles.WingBuilder.alpha;
import static de.gedxnken.styles.WingBuilder.mix;
import static de.gedxnken.styles.WingBuilder.noise;
import static de.gedxnken.styles.WingBuilder.path;
import static de.gedxnken.styles.WingBuilder.shade;

import java.util.List;

import de.gedxnken.styles.WingBuilder.Tip;

/** Alle Flügel: 30 für den Rücken und 15 besondere anstelle der Elytra. */
final class WingModels {
	private static final int GOLD = 0xFFD8AE52;
	private static final int STEEL = 0xFFA4ADBA;
	private static final int DARK = 0xFF1B1D24;
	private static final int BONE = 0xFFE4DCC6;
	private static final int WHITE = 0xFFFFFFFF;

	/** Gewählte Farben; main wandert beim Regenbogen mit phase durch die Farbtöne. */
	interface Ink {
		int main(double phase);

		/** Farbe der Spitzen oder fallback, wenn keine gewählt ist. */
		int tip(double phase, int fallback);

		default int main() {
			return main(0);
		}

		default int soft(double phase, double white) {
			return mix(main(phase), WHITE, white);
		}

		default int deep(double phase, double black) {
			return mix(main(phase), 0xFF0B0C11, black);
		}
	}

	@FunctionalInterface
	interface Build {
		void run(WingBuilder b, Ink c);
	}

	/** color gilt, solange keine eigene gewählt ist; beat ist, wie schnell die Flügel schlagen, swing wie weit. */
	record Model(String name, int color, double beat, double swing, Build build) {
	}

	static final List<Model> WINGS = List.of(
			new Model("Engel", 0xF2F4F8, 1, 1, WingModels::angel),
			new Model("Erzengel", 0xF2F4F8, 0.8, 0.9, WingModels::archangel),
			new Model("Seraph", 0xFFE7B0, 0.8, 0.8, WingModels::seraph),
			new Model("Gefallener Engel", 0x9A2030, 0.8, 0.9, WingModels::fallen),
			new Model("Rabe", 0x5B6CFF, 1, 1, WingModels::raven),
			new Model("Pfau", 0x18A878, 0.7, 0.8, WingModels::peacock),
			new Model("Schmetterling", 0x2C8CFF, 1.7, 1.9, WingModels::butterfly),
			new Model("Fee", 0xFF7ADB, 2.4, 1.4, WingModels::fairy),
			new Model("Dämon", 0xFF3344, 0.9, 1, WingModels::demon),
			new Model("Buntglas", 0xFF5A4A, 0.8, 0.9, WingModels::glass));

	static final List<Model> ELYTRA = List.of(
			new Model("Phönix", 0xFF5A14, 1, 1, WingModels::phoenix),
			new Model("Lichtengel", 0xFFD04A, 0.8, 0.9, WingModels::light),
			new Model("Galaxie", 0x7A4CFF, 0.8, 0.9, WingModels::galaxy),
			new Model("Gewitter", 0x4AA8FF, 0.9, 1, WingModels::storm),
			new Model("Regenbogen", 0xFFFFFF, 1, 1, WingModels::rainbow));

	private WingModels() {
	}

	// ---------------------------------------------------------------- Federn

	/** row 0 sind die Schwungfedern, danach die Deckfedern; t läuft vom Körper nach außen, s bis zur Spitze, x zum Rand. */
	@FunctionalInterface
	private interface Plume {
		int at(int row, double t, double s, double x);
	}

	private static final class Plumage {
		double[] arm = {0, 0, 0.12, 0.38, 0.36, 0.68, 0.66, 0.70};
		int flights = 21;
		double outer = -8;
		double inner = -84;
		double longest = 1.18;
		double shortest = 0.60;
		double width = 0.150;
		Tip tip = Tip.ROUND;
		Tip coverTip = Tip.ROUND;
		int rows = 3;
		double bend = -34;
		/** Unregelmäßig und mit Lücken. */
		double ragged;
		boolean shoulder = true;
		/** Wie weit die äußeren Spitzen auseinanderstehen. */
		double fingers = 0.55;
		/** Wie stark die Deckfedern zur Flügelspitze hin kürzer werden. */
		double taper = 0.50;
		/** Wie viele kleine Federn herabschweben. */
		int drift = 4;
		/** Mehr Abschnitte für Schwungfedern mit Muster. */
		int detail = 1;

		/** Punkt auf der Schwungfeder bei t, s läuft vom Kiel zur Spitze. */
		double[] point(double t, double s) {
			double[] at = along(0.05 + 0.95 * t, arm);
			double length = length(t);
			int steps = 8;

			for (int i = 0; i < steps; i++) {
				double direction = Math.toRadians(angle(t) + bend * (0.75 + 0.5 * t) * s * i / steps);
				at[0] += Math.cos(direction) * length * s / steps;
				at[1] += Math.sin(direction) * length * s / steps;
			}

			return at;
		}

		/** Mittellinie einer Schwungfeder von from bis to. */
		double[][] line(double t, double from, double to, double w) {
			double[][] line = new double[7][];

			for (int i = 0; i < 7; i++) {
				double[] at = point(t, from + (to - from) * i / 6);
				line[i] = new double[] {at[0], at[1], w};
			}

			return line;
		}

		double angle(double t) {
			return inner + (outer - inner) * Math.pow(t, 0.85);
		}

		double length(double t) {
			// Innen ein ruhiger Saum, ab der Hand werden die Federn deutlich länger.
			double hand = Math.max(0, Math.min(1, (t - 0.35) / 0.45));
			return shortest + (longest - shortest) * (0.25 * t + 0.75 * hand * hand * (3 - 2 * hand)) * (1 - 0.13 * Math.pow(t, 8));
		}

		void build(WingBuilder b, Plume dye) {
			b.detail = detail;

			b.shadows = WingBuilder.Shade.NONE;

			for (int i = flights - 1; i >= 0; i--) {
				double t = (double) i / (flights - 1);
				b.shadows = WingBuilder.Shade.BESIDE;
				double chance = noise(i * 3 + 1);

				if (ragged > 0 && chance < ragged * 0.22) {
					continue;
				}

				double[] root = along(0.05 + 0.95 * t, arm);
				double sway = Math.sin(b.time * 1.7 - t * 3) * 1.6;
				double length = length(t) * (1 - ragged * 0.35 * noise(i * 5 + 2));
				b.feather(false, root[0], root[1], -0.004 - i * 0.0040, angle(t) + sway + ragged * 16 * (chance - 0.5), length,
						width * (1.24 - fingers * Math.max(0, t - 0.35)), bend * (0.75 + 0.5 * t), tip,
						(s, x) -> shade(dye.at(0, t, s, x), 0.93 + 0.12 * chance));
			}

			b.detail = 1;
			double[] share = {0.56, 0.38, 0.24};

			for (int row = 1; row <= rows; row++) {
				int count = (int) (flights * (0.95 + row * 0.18));
				double part = share[row - 1];
				int number = row;

				for (int i = count - 1; i >= 0; i--) {
					double t = (double) i / (count - 1);

					if (ragged > 0 && noise(i * 7 + row * 31) < ragged * 0.16) {
						continue;
					}

					// An der Flügelspitze liegen die Federn dicht, dort würden sich die Schatten stapeln.
					b.shadows = t < 0.8 ? WingBuilder.Shade.BELOW : WingBuilder.Shade.NONE;
					double[] root = along(0.02 + 0.96 * t, arm);
					double sway = Math.sin(b.time * 1.7 - t * 3 - row) * 1.1;
					b.feather(false, root[0], root[1] + 0.008 * row, 0.002 + row * 0.013 - i * 0.0004, angle(t) + 4 + sway
							+ ragged * 14 * (noise(i + row * 50) - 0.5), length(t) * part * (1 - taper * t * t * t) + 0.03, width * (1.02 - row * 0.14), bend * 0.5,
							coverTip, (s, x) -> dye.at(number, t, s, x));
				}
			}

			if (shoulder) {
				// Kurze Federn und darüber weiche Daunen decken den Arm ab, sie folgen seiner Richtung.
				for (int row = 0; row < 2; row++) {
					int count = row == 0 ? 17 : 13;

					for (int i = count - 1; i >= 0; i--) {
						double t = (double) i / (count - 1);
						b.shadows = row == 0 && t < 0.7 ? WingBuilder.Shade.BELOW : WingBuilder.Shade.NONE;
						double[] root = along(t * 0.93, arm);
						double[] next = along(Math.min(1, t * 0.93 + 0.05), arm);
						double heading = Math.toDegrees(Math.atan2(next[1] - root[1], next[0] - root[0]));
						b.feather(false, root[0], root[1] + 0.010 + 0.004 * row, 0.052 + row * 0.008 - i * 0.0003, heading - 58 + row * 34,
								(0.170 - 0.020 * row) * (1 - 0.70 * t * t) * Math.min(1, longest / 0.6), 0.110 * (1 - 0.45 * t * t) * Math.min(1, longest / 0.6), -18,
								row == 0 ? coverTip : Tip.DOWN, (s, x) -> dye.at(4, t, s, x));
					}
				}
			}

			b.shadows = WingBuilder.Shade.NONE;

			for (int i = 0; i < Math.round(drift * b.dust); i++) {
				// Einzelne Federn lösen sich und schaukeln zu Boden.
				double life = (b.time * (0.10 + 0.05 * noise(i + 2)) + noise(i + 9)) % 1;
				double sway = Math.sin(b.time * 1.5 + i * 2.1);
				double seen = Math.min(1, Math.sin(Math.PI * life) * 2.2);
				double phase = noise(i + 70);
				b.feather(false, 0.25 + 0.85 * noise(i + 30) + sway * 0.10, 0.10 - life * 1.35, 0.10 + 0.16 * noise(i + 50), -90 + sway * 55 + 60 * (phase - 0.5), 0.21, 0.062, 30,
						Tip.POINTED, (s, x) -> alpha(dye.at(0, phase, s, x), seen));
			}
		}
	}

	/** Weiche Federn: am Kiel dunkler, zum Rand heller, die Spitzen in der zweiten Farbe. */
	private static Plume soft(Ink c, double tipStart) {
		return (row, t, s, x) -> {
			// Am Ansatz tiefer und satter, zur Spitze hin hell; helle Federn bekommen kühle Schatten.
			int main = c.main(t * 0.35);
			int depth = mix(c.deep(t * 0.35, 0.30), 0xFF6F86C8, 0.30);
			int base = mix(depth, mix(main, WHITE, 0.03 * row), Math.min(1, 0.45 + 0.09 * row + 0.75 * s));
			int tip = c.tip(t * 0.35, c.soft(t * 0.35, 0.45));
			double part = row == 0 ? Math.max(0, (s - tipStart) / (1 - tipStart)) : Math.max(0, (s - 0.7) / 0.3) * 0.55;
			return mix(base, tip, part);
		};
	}

	private static void angel(WingBuilder b, Ink c) {
		new Plumage().build(b, soft(c, 0.55));
		glitter(b, c, 7, 0.95, 0.3);
	}

	/** Die große Form mit spitzen Schwungfedern, Grundlage für mehrere Flügel. */
	private static Plumage grand() {
		Plumage p = new Plumage();
		p.arm = new double[] {0, 0, 0.14, 0.42, 0.42, 0.74, 0.80, 0.74};
		p.longest = 1.14;
		p.shortest = 0.54;
		p.flights = 22;
		p.outer = 4;
		p.bend = -20;
		p.tip = Tip.POINTED;
		p.coverTip = Tip.POINTED;
		p.taper = 0.62;
		return p;
	}

	private static void archangel(WingBuilder b, Ink c) {
		Plumage p = grand();
		p.shoulder = false;
		p.build(b, soft(c, 0.6));
		b.material = WingBuilder.METAL;
		b.gloss = 0.22;
		filigree(b, c, p);
		b.material = WingBuilder.METAL;
		armor(b, p.arm, 8, GOLD, shade(GOLD, 1.25));
		b.gloss = 0.10;
		gems(b, c, p);
		glitter(b, c, 7, 0.95, 0.3);
	}

	/** Eine Reihe goldener Federn unter den Platten. */
	private static void filigree(WingBuilder b, Ink c, Plumage p) {
		b.shadows = WingBuilder.Shade.BELOW;

		for (int i = 13; i >= 0; i--) {
			double t = 0.04 + 0.92 * i / 13;
			double[] at = along(t, p.arm);
			b.feather(false, at[0], at[1], 0.050 - i * 0.0006, p.angle(t) + 6, 0.21 - 0.05 * t, 0.092, -8, Tip.POINTED,
					(s, x) -> shade(mix(0xFF9A6F22, 0xFFFFDF8E, 0.25 + 0.75 * s), 1 - 0.08 * x));
		}

		b.shadows = WingBuilder.Shade.NONE;
	}

	/** Geschliffene Steine auf den Platten. */
	private static void gems(WingBuilder b, Ink c, Plumage p) {
		for (int i = 0; i < 4; i++) {
			double t = 0.12 + i * 0.25;
			double[] at = along(t, p.arm);
			double[] next = along(t + 0.02, p.arm);
			double heading = Math.toDegrees(Math.atan2(next[1] - at[1], next[0] - at[0]));
			double cos = Math.cos(Math.toRadians(heading));
			double sin = Math.sin(Math.toRadians(heading));
			b.dot(false, at[0], at[1], 0.098, 0.034, shade(GOLD, 1.2), 0xFF8A6320);
			b.gem(at[0] - cos * 0.040, at[1] - sin * 0.040, 0.102, heading, 0.080, 0.046, c.tip(0, 0xFF5AA8E8), c.tip(0, 0xFF8CC8F6), WHITE);
			b.spark(at[0], at[1], 0.118, 0.040, c.tip(0, 0xFF9AD2FF), 0.35 + 0.25 * Math.sin(b.time * 2 + i));
		}
	}



	/** Überlappende Metallplatten entlang des Arms. */
	private static void armor(WingBuilder b, double[] arm, int count, int color, int edge) {
		b.material = WingBuilder.METAL;
		for (int i = 0; i < count; i++) {
			double t = (double) i / count;
			double[] from = along(t, arm);
			double[] to = along(Math.min(1, t + 1.06 / count), arm);
			double length = Math.hypot(to[0] - from[0], to[1] - from[1]);
			double du = (to[0] - from[0]) / length;
			double dv = (to[1] - from[1]) / length;
			double wide = 0.074 - i * 0.028 / count;
			b.plate(0.044 + (count - i) * 0.005, 0.026, shade(color, i % 2 == 0 ? 1 : 0.84), shade(edge, 0.72), from[0] - dv * wide, from[1] + du * wide, to[0] - dv * wide * 0.7,
					to[1] + du * wide * 0.7, to[0] + du * 0.035, to[1] + dv * 0.035, to[0] + dv * wide, to[1] - du * wide,
					from[0] + dv * wide * 1.25, from[1] - du * wide * 1.25);
		}
	}

	private static void seraph(WingBuilder b, Ink c) {
		// Drei Paare: das obere hoch über dem Kopf, das mittlere weit, das untere bis zu den Füßen.
		double[][] pairs = {{-62, 0.80, -0.10, -0.050}, {-10, 0.96, 0.02, -0.010}, {42, 0.84, 0.14, 0.030}};

		for (double[] pair : pairs) {
			b.part(pair[0], pair[1], pair[2], pair[3]);
			Plumage p = new Plumage();
			p.arm = new double[] {0, 0, 0.20, 0.20, 0.44, 0.28, 0.72, 0.22};
			p.flights = 16;
			p.rows = 3;
			p.outer = 0;
			p.inner = -72;
			p.longest = 0.94;
			p.shortest = 0.34;
			p.width = 0.140;
			p.bend = -16;
			p.fingers = 0.45;
			p.tip = Tip.POINTED;
			p.drift = pair[0] == -10 ? 3 : 0;
			p.build(b, soft(c, 0.5));
		}

		b.part(0, 1, 0, 0);
		b.spark(0.02, 0.06, 0.08, 0.20, c.tip(0, GOLD), 0.55);
		glitter(b, c, 14, 1.0, 0.6);
	}


	private static void fallen(WingBuilder b, Ink c) {
		Plumage p = new Plumage();
		p.ragged = 1;
		p.tip = Tip.POINTED;
		p.coverTip = Tip.POINTED;
		p.longest = 1.16;
		p.build(b, (row, t, s, x) -> mix(mix(c.deep(t * 0.35, 0.86), c.deep(t * 0.35, 0.62), 0.25 * row + 0.2 * x),
				c.tip(t * 0.35, c.main(t * 0.35)), row == 0 ? Math.pow(s, 4) * 0.9 : Math.pow(s, 3) * 0.35));
	}

	private static void raven(WingBuilder b, Ink c) {
		Plumage p = new Plumage();
		p.tip = Tip.POINTED;
		p.flights = 21;
		p.longest = 1.14;
		p.fingers = 0.8;
		b.gloss = 0.30;
		// Schwarz, das je nach Feder in der Farbe schimmert.
		p.build(b, (row, t, s, x) -> mix(0xFF14151B, c.tip(t + s * 0.3, c.main(t + s * 0.3)),
				0.10 + 0.34 * Math.pow(Math.max(0, Math.sin(s * 3.4 + t * 5 + row + b.time * 0.5)), 3) + 0.10 * x));
	}

	private static void peacock(WingBuilder b, Ink c) {
		b.gloss = 0.35;

		for (int row = 0; row < 3; row++) {
			int count = 13 - row * 2;

			for (int i = 0; i < count; i++) {
				double t = (double) i / (count - 1);
				double degrees = -94 + 162 * t + row * 4 + Math.sin(b.time * 1.2 + i * 0.7 + row) * 1.6;
				double length = (1.22 - row * 0.30) * (0.88 + 0.16 * Math.sin(t * Math.PI));
				double[] root = along(0.15 + t * 0.7, 0, 0, 0.10, 0.16, 0.22, 0.24, 0.34, 0.22);
				double phase = t * 0.5;
				double w = -0.06 + row * 0.024 - i * 0.0012;
				b.feather(false, root[0], root[1], w, degrees, length, 0.215 - row * 0.025, 6, Tip.PEACOCK, (s, x) -> mix(mix(c.deep(phase, 0.25),
						c.main(phase), s), c.tip(phase, mix(GOLD, c.main(phase), 0.45)), Math.max(0, s - 0.55) * 1.3));
				double reach = Math.toRadians(degrees + 3);
				double size = 0.215 - row * 0.03;
				// Das Auge sitzt in der runden Spitze, in seinen eigenen Farben.
				b.feather(false, root[0] + Math.cos(reach) * (length - size * 1.12), root[1] + Math.sin(reach) * (length - size * 1.12), w + 0.010,
						degrees + 5, size, size * 0.86, 0, Tip.EYE, (s, x) -> mix(WHITE, c.soft(phase, 0.2), 0.12));
			}
		}

		Plumage p = new Plumage();
		p.arm = new double[] {0, 0, 0.12, 0.20, 0.28, 0.28, 0.44, 0.20};
		p.flights = 9;
		p.rows = 2;
		p.outer = 12;
		p.longest = 0.34;
		p.shortest = 0.26;
		p.width = 0.120;
		p.drift = 0;
		p.build(b, (row, t, s, x) -> mix(c.deep(t * 0.35, 0.50), c.tip(t * 0.35, c.main(t * 0.35)), 0.30 + 0.5 * s));
		glitter(b, c, 10, 0.95, 0.4);
	}


	// ---------------------------------------------------------------- Flughäute

	private static final class Membrane {
		double[] elbow = {0.25, 0.26};
		double[] wrist = {0.44, 0.62};
		/** Je Finger Winkel und Länge, von außen nach innen. */
		double[][] fingers = {{12, 0.98}, {-18, 0.92}, {-48, 0.80}, {-80, 0.74}};
		double[] hip = {0.05, -0.36};
		double scallop = 0.24;
		double bow = 12;
		double bone = 0.026;
		boolean torn;
		boolean claws = true;
		boolean skin = true;
		int rows = 9;

		double[] finger(int index, double s) {
			if (index == fingers.length) {
				// Innerer Rand: vom Handgelenk am Ellbogen vorbei bis zur Hüfte.
				return along(s, wrist[0], wrist[1], elbow[0], elbow[1] - 0.03, 0.05, 0.02, hip[0], hip[1]);
			}

			double degrees = fingers[index][0];
			double length = fingers[index][1];
			double u = wrist[0];
			double v = wrist[1];
			int steps = 6;

			for (int i = 0; i < steps; i++) {
				double part = Math.min(1, Math.max(0, s * steps - i));
				double direction = Math.toRadians(degrees + bow - bow * 2.4 * i / steps);
				u += Math.cos(direction) * length / steps * part;
				v += Math.sin(direction) * length / steps * part;
			}

			return new double[] {u, v};
		}

		double[] point(WingBuilder b, int index, double s, double t) {
			double cut = scallop * Math.sin(Math.PI * t);

			if (torn) {
				cut += 0.20 * noise((int) (t * 8 + 0.5) + index * 40) * Math.min(1, Math.sin(Math.PI * t) * 3);
			}

			double reach = s * (1 - cut);
			double[] a = finger(index, reach);
			double[] c = finger(index + 1, reach);
			double sag = Math.sin(Math.PI * t) * s * (0.055 + 0.018 * Math.sin(b.time * 2.2 + index + s * 3));
			return new double[] {a[0] + (c[0] - a[0]) * t, a[1] + (c[1] - a[1]) * t, sag};
		}

		void build(WingBuilder b, int bones, WebDye dye) {
			b.material = WingBuilder.HIDE;

			if (skin) {
				for (int i = 0; i < fingers.length; i++) {
					int web = i;
					b.surface(false, rows, 8, (s, t) -> point(b, web, s, t), (s, t) -> dye.at(web, s, t));
				}
			}

			b.material = WingBuilder.GRAIN;
			double[][] arm = path(5, 0.012, 0, 0, elbow[0] * 0.55, elbow[1] * 0.42, elbow[0], elbow[1]);
			b.tube(arm, bone * 1.7, bone * 1.35, bones);
			b.tube(path(4, 0.012, elbow[0], elbow[1], wrist[0], wrist[1]), bone * 1.35, bone * 1.2, bones);
			b.gem(elbow[0] - 0.02, elbow[1] - 0.05, 0.012, 60, 0.12, bone * 3.6, bones, bones, shade(bones, 1.15));
			b.gem(wrist[0] - 0.02, wrist[1] - 0.06, 0.012, 65, 0.13, bone * 3.6, bones, bones, shade(bones, 1.15));

			for (int i = 0; i < fingers.length; i++) {
				double[][] line = new double[9][];

				for (int k = 0; k < 9; k++) {
					double[] at = finger(i, k / 8.0);
					line[k] = new double[] {at[0], at[1], 0.010};
				}

				b.tube(line, bone, bone * 0.28, bones);
				// Gelenke.
				double[] joint = finger(i, 0.45);
				b.dot(false, joint[0], joint[1], 0.012 + bone * 0.85, bone * 1.05, shade(bones, 1.15), shade(bones, 0.9));
			}

			if (claws) {
				claw(b, wrist[0], wrist[1] + 0.02, 78, 0.20);
				claw(b, wrist[0] - 0.02, wrist[1] + 0.01, 118, 0.13);
			}
		}
	}

	@FunctionalInterface
	private interface WebDye {
		int at(int web, double s, double t);
	}

	private static void claw(WingBuilder b, double u, double v, double degrees, double length) {
		double[][] line = new double[6][];

		for (int i = 0; i < 6; i++) {
			line[i] = new double[] {u, v, 0.014 + 0.05 * Math.pow(i / 5.0, 2)};
			double direction = Math.toRadians(degrees - i * 15);
			u += Math.cos(direction) * length / 5;
			v += Math.sin(direction) * length / 5;
		}

		b.tube(line, length * 0.17, 0.002, BONE);
	}

	/** Haut zwischen den Fingern: an den Knochen dunkler, mit feinen Adern. */
	private static WebDye hide(Ink c, double dark, double alpha) {
		return (web, s, t) -> {
			double middle = Math.sin(Math.PI * t);
			int base = mix(c.deep(web * 0.12 + s * 0.2, dark + 0.18), c.deep(web * 0.12 + s * 0.2, dark - 0.12), middle);
			int tip = c.tip(web * 0.12, c.deep(web * 0.12, dark * 0.4));
			return alpha(mix(base, tip, Math.pow(s, 3) * 0.85), alpha);
		};
	}

	private static void veins(WingBuilder b, Membrane m, boolean glowing, int from, int to, double width) {
		for (int web = 0; web < m.fingers.length; web++) {
			for (int k = 0; k < 3; k++) {
				double target = 0.26 + k * 0.24;
				double[][] line = new double[8][];

				for (int i = 0; i < 8; i++) {
					double s = 0.10 + i * 0.115;
					double t = target + (0.5 - target) * 0.5 * (1 - s) + 0.035 * Math.sin(i * 2.1 + web * 3 + k);
					double[] point = m.point(b, web, s, t);
					line[i] = new double[] {point[0], point[1], point[2] + 0.005};
				}

				b.ribbon(glowing, line, width, width * 0.3, from, to);
			}
		}
	}

	private static void demon(WingBuilder b, Ink c) {
		Membrane m = new Membrane();
		m.elbow = new double[] {0.20, 0.34};
		m.wrist = new double[] {0.36, 0.80};
		m.fingers = new double[][] {{24, 0.86}, {-12, 0.98}, {-46, 1.00}, {-74, 0.96}};
		m.scallop = 0.32;
		m.bone = 0.030;
		int black = 0xFF17141A;
		m.build(b, black, (web, s, t) -> mix(c.deep(web * 0.12, 0.72), c.tip(web * 0.12, c.main(web * 0.12)),
				Math.pow(s, 2.2) * 0.85 * (0.55 + 0.45 * Math.sin(Math.PI * t))));
		veins(b, m, false, 0xFF120F15, c.deep(0, 0.4), 0.014);

		// Stacheln an den Fingerspitzen und am Arm.
		for (int i = 0; i < m.fingers.length; i++) {
			double[] end = m.finger(i, 0.96);
			b.gem(end[0], end[1], 0.01, m.fingers[i][0] - 14, 0.15, 0.036, black, 0xFF4A4038, BONE);
		}

		for (int i = 0; i < 4; i++) {
			double[] at = along(0.18 + i * 0.2, 0, 0, m.elbow[0], m.elbow[1], m.wrist[0], m.wrist[1]);
			b.gem(at[0], at[1], 0.012, 142, 0.11, 0.04, black, 0xFF4A4038, BONE);
		}
	}

	private static void bones(WingBuilder b, Ink c) {
		Membrane m = new Membrane();
		m.skin = false;
		m.bone = 0.030;
		m.build(b, BONE, (web, s, t) -> 0);

		for (int i = 0; i < m.fingers.length; i++) {
			// Gelenkköpfe und Rippen zwischen den Fingern.
			for (int k = 1; k < 4; k++) {
				double[] at = m.finger(i, k * 0.27);
				b.gem(at[0] - 0.035, at[1], 0.012, 0, 0.07, 0.072, BONE, shade(BONE, 0.9), BONE);
			}

			double[] end = m.finger(i, 0.98);
			b.gem(end[0], end[1], 0.01, m.fingers[i][0] - 14, 0.16, 0.034, BONE, c.main(i * 0.1), c.tip(i * 0.1, c.soft(i * 0.1, 0.3)));
		}

		// Reste der Haut.
		for (int web = 0; web < m.fingers.length; web++) {
			int number = web;
			b.surface(false, 7, 8, (s, t) -> m.point(b, number, s * (0.34 + 0.22 * noise((int) (t * 8 + 0.5) * 3 + number * 11)), t),
					(s, t) -> alpha(c.deep(number * 0.12, 0.35 + 0.25 * s), 0.92 - 0.25 * s));
		}
	}

	private static void torn(WingBuilder b, Ink c) {
		Membrane m = new Membrane();
		m.torn = true;
		m.rows = 14;
		m.scallop = 0.18;
		WebDye skin = hide(c, 0.46, 1);
		m.build(b, 0xFF2B2624, (web, s, t) -> {
			// Löcher in der Haut.
			for (int k = 0; k < 3; k++) {
				double hs = 0.42 + 0.44 * noise(web * 9 + k);
				double ht = 0.24 + 0.52 * noise(web * 13 + k + 5);

				if (Math.hypot((s - hs) * 1.1, t - ht) < 0.075 + 0.05 * noise(web + k * 17)) {
					return 0;
				}
			}

			return skin.at(web, s, t);
		});
		veins(b, m, false, 0xFF1D1918, 0xFF2B2624, 0.009);
	}

	// ---------------------------------------------------------------- Insekten

	/** Einzelner Flügellappen: gerade Achse, dazu die halbe Breite nach vorn und hinten. */
	private record Lobe(double u, double v, double degrees, double length, double front, double back, double fullness, double w) {
		double[] at(double s, double t) {
			double across = t * 2 - 1;
			double body = Math.pow(Math.sin(Math.PI * Math.min(1, Math.pow(s, fullness))), 0.62);
			double wide = (across > 0 ? front : back) * body * across;
			double cos = Math.cos(Math.toRadians(degrees));
			double sin = Math.sin(Math.toRadians(degrees));
			double bulge = 0.035 * Math.sin(Math.PI * s) * (1 - across * across);
			return new double[] {u + cos * s * length - sin * wide, v + sin * s * length + cos * wide, w + bulge};
		}

		void veins(WingBuilder b, boolean glowing, int count, double width, int from, int to) {
			for (int k = 0; k < count; k++) {
				double goal = count == 1 ? 0.5 : 0.08 + 0.84 * k / (count - 1);
				double[][] line = new double[10][];

				for (int i = 0; i < 10; i++) {
					double s = 0.03 + i * 0.099;
					double[] point = at(s, 0.5 + (goal - 0.5) * Math.min(1, 0.35 + s * 0.75));
					line[i] = new double[] {point[0], point[1], point[2] + 0.006};
				}

				b.ribbon(glowing, line, width, width * 0.4, from, to);
			}
		}

		/** Rand rundherum. */
		void rim(WingBuilder b, boolean glowing, double width, int color) {
			double[][] line = new double[41][];

			for (int i = 0; i <= 40; i++) {
				double part = i / 20.0;
				double[] point = part <= 1 ? at(part, 1) : at(2 - part, 0);
				line[i] = new double[] {point[0], point[1], point[2] + 0.007};
			}

			b.ribbon(glowing, line, width, width, color, color);
		}
	}

	private static void butterfly(WingBuilder b, Ink c) {
		b.gloss = 0.45;
		// Schillert je nach Winkel zwischen zwei Tönen.
		b.sheet(false, WingBuilder.MORPHO, 0.96, 0, 0.006, (s, t) -> mix(c.main(s * 0.4), c.tip(s * 0.4, c.soft(s * 0.4, 0.55)),
				0.10 + 0.55 * Math.pow(0.5 + 0.5 * Math.sin(s * 5 - t * 4 + b.time * 0.7), 2)));
		b.gloss = 0;
		b.sheet(false, WingBuilder.MORPHO + 1, 0.96, 0.004, 0.006, (s, t) -> WHITE);
		glitter(b, c, 12, 0.95, 0.35);
	}





	private static void fairy(WingBuilder b, Ink c) {
		b.gloss = 0.55;
		b.sheet(false, WingBuilder.FAIRY, 0.98, 0, 0.012, (s, t) -> mix(c.soft(s * 0.6, 0.45), c.tip(s * 0.6, c.main(s * 0.6 + 0.1)), s * 1.1));
		double breath = 0.40 + 0.14 * Math.sin(b.time * 1.6);
		b.sheet(true, WingBuilder.FAIRY, 0.98, 0.003, 0.012, (s, t) -> alpha(c.tip(s * 0.6, c.soft(s * 0.6, 0.15)), breath));
		glitter(b, c, 22, 0.95, 0.8);
	}


	// ---------------------------------------------------------------- Pflanzen, Kristall, Metall


	private static void machine(WingBuilder b, Ink c, boolean jet) {
		b.material = WingBuilder.METAL;
		b.gloss = 0.60;
		int hull = 0xFFDFE4EC;
		int panel = 0xFF3A404C;
		int glow = c.main();
		b.plate(0, 0.07, panel, 0xFF555D6C, 0, 0.06, 0.20, 0.24, 0.30, 0.18, 0.12, -0.06, 0, -0.10);
		b.plate(0.03, 0.06, hull, 0xFFB4BCC9, 0.14, 0.16, 0.34, 0.42, 0.58, 0.48, 0.52, 0.34, 0.28, 0.14);
		b.plate(0.06, 0.03, c.main(), c.deep(0, 0.35), 0.24, 0.24, 0.36, 0.38, 0.48, 0.42, 0.44, 0.34, 0.32, 0.22);
		double[][] fins = {{0.54, 0.44, 14, 0.94}, {0.48, 0.36, -10, 0.84}, {0.38, 0.26, -36, 0.72}, {0.26, 0.14, -62, 0.60}};

		for (int i = 0; i < fins.length; i++) {
			double u = fins[i][0];
			double v = fins[i][1];
			double degrees = fins[i][2] + Math.sin(b.time * 1.1 - i * 0.6) * 1.5;
			double length = fins[i][3];
			double cos = Math.cos(Math.toRadians(degrees));
			double sin = Math.sin(Math.toRadians(degrees));
			double w = -0.010 - i * 0.022;
			fin(b, u, v, cos, sin, w, 0.040, i % 2 == 0 ? hull : 0xFFC9D0DB, 0xFF9AA3B2, 0, 0.055, length * 0.75, 0.075, length, 0.010,
					length * 0.86, -0.085, 0.05, -0.065);
			// Dunkles Feld, Farbstreifen und Leuchtkante.
			fin(b, u, v, cos, sin, w + 0.036, 0.010, panel, panel, length * 0.16, 0.030, length * 0.52, 0.042, length * 0.56, -0.030,
					length * 0.18, -0.030);
			fin(b, u, v, cos, sin, w + 0.036, 0.012, c.tip(i * 0.12, c.main(i * 0.12)), c.deep(i * 0.12, 0.3), length * 0.62, 0.052, length * 0.74,
					0.060, length * 0.80, -0.055, length * 0.66, -0.050);
			double[][] edge = {{u + cos * length * 0.10 + sin * 0.078, v + sin * length * 0.10 - cos * 0.078, w + 0.030},
					{u + cos * length * 0.84 + sin * 0.095, v + sin * length * 0.84 - cos * 0.095, w + 0.030}};
			b.neon(edge, 0.012, jet ? c.tip(i * 0.12, glow) : glow, 0.75 + 0.25 * Math.sin(b.time * 3 - i));

			for (int k = 0; k < 3; k++) {
				double along = length * (0.24 + k * 0.10);
				b.dot(false, u + cos * along, v + sin * along, w + 0.050, 0.010, STEEL, 0xFF6C7482);
			}
		}

		for (double[] joint : new double[][] {{0.16, 0.10, 0.056}, {0.46, 0.38, 0.046}}) {
			b.dot(false, joint[0], joint[1], 0.098, joint[2], 0xFF6C7482, panel);
			b.dot(false, joint[0], joint[1], 0.101, joint[2] * 0.55, glow, c.deep(0, 0.4));
			b.spark(joint[0], joint[1], 0.105, joint[2] * 1.7, glow, 0.45);
		}
	}

	/** Platte in Richtung (cos, sin); shape sind Paare aus längs und quer. */
	private static void fin(WingBuilder b, double u, double v, double cos, double sin, double w, double thick, int color, int edge,
			double... shape) {
		double[] outline = new double[shape.length];

		for (int i = 0; i < shape.length; i += 2) {
			outline[i] = u + cos * shape[i] - sin * shape[i + 1];
			outline[i + 1] = v + sin * shape[i] + cos * shape[i + 1];
		}

		b.plate(w, thick, color, edge, outline);
	}

	private static void glass(WingBuilder b, Ink c) {
		b.gloss = 0.90;
		b.sheet(false, WingBuilder.GLASS, 0.98, 0, 0, (s, t) -> mix(c.soft(s * 0.6, 0.35), c.tip(s * 0.6, c.main(s * 0.6)), 0.2 + 0.8 * s));
		// Als schiene die Sonne durch die Scheiben.
		double sun = 0.34 + 0.10 * Math.sin(b.time * 0.8);
		b.sheet(true, WingBuilder.GLASS, 0.98, 0.003, 0, (s, t) -> alpha(c.soft(s * 0.6, 0.15), sun * (0.5 + 0.5 * Math.sin(s * 4 + t * 5 - b.time * 0.7))));
		glitter(b, c, 10, 0.95, 0.6);
	}


	// ---------------------------------------------------------------- Besondere für die Elytra

	/** Funken, die vom Flügel wegtreiben, im Flug nach hinten. */
	private static void embers(WingBuilder b, Ink c, int count, double rise, double radius) {
		double drift = b.pose.flying() ? -1.1 : rise;

		for (int i = 0; i < Math.round(count * b.dust); i++) {
			double life = (b.time * (0.4 + 0.5 * noise(i)) + noise(i + 11)) % 1;
			double u = 0.15 + 1.25 * noise(i + 21) + 0.05 * Math.sin(b.time * 3 + i);
			double v = -0.35 + 0.85 * noise(i + 31) * (0.5 + 0.5 * u) + drift * life;
			b.spark(u, v, 0.05 + 0.20 * life * noise(i + 41), radius * (1 - life * 0.6), c.soft(i * 0.03, 0.2), 1 - life);
		}
	}

	private static void phoenix(WingBuilder b, Ink c) {
		Plumage p = grand();
		p.drift = 0;
		b.bright = true;
		// Weißglut am Arm, dann Gold, die gewählte Farbe und dunkle Glut an den Spitzen.
		p.build(b, (row, t, s, x) -> {
			double part = row == 0 ? 0.30 + 0.70 * s : 0.30 - 0.09 * row + 0.22 * s;
			double flicker = 0.05 * Math.sin(b.time * 5 - s * 7 + t * 14);
			int gold = mix(0xFFFFC94A, c.main(t * 0.35), 0.25);
			int color = part < 0.40 ? mix(0xFFFFF3C4, gold, part / 0.40 + flicker) : part < 0.72 ? mix(gold, c.main(t * 0.35), (part - 0.40) / 0.32 + flicker)
					: mix(c.main(t * 0.35), c.tip(t * 0.35, c.deep(t * 0.35, 0.42)), (part - 0.72) / 0.28);
			return shade(color, 1.06 - 0.10 * x);
		});
		b.bright = false;

		for (int i = 0; i < 20; i++) {
			// Flammen lecken über die Spitzen hinaus.
			double t = 0.05 + 0.95 * i / 19;
			double[] at = p.point(t, 0.66);
			double lick = 0.75 + 0.25 * Math.sin(b.time * 7 + i * 2.4);
			b.feather(true, at[0], at[1], 0.01, p.angle(t) + p.bend * 0.8 + 7 * Math.sin(b.time * 4 + i * 1.9), p.length(t) * 0.58 * lick, 0.17,
					18 * Math.sin(b.time * 5 + i), Tip.WISP, (s, x) -> alpha(mix(0xFFFFD27A, c.main(t * 0.35), s * 1.6), 0.62 * Math.min(1, s * 2.2)));
		}

		for (int i = 0; i < 16; i++) {
			double[] at = along(0.03 + 0.95 * i / 15, p.arm);
			double lick = 0.7 + 0.3 * Math.sin(b.time * 8 + i * 3.1);
			b.feather(true, at[0], at[1], 0.05, 92 - i * 4 + 16 * Math.sin(b.time * 5 + i * 3), 0.24 * lick, 0.12, 14, Tip.WISP,
					(s, x) -> alpha(mix(0xFFFFE08A, c.main(0.1), s), 0.60));
		}

		embers(b, c, 34, 0.7, 0.030);
	}


	/** Funken auf und um den Flügel, blitzen kurz auf und sinken langsam. */
	private static void glitter(WingBuilder b, Ink c, int count, double reach, double light) {
		int amount = (int) Math.round(count * b.dust);

		for (int i = 0; i < amount; i++) {
			double life = (b.time * (0.22 + 0.2 * noise(i + 5)) + noise(i)) % 1;
			double u = (0.10 + 0.95 * noise(i + 40)) * reach;
			double v = (noise(i + 80) * 1.3 - 0.60) * reach - life * 0.22;
			double shine = Math.sin(Math.PI * life);
			b.spark(u + 0.03 * Math.sin(b.time + i), v, 0.05 + life * 0.12, 0.016 + 0.016 * noise(i + 3), c.soft(i * 0.07, 0.35), shine * shine * Math.min(1, 0.45 + light));
		}
	}

	private static void light(WingBuilder b, Ink c) {
		Plumage p = grand();
		p.drift = 3;
		b.bright = true;
		p.build(b, (row, t, s, x) -> {
			double wave = 0.5 + 0.5 * Math.sin(b.time * 1.8 - t * 5 - s * 3);
			int base = mix(WHITE, c.main(t * 0.4), 0.10 + 0.10 * row + 0.12 * wave);
			return mix(base, c.tip(t * 0.4, c.main(t * 0.4)), row == 0 ? Math.pow(s, 1.8) * 0.85 : s * 0.45);
		});
		b.bright = false;

		for (int i = 0; i < p.flights; i++) {
			// Licht läuft in jeder Feder am Kiel entlang nach außen.
			double t = (double) i / (p.flights - 1);
			double run = (b.time * 0.35 + noise(i)) % 1;
			double from = Math.max(0.25, run - 0.18);
			double to = Math.min(0.96, run + 0.10);
			b.ribbon(true, p.line(t, 0.30, 0.95, 0.012), 0.10, 0.02, alpha(c.main(t * 0.4), 0.30), alpha(c.main(t * 0.4), 0.10));

			if (to > from) {
				b.ribbon(true, p.line(t, from, to, 0.016), 0.012, 0.030, alpha(WHITE, 0.1), alpha(WHITE, 0.85 * Math.sin(Math.PI * run)));
			}

			double[] end = p.point(t, 0.97);
			b.spark(end[0], end[1], 0.01, 0.026 + 0.012 * Math.sin(b.time * 3 + i * 1.7), c.soft(t * 0.4, 0.3), 0.75);
		}

		b.neon(path(18, 0.082, p.arm), 0.012, c.tip(0, c.main()), 0.70);
		embers(b, c, 20, 0.35, 0.024);
	}


	/** Zackige Linie zwischen zwei Punkten, springt mehrmals pro Sekunde. */
	private static double[][] bolt(double time, double[] from, double[] to, double spread, int seed) {
		int frame = (int) Math.floor(time * 11) * 57 + seed * 131;
		double[][] line = new double[9][];

		for (int i = 0; i < 9; i++) {
			double part = i / 8.0;
			double loose = Math.sin(Math.PI * part) * spread;
			line[i] = new double[] {from[0] + (to[0] - from[0]) * part + (noise(frame + i) - 0.5) * loose,
					from[1] + (to[1] - from[1]) * part + (noise(frame + i + 20) - 0.5) * loose, 0.05 + (noise(frame + i + 40) - 0.5) * loose * 0.5};
		}

		return line;
	}

	private static void storm(WingBuilder b, Ink c) {
		Plumage p = grand();
		p.drift = 0;
		b.gloss = 0.25;
		double flash = Math.pow(Math.max(0, Math.sin(b.time * 2.1) * Math.sin(b.time * 7.3)), 6);
		// Gewitterwolken: dunkle Federn, bei jedem Blitz leuchten sie kurz auf.
		p.build(b, (row, t, s, x) -> {
			double cloud = 0.5 + 0.5 * Math.sin(t * 9 + s * 4 + row * 1.7 + b.time * 0.5);
			int dark = mix(mix(0xFF14171F, 0xFF4A5060, cloud * 0.7 + 0.07 * row), c.main(t * 0.3), 0.10);
			return mix(dark, c.tip(t * 0.3, c.main(t * 0.3)), (row == 0 ? Math.pow(s, 4) * 0.95 : Math.pow(s, 4) * 0.30) + flash * 0.45);
		});

		for (int i = 0; i < p.flights; i += 1) {
			double t = (double) i / (p.flights - 1);
			double[] end = p.point(t, 0.98);
			b.spark(end[0], end[1], 0.0, 0.030, c.main(t * 0.3), 0.55 + 0.35 * Math.sin(b.time * 6 + i * 2.3));

			// Entladungen laufen die Kiele hinunter.
			if (noise((int) Math.floor(b.time * 7) * 31 + i) > 0.70) {
				double[] from = p.point(t, 0.22);
				b.neon(bolt(b.time, from, end, 0.20, i), 0.009, c.tip(0, c.main()), 0.95);
			}
		}

		for (int i = 0; i < 3; i++) {
			double[] from = along(0.05 + 0.32 * i, p.arm);
			double[] to = along(0.36 + 0.32 * i, p.arm);
			b.neon(bolt(b.time * 0.8, from, to, 0.16, i + 40), 0.010, c.main(), 0.9);
		}

		embers(b, c, 16, 0.2, 0.018);
	}


	private static void galaxy(WingBuilder b, Ink c) {
		Plumage p = grand();
		p.drift = 0;
		b.bright = true;
		// Ein Nebel zieht über den ganzen Flügel, nicht über jede Feder einzeln.
		p.build(b, (row, t, s, x) -> {
			double far = row == 0 ? s : s * (0.60 - 0.14 * row);
			double cloud = 0.5 + 0.5 * Math.sin(far * 5 + t * 6 + b.time * 0.45 + Math.sin(t * 8 - far * 4 - b.time * 0.3) * 1.2);
			double second = 0.5 + 0.5 * Math.sin(far * 6 - t * 8 - b.time * 0.35);
			int night = mix(0xFF12142E, c.main(far * 0.3), 0.05 + cloud * cloud * 0.62);
			int color = mix(night, c.tip(0.4, mix(c.main(0.4), 0xFFFF6AD5, 0.60)), second * second * 0.72);
			return mix(color, WHITE, row == 0 ? Math.pow(s, 7) * 0.75 : 0.06 * row);
		});
		b.bright = false;

		for (int i = 0; i < 120; i++) {
			double[] at = p.point(noise(i), 0.05 + 0.92 * Math.sqrt(noise(i + 200)));
			double twinkle = Math.pow(0.5 + 0.5 * Math.sin(b.time * (1.2 + 2 * noise(i + 7)) + i * 2.2), 2);
			double radius = i % 11 == 0 ? 0.034 : 0.012;
			b.spark(at[0], at[1], 0.070, radius * (0.7 + 0.3 * twinkle), i % 4 == 0 ? c.soft(0.2, 0.4) : WHITE, 0.30 + 0.70 * twinkle);
		}

		for (int i = 0; i < p.flights; i++) {
			double t = (double) i / (p.flights - 1);
			b.ribbon(true, p.line(t, 0.55, 0.99, 0.006), 0.02, 0.09, alpha(c.main(t * 0.3), 0), alpha(c.soft(t * 0.3, 0.2), 0.45));
		}

		// Sternbild entlang des Arms.
		for (int i = 0; i < 7; i++) {
			double[] at = along(i / 6.0, p.arm);
			double[] next = along(Math.min(1, (i + 1) / 6.0), p.arm);
			double up = i % 2 * 0.05;
			b.spark(at[0], at[1] + up, 0.095, 0.050, c.soft(0, 0.5), 0.9);

			if (i < 6) {
				b.neon(new double[][] {{at[0], at[1] + up, 0.092}, {next[0], next[1] + (i + 1) % 2 * 0.05, 0.092}}, 0.005, c.soft(0, 0.3), 0.7);
			}
		}

		embers(b, c, 18, -0.25, 0.020);
	}


	private static void neon(WingBuilder b, Ink c) {
		double[] arm = {0, 0, 0.16, 0.38, 0.46, 0.62, 0.86, 0.60};
		b.neon(path(18, 0.03, arm), 0.016, c.main(), 1);

		for (int row = 0; row < 2; row++) {
			int count = 12 - row * 3;

			for (int i = 0; i < count; i++) {
				double t = (double) i / (count - 1);
				double[] at = along(0.05 + t * 0.95, arm);
				double degrees = Math.toRadians(-100 + 108 * t + Math.sin(b.time * 1.4 - t * 3) * 2);
				double length = (0.50 + 0.50 * t) * (row == 0 ? 1 : 0.5);
				double cos = Math.cos(degrees);
				double sin = Math.sin(degrees);
				double[][] line = new double[17][];

				for (int k = 0; k <= 16; k++) {
					// Umriss einer Feder: hin auf der einen, zurück auf der anderen Seite.
					double s = k <= 8 ? k / 8.0 : 2 - k / 8.0;
					double across = 0.052 * Math.sqrt(Math.max(0, Math.sin(Math.PI * Math.pow(s, 0.75)))) * (k <= 8 ? 1 : -1);
					line[k] = new double[] {at[0] + cos * s * length - sin * across, at[1] + sin * s * length + cos * across, row * 0.03 - i * 0.003};
				}

				// Ein heller Puls läuft vom Körper nach außen.
				double pulse = 0.55 + 0.45 * Math.pow(0.5 + 0.5 * Math.sin(b.time * 3.2 - t * 6 - row), 3);
				int color = row == 0 ? c.main(t * 0.5) : c.tip(t * 0.5, c.main(t * 0.5 + 0.2));
				b.neon(line, 0.008, color, pulse);
				b.neon(new double[][] {line[0], line[6]}, 0.005, color, pulse * 0.7);
			}
		}
	}

	private static void jet(WingBuilder b, Ink c) {
		b.material = WingBuilder.METAL;
		machine(b, c, true);
		double power = b.pose.flying() ? 1.7 : 0.7;

		for (int i = 0; i < 2; i++) {
			double u = 0.24 + i * 0.26;
			double v = 0.06 + i * 0.16;
			// Triebwerk: Ring aus Platten, darunter die Flamme.
			b.tube(new double[][] {{u, v + 0.17, 0.085}, {u, v + 0.08, 0.085}, {u, v - 0.06, 0.085}, {u, v - 0.12, 0.085}}, 0.075, 0.058, 0xFF4A515E);
			b.tube(new double[][] {{u, v + 0.05, 0.085}, {u, v + 0.01, 0.085}}, 0.088, 0.084, c.main());
			b.tube(new double[][] {{u, v - 0.10, 0.085}, {u, v - 0.14, 0.085}}, 0.068, 0.066, STEEL);
			int number = i;

			for (int k = 0; k < 4; k++) {
				double length = (0.52 - k * 0.09) * power * (0.88 + 0.12 * Math.sin(b.time * 31 + k * 2 + i));
				double wide = 0.13 - k * 0.026;
				b.feather(true, u, v - 0.13, 0.085 + (k - 1.5) * 0.012, -90 + 1.5 * Math.sin(b.time * 23 + k), length, wide, 0, Tip.WISP,
						(s, x) -> alpha(mix(WHITE, c.tip(number * 0.1, c.main(number * 0.1)), s * 2.2), (1 - s) * 0.6));
			}

			b.spark(u, v - 0.14, 0.085, 0.13, c.main(), 0.8);

			for (int k = 0; k < 3; k++) {
				// Ringe im Abgasstrahl.
				double along = (0.10 + k * 0.11) * power;
				b.dot(true, u, v - 0.14 - along, 0.085, 0.034 - k * 0.007, alpha(WHITE, 0.7), alpha(c.main(), 0.1));
			}
		}
	}

	private static void rainbow(WingBuilder b, Ink c) {
		Plumage p = grand();
		p.drift = 0;
		b.bright = true;
		p.build(b, (row, t, s, x) -> {
			int hue = 0xFF000000 | StyleConfig.hsv(((t * 0.9 + s * 0.25 + row * 0.12 - b.time * 0.12) % 1 + 1) % 1);
			return shade(mix(mix(hue, c.main(), 0.18), WHITE, row == 0 ? 0.10 + 0.25 * s * s : 0.22), 0.98 - 0.22 * x - 0.10 * (1 - s));
		});
		b.bright = false;

		for (int i = 0; i < 26; i++) {
			double life = (b.time * 0.5 + noise(i)) % 1;
			double drift = b.pose.flying() ? -1.0 : -0.3;
			b.spark(0.15 + 1.25 * noise(i + 15), -0.2 + 0.8 * noise(i + 35) + drift * life, 0.06 + 0.12 * life, 0.026,
					StyleConfig.hsv(noise(i + 55)), Math.sin(Math.PI * life));
		}
	}
}
