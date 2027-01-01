package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Umrisse von Körpern und Figuren, die langsam durch die Luft treiben. Nur Linien, keine Flächen. */
final class Shapes {
	private static final int[] COLORS = {0x7A3DFF, 0xFF3DC8, 0x22A6FF, 0x22E6FF, 0xB04DFF};
	private static final int COUNT = 90;
	private static final double AREA = 52;
	private static final double HEIGHT = 30;
	/** Mitte des Feldes über der Kamera: Die meisten Formen schweben oben. */
	private static final double CENTER = 11;

	/** Eckpunkte und die Kanten dazwischen, Größe etwa 1. */
	private record Shape(Vector3f[] points, int[][] edges) {
	}

	private record Floating(double x, double y, double z, double size, double speed, int shape, int color) {
	}

	private static final Shape[] SHAPES = {cube(), solid(new double[][] {{1, 1, 1}, {1, -1, -1}, {-1, 1, -1}, {-1, -1, 1}}, 0.58),
			solid(new double[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1.3, 0}, {0, -1.3, 0}, {0, 0, 1}, {0, 0, -1}}, 0.9),
			icosahedron(), star(), ring(), prism()};
	private static final Floating[] FIELD = field();

	private Shapes() {
	}

	private static Floating[] field() {
		Random random = new Random(11);
		Floating[] field = new Floating[COUNT];

		for (int i = 0; i < COUNT; i++) {
			field[i] = new Floating(random.nextDouble() * AREA, random.nextDouble() * HEIGHT, random.nextDouble() * AREA,
					0.35 + 0.75 * Math.pow(random.nextDouble(), 1.6), 0.5 + random.nextDouble(), i % SHAPES.length,
					COLORS[random.nextInt(COLORS.length)]);
		}

		return field;
	}

	private static Shape cube() {
		List<double[]> points = new ArrayList<>();

		for (int i = 0; i < 8; i++) {
			points.add(new double[] {(i & 1) * 2 - 1, (i >> 1 & 1) * 2 - 1, (i >> 2 & 1) * 2 - 1});
		}

		return solid(points.toArray(new double[0][]), 0.52);
	}

	private static Shape icosahedron() {
		double g = (1 + Math.sqrt(5)) / 2;
		List<double[]> points = new ArrayList<>();

		for (int i = 0; i < 4; i++) {
			double a = (i & 1) * 2 - 1;
			double b = ((i >> 1) * 2 - 1) * g;
			points.add(new double[] {0, a, b});
			points.add(new double[] {a, b, 0});
			points.add(new double[] {b, 0, a});
		}

		return solid(points.toArray(new double[0][]), 0.48);
	}

	/** Dreieckiges Prisma. */
	private static Shape prism() {
		Vector3f[] points = new Vector3f[6];
		int[][] edges = new int[9][];

		for (int i = 0; i < 3; i++) {
			double angle = i * 2 * Math.PI / 3;
			points[i] = new Vector3f((float) Math.cos(angle) * 0.7f, -0.75f, (float) Math.sin(angle) * 0.7f);
			points[i + 3] = new Vector3f(points[i].x, 0.75f, points[i].z);
			edges[i] = new int[] {i, (i + 1) % 3};
			edges[i + 3] = new int[] {i + 3, (i + 1) % 3 + 3};
			edges[i + 6] = new int[] {i, i + 3};
		}

		return new Shape(points, edges);
	}

	/** Verbindet alle Ecken mit dem kleinsten Abstand; das trifft genau die Kanten regelmäßiger Körper. */
	private static Shape solid(double[][] raw, double scale) {
		Vector3f[] points = new Vector3f[raw.length];
		double shortest = Double.MAX_VALUE;

		for (int i = 0; i < raw.length; i++) {
			points[i] = new Vector3f((float) (raw[i][0] * scale), (float) (raw[i][1] * scale), (float) (raw[i][2] * scale));

			for (int j = 0; j < i; j++) {
				shortest = Math.min(shortest, points[i].distance(points[j]));
			}
		}

		List<int[]> edges = new ArrayList<>();

		for (int i = 0; i < points.length; i++) {
			for (int j = 0; j < i; j++) {
				// Etwas Spielraum für den gestreckten Oktaeder.
				if (points[i].distance(points[j]) < shortest * 1.2) {
					edges.add(new int[] {i, j});
				}
			}
		}

		return new Shape(points, edges.toArray(new int[0][]));
	}

	private static Shape star() {
		return loop(10, i -> i % 2 == 0 ? 1 : 0.42);
	}

	private static Shape ring() {
		return loop(28, i -> 0.8);
	}

	private static Shape loop(int count, java.util.function.IntToDoubleFunction radius) {
		Vector3f[] points = new Vector3f[count];
		int[][] edges = new int[count][];

		for (int i = 0; i < count; i++) {
			double angle = i * 2 * Math.PI / count;
			points[i] = new Vector3f((float) (Math.sin(angle) * radius.applyAsDouble(i)),
					(float) (Math.cos(angle) * radius.applyAsDouble(i)), 0);
			edges[i] = new int[] {i, (i + 1) % count};
		}

		return new Shape(points, edges);
	}

	static void mesh(Mesh out, Vec3d camera, double seconds) {
		double time = seconds * StyleConfig.tuned("speed");
		double size = StyleConfig.tuned("size");
		StyleConfig config = StyleConfig.get();
		boolean own = config.hasOwn("nebula");

		for (int i = 0; i < FIELD.length; i++) {
			Floating form = FIELD[i];
			// Das Feld wiederholt sich im Raum: Überall sind Formen, ohne dass sie mitlaufen.
			double x = wrap(form.x + time * 0.12 + Math.sin(time * 0.25 * form.speed + i) * 0.5 - camera.x, AREA);
			double y = wrap(form.y + Math.sin(time * 0.35 * form.speed + i * 2) * 0.6 - camera.y - CENTER, HEIGHT) + CENTER;
			double z = wrap(form.z + Math.cos(time * 0.25 * form.speed + i) * 0.5 - camera.z, AREA);
			double distance = Math.sqrt(x * x + y * y + z * z);
			double near = clamp((distance - 2.5) / 3);
			double far = clamp((AREA / 2 - Math.max(Math.abs(x), Math.abs(z))) / 6)
					* clamp((HEIGHT / 2 - Math.abs(y - CENTER)) / 4);
			double alpha = near * far * (0.75 + 0.25 * Math.sin(time * form.speed + i));

			if (alpha > 0.02) {
				int rgb = own ? config.rgb("nebula", (double) i / COUNT) : form.color;
				draw(out, SHAPES[form.shape], x, y, z, form.size * size, time * 0.35 * form.speed + i, alpha, rgb);
			}
		}
	}

	private static void draw(Mesh out, Shape shape, double x, double y, double z, double size, double turn, double alpha,
			int rgb) {
		Matrix4f matrix = new Matrix4f().translate((float) x, (float) y, (float) z).rotateY((float) turn)
				.rotateX((float) (turn * 0.6)).scale((float) size);
		double[][] corners = new double[shape.points.length][];

		for (int i = 0; i < corners.length; i++) {
			Vector3f point = matrix.transformPosition(new Vector3f(shape.points[i]));
			corners[i] = new double[] {point.x, point.y, point.z};
		}

		// Weiter weg werden die Striche breiter, sonst flimmern sie.
		double width = Math.max(0.011, 0.0011 * Math.sqrt(x * x + y * y + z * z));

		for (int[] edge : shape.edges) {
			StyleEffects.beam(out, corners[edge[0]], corners[edge[1]], width * 3.2, alpha * 0.22, rgb);
			StyleEffects.beam(out, corners[edge[0]], corners[edge[1]], width, alpha * 0.9, StyleEffects.white(rgb));
		}
	}

	private static double wrap(double value, double size) {
		return value - size * Math.floor(value / size + 0.5);
	}

	private static double clamp(double value) {
		return Math.max(0, Math.min(1, value));
	}
}
