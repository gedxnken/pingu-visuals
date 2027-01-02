package de.gedxnken.styles;

/**
 * Stellt ein normales Bild wie eine runde Wand um den Spieler. Darüber liegt der obere Teil des Bildes noch einmal flach
 * wie eine Zimmerdecke und blendet weich ein, so läuft nirgends etwas in einer Spitze zusammen.
 */
final class SkyWall {
	static final String[] TOPS = {"Bild", "Sternenhimmel"};
	static final String[] SHAPES = {"Wie eine Wand", "Rundum (360°)"};
	private static final double RADIUS = 25;
	private static final int STEPS = 24;
	private static final int ROWS = 12;
	private static final int RINGS = 8;
	private static final int AROUND = 48;

	private SkyWall() {
	}

	/** Die Wand ist etwa so hoch wie der halbe Himmel. Gerade Zahl, weil jedes zweite Bild gespiegelt ist. */
	static int copies(double aspect) {
		return Math.max(2, (int) Math.round(Math.PI / (1.8 * aspect)) * 2);
	}

	static void mesh(Mesh out, double aspect, double lift, boolean stars, int rgb, double alpha) {
		int copies = copies(aspect);
		double high = 2 * Math.PI / copies / aspect;
		double low = -0.17 * high + lift * high;

		for (int copy = 0; copy < copies; copy++) {
			for (int step = 0; step < STEPS; step++) {
				for (int row = 0; row < ROWS; row++) {
					wall(out, copy, copies, step, row, low, high, stars, rgb, alpha);
					wall(out, copy, copies, step, row + 1, low, high, stars, rgb, alpha);
					wall(out, copy, copies, step + 1, row + 1, low, high, stars, rgb, alpha);
					wall(out, copy, copies, step + 1, row, low, high, stars, rgb, alpha);
				}
			}
		}

		if (!stars) {
			cap(out, aspect, Math.atan(low + high), 1, rgb, alpha);
		}

		cap(out, aspect, -Math.atan(low), -1, rgb, alpha);
	}

	private static void wall(Mesh out, int copy, int copies, int step, int row, double low, double high, boolean stars, int rgb, double alpha) {
		double across = (double) step / STEPS;
		double angle = (copy + across) / copies * 2 * Math.PI - Math.PI / 2 - Math.PI / copies;
		double v = (double) row / ROWS;
		// Sollen oben Sterne sein, löst sich das Bild nach oben hin auf.
		double fade = stars ? Math.min(1, v / 0.42) : 1;
		int color = StyleConfig.argb(alpha * fade * fade * (3 - 2 * fade), rgb);
		out.add((float) (Math.cos(angle) * RADIUS), (float) ((low + high * (1 - v)) * RADIUS), (float) (Math.sin(angle) * RADIUS), color,
				(float) (copy % 2 == 0 ? across : 1 - across), (float) v);
	}

	/** Decke (side 1) oder Boden (side -1); edge ist der Winkel, in dem die Wand aufhört. */
	private static void cap(Mesh out, double aspect, double edge, int side, int rgb, double alpha) {
		double outer = Math.PI / 2 - edge + Math.toRadians(side > 0 ? 13 : 9);
		double full = Math.PI / 2 - edge + Math.toRadians(2);
		double part = Math.min(side > 0 ? 0.6 : 0.12, aspect);

		for (int ring = 0; ring < RINGS; ring++) {
			double from = ring < 4 ? full * ring / 4 : full + (outer - full) * (ring - 4) / (RINGS - 4);
			double to = ring < 4 ? full * (ring + 1) / 4 : full + (outer - full) * (ring - 3) / (RINGS - 4);

			for (int i = 0; i < AROUND; i++) {
				point(out, aspect, part, from, i, outer, full, side, rgb, alpha);
				point(out, aspect, part, to, i, outer, full, side, rgb, alpha);
				point(out, aspect, part, to, i + 1, outer, full, side, rgb, alpha);
				point(out, aspect, part, from, i + 1, outer, full, side, rgb, alpha);
			}
		}
	}

	private static void point(Mesh out, double aspect, double part, double tilt, int i, double outer, double full, int side, int rgb, double alpha) {
		double angle = (double) i / AROUND * 2 * Math.PI;
		double flat = tilt / outer * part / 2;
		double u = 0.5 + Math.cos(angle) * flat / aspect;
		double v = (side > 0 ? part / 2 : 1 - part / 2) + Math.sin(angle) * flat;
		double shown = tilt <= full + 1e-6 ? 1 : Math.max(0, (outer - tilt) / (outer - full));
		double radius = RADIUS * 0.9;
		out.add((float) (Math.sin(tilt) * Math.cos(angle) * radius), (float) (side * Math.cos(tilt) * radius), (float) (Math.sin(tilt) * Math.sin(angle) * radius),
				StyleConfig.argb(alpha * shown, rgb), (float) u, (float) v);
	}
}
