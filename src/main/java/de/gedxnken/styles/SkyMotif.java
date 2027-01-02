package de.gedxnken.styles;

import java.awt.image.BufferedImage;

/** Ein freigestelltes Motiv, das gerade und unverzerrt am Himmel steht. */
final class SkyMotif {
	static final String[] BACKDROPS = {"Sternenhimmel", "Farben vom Bild", "Farben, oben Sterne", "Minecraft-Himmel", "Anderes Bild"};
	static final int STARS = 0;
	static final int COLORS = 1;
	static final int COLORS_AND_STARS = 2;
	static final int VANILLA = 3;
	static final int OTHER = 4;

	private static final double RADIUS = 20;
	private static final int SEGMENTS = 48;
	private static final int ROWS = 24;

	private SkyMotif() {
	}

	/** Eine Fläche am Himmel: Richtung zur Mitte, nach rechts und nach oben, Abstand 1. */
	private record Board(double[] front, double[] right, double[] up) {
	}

	private static Board[] boards(double aspect, boolean grounded) {
		StyleConfig config = StyleConfig.get();
		int count = config.skyCount;
		double tall = Math.toRadians(Math.min(110, 50 * config.tune("sky.size")));
		double high = Math.tan(tall / 2);
		// Mehrere dürfen sich nicht überdecken, eines darf höchstens ein Drittel rundherum einnehmen.
		double wide = Math.min(high * aspect, Math.tan(Math.toRadians(Math.min(130, 340.0 / count) / 2)));
		high = wide / aspect;
		// Was unten aus dem Bild ragt, steht hinter dem Horizont, der Rest schwebt darüber.
		double tilt = Math.toRadians(grounded ? -7 : 12) + Math.atan(high) + Math.toRadians((config.tune("sky.height") - 1) * 110);
		tilt = Math.max(-0.6, Math.min(Math.PI / 2, tilt));
		Board[] boards = new Board[count];

		for (int i = 0; i < count; i++) {
			double yaw = Math.toRadians(config.skyTurn) + i * 2 * Math.PI / count;
			double sin = Math.sin(yaw);
			double cos = Math.cos(yaw);
			double up = Math.sin(tilt);
			double flat = Math.cos(tilt);
			boards[i] = new Board(new double[] {-sin * flat, up, cos * flat}, new double[] {-cos * wide, 0, -sin * wide},
					new double[] {sin * up * high, flat * high, -cos * up * high});
		}

		return boards;
	}

	static void mesh(Mesh out, double aspect, boolean grounded, int rgb, double alpha) {
		int color = StyleConfig.argb(alpha, rgb);

		for (Board board : boards(aspect, grounded)) {
			corner(out, board, -1, 1, color, 0, 0);
			corner(out, board, -1, -1, color, 0, 1);
			corner(out, board, 1, -1, color, 1, 1);
			corner(out, board, 1, 1, color, 1, 0);
		}
	}

	private static void corner(Mesh out, Board board, int x, int y, int color, float u, float v) {
		out.add((float) ((board.front[0] + board.right[0] * x + board.up[0] * y) * RADIUS),
				(float) ((board.front[1] + board.right[1] * x + board.up[1] * y) * RADIUS),
				(float) ((board.front[2] + board.right[2] * x + board.up[2] * y) * RADIUS), color, u, v);
	}

	/** Kugel rundherum, für Panoramen. */
	static void sphere(Mesh out, int color) {
		for (int row = 0; row < ROWS; row++) {
			for (int segment = 0; segment < SEGMENTS; segment++) {
				point(out, segment, row, color);
				point(out, segment, row + 1, color);
				point(out, segment + 1, row + 1, color);
				point(out, segment + 1, row, color);
			}
		}
	}

	private static void point(Mesh out, int segment, int row, int color) {
		double tilt = (double) row / ROWS * Math.PI;
		double around = (double) segment / SEGMENTS * 2 * Math.PI;
		out.add((float) (Math.sin(tilt) * Math.cos(around) * RADIUS), (float) (Math.cos(tilt) * RADIUS), (float) (Math.sin(tilt) * Math.sin(around) * RADIUS),
				color, (float) segment / SEGMENTS, (float) row / ROWS);
	}

	/** Zeichnet das Motiv in ein Panorama, damit es sich auch am Boden spiegelt. */
	static void bake(BufferedImage panorama, CutOut.Motif motif) {
		int width = panorama.getWidth();
		int height = panorama.getHeight();
		BufferedImage image = motif.image();

		for (Board board : boards(motif.aspect(), motif.grounded())) {
			double wide = dot(board.right, board.right);
			double high = dot(board.up, board.up);

			for (int y = 0; y < height; y++) {
				double tilt = (y + 0.5) / height * Math.PI;

				for (int x = 0; x < width; x++) {
					double around = (x + 0.5) / width * 2 * Math.PI;
					double[] at = {Math.sin(tilt) * Math.cos(around), Math.cos(tilt), Math.sin(tilt) * Math.sin(around)};
					double near = dot(at, board.front);

					if (near < 0.05) {
						continue;
					}

					double u = dot(at, board.right) / near / wide;
					double v = dot(at, board.up) / near / high;

					if (Math.abs(u) < 1 && Math.abs(v) < 1) {
						int pixel = image.getRGB((int) ((u + 1) / 2 * image.getWidth()), (int) ((1 - v) / 2 * image.getHeight()));
						panorama.setRGB(x, y, 0xFF000000 | Controls.mix(panorama.getRGB(x, y), pixel, (pixel >>> 24) / 255.0));
					}
				}
			}
		}
	}

	private static double dot(double[] a, double[] b) {
		return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
	}
}
