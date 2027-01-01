package de.gedxnken.styles;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Comparator;
import java.util.List;

import javax.imageio.ImageIO;

/** Kleine Bilder für die Kacheln: Blöcke als Würfel, Rüstung angezogen, alles andere flach. */
final class PackImages {
	static final int SIZE = 96;

	private PackImages() {
	}

	static BufferedImage render(PackLibrary.Subject subject, PackLibrary.Pack pack) throws IOException {
		BufferedImage out = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		String key = subject.key();

		if (subject.category().equals("Rüstung")) {
			armor(g, subject, pack, key.substring(key.indexOf('/') + 1));
		} else if (subject.paths().contains("textures/item/" + key + ".png")) {
			flat(g, read(pack, "textures/item/" + key + ".png"));
		} else if (subject.category().equals("Blöcke")) {
			block(g, subject, pack, key);
		} else {
			flat(g, read(pack, main(subject)));
		}

		g.dispose();
		return out;
	}

	/** Das aussagekräftigste Bild einer Gruppe: volle Herzen, sonst der kürzeste Name. */
	private static String main(PackLibrary.Subject subject) {
		return subject.paths().stream().min(Comparator.comparing((String path) -> !path.matches(".*[/_]full\\.png"))
				.thenComparing(String::length).thenComparing(Comparator.naturalOrder())).orElseThrow();
	}

	/** Fehlt die Datei im Pack, zeigt das Spiel dort das Original. */
	private static BufferedImage read(PackLibrary.Pack pack, String path) throws IOException {
		byte[] data = PackLibrary.read(pack, path);
		PackLibrary.Pack source = data == null ? null : pack;

		if (data == null) {
			data = PackLibrary.read(null, path);
		}

		BufferedImage image = data == null ? null : ImageIO.read(new ByteArrayInputStream(data));

		if (image == null) {
			throw new IOException("kein Bild: " + path);
		}

		// Bei Animationen liegen die Bilder untereinander, das erste reicht.
		boolean animated = image.getHeight() > image.getWidth() && image.getHeight() % image.getWidth() == 0
				&& (path.startsWith("textures/block/") || path.startsWith("textures/item/")
						|| PackLibrary.read(source, path + ".mcmeta") != null);
		return animated ? image.getSubimage(0, 0, image.getWidth(), image.getWidth()) : image;
	}

	private static void flat(Graphics2D g, BufferedImage image) {
		double scale = Math.min((SIZE - 12.0) / image.getWidth(), (SIZE - 12.0) / image.getHeight());

		// Ganze Vielfache halten die Pixel gleich groß.
		if (scale >= 1) {
			scale = Math.floor(scale);
		}

		int width = Math.max(1, (int) (image.getWidth() * scale));
		int height = Math.max(1, (int) (image.getHeight() * scale));
		g.drawImage(image, (SIZE - width) / 2, (SIZE - height) / 2, width, height, null);
	}

	private static void block(Graphics2D g, PackLibrary.Subject subject, PackLibrary.Pack pack, String key) throws IOException {
		BufferedImage top = first(subject, pack, List.of(key + "_top", key + "_still", key + "_end", key));
		BufferedImage side = first(subject, pack, List.of(key + "_front", key + "_side", key + "_still", key, key + "_top"));

		if (side == null) {
			flat(g, read(pack, main(subject)));
			return;
		}

		top = top == null ? side : top;
		int tint = tint(key);

		if (tint != 0) {
			top = tinted(top, tint);
			// Beim Grasblock ist nur die Oberseite eingefärbt.
			side = key.equals("grass_block") ? side : tinted(side, tint);
		}

		if (!solid(side) && !key.matches(".*(glass|leaves|ice|spawner|slime|honey).*")) {
			flat(g, side);
			return;
		}

		face(g, top, 48, 5, 40, 20, -40, 20, 1);
		face(g, side, 8, 25, 40, 20, 0, 45, 0.8f);
		face(g, side, 48, 45, 40, -20, 0, 45, 0.6f);
	}

	private static BufferedImage first(PackLibrary.Subject subject, PackLibrary.Pack pack, List<String> names) throws IOException {
		for (String name : names) {
			String path = "textures/block/" + name + ".png";

			if (subject.paths().contains(path) || PackLibrary.read(null, path) != null) {
				return read(pack, path);
			}
		}

		return null;
	}

	/** Legt ein Bild auf eine schräge Fläche: Ecke und die beiden Kanten, die von ihr ausgehen. */
	private static void face(Graphics2D g, BufferedImage image, double x, double y, double ux, double uy, double vx, double vy,
			float light) {
		BufferedImage shaded = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);

		for (int py = 0; py < image.getHeight(); py++) {
			for (int px = 0; px < image.getWidth(); px++) {
				int argb = image.getRGB(px, py);
				shaded.setRGB(px, py, argb & 0xFF000000 | (int) ((argb >> 16 & 255) * light) << 16
						| (int) ((argb >> 8 & 255) * light) << 8 | (int) ((argb & 255) * light));
			}
		}

		double w = image.getWidth();
		double h = image.getHeight();
		g.drawImage(shaded, new AffineTransform(ux / w, uy / w, vx / h, vy / h, x, y), null);
	}

	private static boolean solid(BufferedImage image) {
		int clear = 0;

		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				clear += image.getRGB(x, y) >>> 24 < 20 ? 1 : 0;
			}
		}

		return clear < image.getWidth() * image.getHeight() * 0.08;
	}

	/** Pflanzen und Wasser sind im Pack grau, die Farbe gibt erst das Spiel dazu. */
	private static int tint(String key) {
		if (key.equals("water")) {
			return 0x3F76E4;
		}

		return key.matches("grass_block|short_grass|tall_grass|fern|large_fern|vine|lily_pad|(oak|spruce|birch|jungle|acacia|dark_oak|mangrove)_leaves")
				? 0x79C05A : 0;
	}

	private static BufferedImage tinted(BufferedImage image, int tint) {
		BufferedImage result = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);

		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int argb = image.getRGB(x, y);
				result.setRGB(x, y, argb & 0xFF000000 | (argb >> 16 & 255) * (tint >> 16 & 255) / 255 << 16
						| (argb >> 8 & 255) * (tint >> 8 & 255) / 255 << 8 | (argb & 255) * (tint & 255) / 255);
			}
		}

		return result;
	}

	/** Setzt die Vorderseiten aus der Rüstungs-Textur zu einer Figur zusammen. */
	private static void armor(Graphics2D g, PackLibrary.Subject subject, PackLibrary.Pack pack, String material)
			throws IOException {
		String upper = "textures/entity/equipment/humanoid/" + material + ".png";
		String lower = "textures/entity/equipment/humanoid_leggings/" + material + ".png";
		boolean legs = PackLibrary.read(null, lower) != null;
		BufferedImage first = PackLibrary.read(null, upper) == null ? read(pack, main(subject)) : read(pack, upper);

		if (legs) {
			BufferedImage second = read(pack, lower);
			part(g, second, 4, 20, 4, 12, 4, 20, false);
			part(g, second, 4, 20, 4, 12, 4, 20, true);
			part(g, second, 20, 20, 8, 12, 4, 8, false);
		}

		part(g, first, 4, 20, 4, 12, 4, 20, false);
		part(g, first, 4, 20, 4, 12, 4, 20, true);
		part(g, first, 20, 20, 8, 12, 4, 8, false);
		part(g, first, 44, 20, 4, 12, 0, 8, false);
		part(g, first, 44, 20, 4, 12, 0, 8, true);
		part(g, first, 8, 8, 8, 8, 4, 0, false);
	}

	/** Ausschnitt in den Maßen einer 64 mal 32 Textur auf eine 16 mal 32 Pixel große Figur; mirrored setzt ihn auf die andere Seite. */
	private static void part(Graphics2D g, BufferedImage image, int u, int v, int width, int height, int column, int row,
			boolean mirrored) {
		int scale = Math.max(1, image.getWidth() / 64);

		if ((u + width) * scale > image.getWidth() || (v + height) * scale > image.getHeight()) {
			return;
		}

		BufferedImage cut = image.getSubimage(u * scale, v * scale, width * scale, height * scale);
		int unit = SIZE / 32;
		int left = (SIZE - 16 * unit) / 2;
		int y = row * unit + (SIZE - 32 * unit) / 2;

		if (mirrored) {
			g.drawImage(cut, left + (16 - column) * unit, y, -width * unit, height * unit, null);
		} else {
			g.drawImage(cut, left + column * unit, y, width * unit, height * unit, null);
		}
	}
}
