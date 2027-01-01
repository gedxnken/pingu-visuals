package de.gedxnken.styles;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Macht aus Bildern Himmels-Panoramen (2:1, rundherum nahtlos). Ohne Minecraft-Klassen. */
final class SkyImage {
	private static final int MAX_WIDTH = 4096;

	private SkyImage() {
	}

	static BufferedImage toPanorama(BufferedImage source) {
		double ratio = (double) source.getWidth() / source.getHeight();

		if (Math.abs(ratio - 2) < 0.05) {
			int width = Math.min(MAX_WIDTH, source.getWidth());
			return scaled(source, width, width / 2);
		}

		// Normales Bild: füllt die Hälfte über dem Horizont, einmal gespiegelt wiederholt, damit keine
		// Naht entsteht. Unter dem Horizont steht es auf dem Kopf.
		int width = Math.max(1024, Math.min(MAX_WIDTH, source.getWidth() * 2)) / 2 * 2;
		int height = width / 2;
		BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = result.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		int w = width / 2;
		int h = height / 2;
		g.drawImage(source, 0, 0, w, h, null);
		g.drawImage(source, width, 0, -w, h, null);
		g.drawImage(source, 0, height, w, -h, null);
		g.drawImage(source, width, height, -w, -h, null);
		g.dispose();
		return result;
	}

	/** Das Bild unverändert, höchstens verkleinert. */
	static BufferedImage flat(BufferedImage source) {
		double scale = Math.min(1, (double) MAX_WIDTH / Math.max(source.getWidth(), source.getHeight()));
		return scaled(source, Math.max(1, (int) (source.getWidth() * scale)), Math.max(1, (int) (source.getHeight() * scale)));
	}

	private static BufferedImage scaled(BufferedImage source, int width, int height) {
		BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = result.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(source, 0, 0, width, height, null);
		g.dispose();
		return result;
	}

	/** Mitgelieferter Himmel: klare Nacht mit schwacher Milchstraße. */
	static BufferedImage nightSky(int width) {
		int height = width / 2;
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				double[] d = direction(x, y, width, height);
				// Zum Horizont hin heller, wie echte Luft.
				double horizon = Math.pow(1 - Math.min(1, Math.abs(d[1])), 3);
				double band = milkyWay(d);
				double r = 0.012 + 0.020 * horizon + 0.115 * band;
				double g = 0.018 + 0.050 * horizon + 0.115 * band;
				double b = 0.040 + 0.085 * horizon + 0.135 * band;
				// Feines Rauschen gegen sichtbare Farbstufen.
				double grain = (hash(x, y, 5) - 0.5) / 160;
				image.setRGB(x, y, rgb(r + grain, g + grain, b + grain));
			}
		}

		java.util.Random random = new java.util.Random(11);
		int stars = width * 3;

		for (int i = 0; i < stars; i++) {
			int x = random.nextInt(width);
			// Gleichmäßig auf der Kugel, sonst drängen sich die Sterne an den Polen.
			int y = (int) (Math.acos(1 - 2 * random.nextDouble()) / Math.PI * (height - 1));

			// In der Milchstraße stehen mehr Sterne.
			if (random.nextDouble() > 0.35 + 1.6 * milkyWay(direction(x, y, width, height))) {
				continue;
			}

			// Viele schwache, wenige helle Sterne; Farbe von bläulich bis warm.
			double bright = 0.16 + 0.84 * Math.pow(random.nextDouble(), 7);
			double warm = random.nextDouble();
			double[] tint = {0.82 + 0.18 * warm, 0.90 + 0.04 * warm, 1.0 - 0.22 * warm};
			star(image, x, y, bright, tint);
		}

		return image;
	}

	private static void star(BufferedImage image, int x, int y, double bright, double[] tint) {
		int size = bright > 0.7 ? 2 : 1;

		for (int dy = -size; dy <= size; dy++) {
			for (int dx = -size; dx <= size; dx++) {
				double glow = bright * Math.exp(-(dx * dx + dy * dy) * (size == 2 ? 0.9 : 2.2));
				int px = Math.floorMod(x + dx, image.getWidth());
				int py = Math.max(0, Math.min(image.getHeight() - 1, y + dy));
				int old = image.getRGB(px, py);
				image.setRGB(px, py, rgb((old >> 16 & 255) / 255.0 + glow * tint[0], (old >> 8 & 255) / 255.0
						+ glow * tint[1], (old & 255) / 255.0 + glow * tint[2]));
			}
		}
	}

	private static double[] direction(int x, int y, int width, int height) {
		double theta = (y + 0.5) / height * Math.PI;
		double phi = (x + 0.5) / width * 2 * Math.PI;
		return new double[] {Math.sin(theta) * Math.cos(phi), Math.cos(theta), Math.sin(theta) * Math.sin(phi)};
	}

	/** Helligkeit der Milchstraße (0..1) mit dunklen Staubwolken in der Mitte. */
	private static double milkyWay(double[] d) {
		double offset = d[0] * 0.62 + d[1] * 0.35 + d[2] * 0.70;
		double wide = Math.exp(-offset * offset / 0.045);

		if (wide < 0.01) {
			return 0;
		}

		double cloud = fbm(d[0] * 4, d[1] * 4 + 9, d[2] * 4, 5);
		double dust = smooth(0.46, 0.64, fbm(d[0] * 5 + 20, d[1] * 5, d[2] * 5, 5))
				* Math.exp(-offset * offset / 0.010);
		return Math.max(0, wide * (0.25 + 1.1 * (cloud - 0.25)) * (1 - 0.8 * dust));
	}

	private static int rgb(double r, double g, double b) {
		return channel(r) << 16 | channel(g) << 8 | channel(b);
	}

	private static int channel(double value) {
		return (int) (Math.max(0, Math.min(1, value)) * 255);
	}

	private static double smooth(double low, double high, double value) {
		double t = Math.max(0, Math.min(1, (value - low) / (high - low)));
		return t * t * (3 - 2 * t);
	}

	private static double fbm(double x, double y, double z, int octaves) {
		double sum = 0;
		double weight = 0.5;
		double total = 0;

		for (int i = 0; i < octaves; i++) {
			sum += weight * noise(x, y, z);
			total += weight;
			weight *= 0.5;
			x *= 2.03;
			y *= 2.03;
			z *= 2.03;
		}

		return sum / total;
	}

	private static double noise(double x, double y, double z) {
		int ix = (int) Math.floor(x);
		int iy = (int) Math.floor(y);
		int iz = (int) Math.floor(z);
		double fx = fade(x - ix);
		double fy = fade(y - iy);
		double fz = fade(z - iz);
		double result = 0;

		for (int corner = 0; corner < 8; corner++) {
			int cx = corner & 1;
			int cy = corner >> 1 & 1;
			int cz = corner >> 2;
			result += hash(ix + cx, iy + cy, iz + cz) * (cx == 1 ? fx : 1 - fx) * (cy == 1 ? fy : 1 - fy)
					* (cz == 1 ? fz : 1 - fz);
		}

		return result;
	}

	private static double fade(double t) {
		return t * t * (3 - 2 * t);
	}

	private static double hash(int x, int y, int z) {
		int h = x * 374761393 + y * 668265263 + z * 1274126177;
		h = (h ^ h >>> 13) * 1103515245;
		return ((h ^ h >>> 16) & 0xFFFFFF) / (double) 0xFFFFFF;
	}
}
