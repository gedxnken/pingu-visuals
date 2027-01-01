package de.gedxnken.styles;

import java.util.Random;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Leuchtende Auren um einen Spieler. Koordinaten sind relativ zur Kamera, y = 0 an den Füßen. */
final class Aura {
	static final String[] NAMES = {"Flammen", "Blitze", "Wirbel", "Runen", "Frost"};
	private static final int RUNES = 3;

	private Aura() {
	}

	static void render(Vec3d camera) {
		Wardrobe.each(wearer -> render(wearer, camera));
	}

	private static void render(Wearer wearer, Vec3d camera) {
		MinecraftClient client = MinecraftClient.getInstance();
		PlayerEntity player = wearer.player();
		StyleConfig config = StyleConfig.get();

		// In der Ego-Sicht stünde man mitten im Effekt; nur der Kreis am Boden stört dort nicht.
		if (!config.aura || player.isInvisible() || wearer.inside() && config.auraModel != RUNES) {
			return;
		}

		Vec3d pos = player.getLerpedPos(client.getRenderTickCounter().getTickProgress(false));
		double x = pos.x - camera.x;
		double y = pos.y - camera.y;
		double z = pos.z - camera.z;
		double time = System.currentTimeMillis() % 10_000_000 / 1000.0;
		Draw.paint(Draw.GLOW, buffer -> StyleConfig.with("aura",
				() -> mesh(buffer, x, y, z, config.auraModel, player.getHeight(), time)));
	}

	static void mesh(Mesh out, double x, double y, double z, int model, double height, double seconds) {
		Mesh buffer = out.scaled(x, y, z, StyleConfig.tuned("size"));
		double time = seconds * StyleConfig.tuned("speed");
		switch (model) {
			case 1 -> lightning(buffer, x, y, z, height, time);
			case 2 -> swirl(buffer, x, y, z, height, time);
			case RUNES -> runes(buffer, x, y, z, time);
			case 4 -> frost(buffer, x, y, z, height, time);
			default -> flames(buffer, x, y, z, height, time);
		}
	}

	private static int rgb(double phase) {
		return StyleConfig.get().rgb(phase);
	}

	/** Flammenzungen, die am Körper hochlaufen und sich oben zuspitzen. */
	private static void flames(Mesh buffer, double x, double y, double z, double height, double time) {
		int tongues = 64;

		for (int i = 0; i < tongues; i++) {
			double cycle = time * (1.1 + i % 5 * 0.13) + i * 0.618;
			long round = (long) Math.floor(cycle);
			double t = cycle - round;
			// Jede Runde startet an einer anderen Stelle.
			Random random = new Random(i * 7919L + round * 104729L);
			double angle = random.nextDouble() * 2 * Math.PI;
			double radius = 0.48 + random.nextDouble() * 0.2;
			double length = (0.6 + random.nextDouble() * 0.7) * Math.sin(Math.PI * Math.min(1, t * 1.15 + 0.1));
			double base = -0.05 + t * height * 0.8 + random.nextDouble() * 0.15;
			double width = 0.12 * (1 - 0.5 * t);
			double alpha = Math.sin(Math.PI * t) * 0.55;
			int color = rgb(i / (double) tongues);
			tongue(buffer, x, y + base, z, angle, radius, width, length, alpha, color, time + i);
			tongue(buffer, x, y + base, z, angle, radius - 0.01, width * 0.45, length * 0.6, alpha, StyleEffects.white(color),
					time + i);
		}

		StyleEffects.flatRing(buffer, x, y + 0.03, z, 0.5, 0.03, 0.4, 0.35 + 0.1 * Math.sin(time * 7));
	}

	/** Die Zunge dreht sich um die Hochachse zur Kamera, sonst wäre sie am Rand des Körpers nur ein Strich. */
	private static void tongue(Mesh buffer, double x, double y, double z, double angle, double radius,
			double width, double length, double alpha, int color, double sway) {
		double[][] shape = {{0, 0.45, 0.2}, {0.28, 1, 1}, {0.62, 0.55, 0.75}, {1, 0, 0}};
		double centerX = x + Math.cos(angle) * radius;
		double centerZ = z + Math.sin(angle) * radius;
		double distance = Math.max(0.01, Math.hypot(centerX, centerZ));
		double sideX = -centerZ / distance;
		double sideZ = centerX / distance;

		for (int k = 1; k < shape.length; k++) {
			for (int corner = 0; corner < 4; corner++) {
				double[] row = corner == 0 || corner == 1 ? shape[k - 1] : shape[k];
				double side = corner == 0 || corner == 3 ? -1 : 1;
				// Zur Spitze hin schwankt die Zunge und zieht nach innen.
				double across = side * row[1] * width + 0.08 * row[0] * Math.sin(sway * 6 + row[0] * 3);
				double inward = 1 - 0.3 * row[0] * row[0];
				StyleEffects.vertex(buffer, x + (centerX - x) * inward + sideX * across, y + row[0] * length,
						z + (centerZ - z) * inward + sideZ * across, alpha * row[2], color);
			}
		}
	}

	/** Kurze Entladungen, die alle paar Hundertstel an andere Stellen springen. */
	private static void lightning(Mesh buffer, double x, double y, double z, double height, double time) {
		for (int bolt = 0; bolt < 7; bolt++) {
			double cycle = time * 6 + bolt * 0.37;
			long round = (long) Math.floor(cycle);
			double age = cycle - round;
			Random random = new Random(bolt * 6151L + round * 92821L);

			if (random.nextInt(4) == 0) {
				continue;
			}

			double angle = random.nextDouble() * 2 * Math.PI;
			double level = random.nextDouble() * height;
			double turn = (random.nextBoolean() ? 1 : -1) * (0.7 + random.nextDouble());
			double rise = (random.nextDouble() - 0.5) * 1.1;
			int steps = 9;
			double[][] points = new double[steps + 1][];

			for (int i = 0; i <= steps; i++) {
				double t = (double) i / steps;
				double at = angle + turn * t + (random.nextDouble() - 0.5) * 0.28;
				double radius = 0.5 + 0.16 * Math.sin(Math.PI * t) + (random.nextDouble() - 0.5) * 0.12;
				double up = Math.max(0.03, Math.min(height + 0.2, level + rise * t + (random.nextDouble() - 0.5) * 0.18));
				points[i] = new double[] {x + Math.cos(at) * radius, y + up, z + Math.sin(at) * radius};
			}

			double alpha = 1 - age * age;
			int color = rgb(bolt / 7.0);

			for (int i = 0; i < steps; i++) {
				double thin = 1 - 0.6 * i / steps;
				StyleEffects.beam(buffer, points[i], points[i + 1], 0.045 * thin, 0.35 * alpha, color);
				StyleEffects.beam(buffer, points[i], points[i + 1], 0.012 * thin, alpha, 0xFFFFFF);
			}
		}

		StyleEffects.flatRing(buffer, x, y + 0.03, z, 0.55, 0.015, 0.3, 0.3 + 0.2 * Math.abs(Math.sin(time * 9)));
	}

	/** Drei Bänder, die sich von den Füßen nach oben schrauben. */
	private static void swirl(Mesh buffer, double x, double y, double z, double height, double time) {
		int steps = 44;

		for (int band = 0; band < 3; band++) {
			double start = time * 2.6 + band * 2 * Math.PI / 3;
			int color = rgb(band / 3.0);

			for (int i = 0; i < steps; i++) {
				for (int corner = 0; corner < 4; corner++) {
					double t = (double) (i + (corner == 1 || corner == 2 ? 1 : 0)) / steps;
					double angle = start + t * 2 * Math.PI * 1.35;
					double radius = 0.72 - 0.22 * t + 0.04 * Math.sin(t * 9 + time * 3);
					double shape = Math.sin(Math.PI * t);
					double up = t * (height + 0.25) + (corner >= 2 ? 0.2 * shape : 0);
					// Unterkante hell, nach oben weich auslaufend.
					double alpha = corner >= 2 ? 0 : 0.85 * shape;
					StyleEffects.vertex(buffer, x + Math.cos(angle) * radius, y + 0.03 + up, z + Math.sin(angle) * radius,
							alpha, corner >= 2 ? color : StyleEffects.white(color));
				}
			}
		}
	}

	/** Beschwörungskreis am Boden: zwei Ringe, ein Sechsstern und Zeichen dazwischen. */
	private static void runes(Mesh buffer, double x, double y, double z, double time) {
		double ground = y + 0.03;
		double pulse = 0.8 + 0.2 * Math.sin(time * 2.2);
		StyleEffects.flatRing(buffer, x, ground, z, 1.35, 0.018, 0.10, pulse);
		StyleEffects.flatRing(buffer, x, ground, z, 1.05, 0.012, 0.07, pulse);
		StyleEffects.flatRing(buffer, x, ground, z, 0.42, 0.010, 0.06, pulse);
		double turn = time * 0.35;

		for (int i = 0; i < 6; i++) {
			double a = turn + i * Math.PI / 3;
			double b = a + 2 * Math.PI / 3;
			groundLine(buffer, x + Math.cos(a) * 1.05, z + Math.sin(a) * 1.05, x + Math.cos(b) * 1.05,
					z + Math.sin(b) * 1.05, ground, 0.012, pulse * 0.9, rgb(i / 6.0));
		}

		// Jedes Zeichen besteht aus drei zufälligen, aber festen Strichen in einem 3x3-Raster.
		int signs = 16;

		for (int i = 0; i < signs; i++) {
			Random random = new Random(i * 31L + 5);
			double angle = -turn * 0.8 + i * 2 * Math.PI / signs;
			double outX = Math.cos(angle);
			double outZ = Math.sin(angle);

			for (int k = 0; k < 3; k++) {
				double u1 = (random.nextInt(3) - 1) * 0.065;
				double v1 = 1.2 + (random.nextInt(3) - 1) * 0.07;
				double u2 = k == 0 ? u1 : (random.nextInt(3) - 1) * 0.065;
				double v2 = k == 0 ? (v1 > 1.2 ? 1.13 : 1.27) : 1.2 + (random.nextInt(3) - 1) * 0.07;
				groundLine(buffer, x + outX * v1 - outZ * u1, z + outZ * v1 + outX * u1, x + outX * v2 - outZ * u2,
						z + outZ * v2 + outX * u2, ground, 0.009, pulse, rgb((double) i / signs));
			}
		}

		// Schwacher Lichtvorhang am äußeren Ring.
		int segments = 72;

		for (int i = 0; i < segments; i++) {
			for (int corner = 0; corner < 4; corner++) {
				double angle = (i + (corner == 1 || corner == 2 ? 1 : 0)) * 2 * Math.PI / segments;
				double high = 0.35 + 0.15 * Math.sin(angle * 5 + time * 2);
				StyleEffects.vertex(buffer, x + Math.cos(angle) * 1.35, ground + (corner >= 2 ? high : 0),
						z + Math.sin(angle) * 1.35, corner >= 2 ? 0 : 0.28 * pulse, rgb((double) i / segments));
			}
		}
	}

	private static void groundLine(Mesh buffer, double x1, double z1, double x2, double z2, double y,
			double width, double alpha, int color) {
		double length = Math.hypot(x2 - x1, z2 - z1);

		if (length < 1e-6) {
			return;
		}

		for (int layer = 0; layer < 2; layer++) {
			double half = layer == 0 ? width * 3.5 : width;
			double sx = -(z2 - z1) / length * half;
			double sz = (x2 - x1) / length * half;
			double strength = layer == 0 ? alpha * 0.25 : alpha;
			int tint = layer == 0 ? color : StyleEffects.white(color);
			StyleEffects.vertex(buffer, x1 - sx, y, z1 - sz, strength, tint);
			StyleEffects.vertex(buffer, x1 + sx, y, z1 + sz, strength, tint);
			StyleEffects.vertex(buffer, x2 + sx, y, z2 + sz, strength, tint);
			StyleEffects.vertex(buffer, x2 - sx, y, z2 - sz, strength, tint);
		}
	}

	/** Eissplitter kreisen langsam nach unten, am Boden liegt kalter Dunst. */
	private static void frost(Mesh buffer, double x, double y, double z, double height, double time) {
		int flakes = 40;

		for (int i = 0; i < flakes; i++) {
			double cycle = time * (0.16 + i % 4 * 0.03) + i * 0.618;
			double t = cycle - Math.floor(cycle);
			double angle = i * 2.4 + time * (0.5 + i % 3 * 0.15);
			double radius = 0.5 + 0.28 * ((i * 37 % 40) / 40.0) + 0.12 * t;
			double px = x + Math.cos(angle) * radius;
			double py = y + (height + 0.3) * (1 - t);
			double pz = z + Math.sin(angle) * radius;
			double alpha = Math.sin(Math.PI * t) * (0.7 + 0.3 * Math.sin(time * 5 + i));
			double size = 0.018 + 0.022 * (i * 13 % 10) / 10.0;
			int color = rgb((double) i / flakes);
			StyleEffects.cube(buffer, px, py, pz, size, time + i, alpha, StyleEffects.white(StyleEffects.white(color)));
			StyleEffects.cube(buffer, px, py, pz, size * 2, time + i, alpha * 0.2, color);
		}

		for (int ring = 0; ring < 3; ring++) {
			double drift = 0.5 + 0.35 * ring + 0.06 * Math.sin(time * 0.9 + ring * 2);
			StyleEffects.flatRing(buffer, x, y + 0.03 + ring * 0.015, z, drift, 0.004, 0.32, 0.22 - ring * 0.05);
		}
	}
}
