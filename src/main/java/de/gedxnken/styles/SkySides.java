package de.gedxnken.styles;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;

import javax.imageio.ImageIO;

/** Bis zu vier Bilder am Himmel, je eines nach Norden, Osten, Süden und Westen. */
final class SkySides {
	static final int COUNT = 4;
	static final String[] NAMES = {"Norden", "Osten", "Süden", "Westen"};
	/** Blickrichtungen wie im Spiel. */
	static final int[] YAW = {180, 270, 0, 90};
	private static final double RADIUS = 25;
	private static final int STEPS = 24;
	private static final int ROWS = 14;
	/** Bis hier deckt ein Bild voll, dahinter blendet es ins nächste über. */
	private static final double FULL = 45;
	private static final double SOFT = 3.5;
	/** So breit darf ein freigestelltes Motiv werden, ohne seinen Nachbarn zu verdecken. */
	private static final double WIDEST = 88;

	private SkySides() {
	}

	/** Ein fertiges Bild: ausgeschnitten oder ganz. */
	record Look(CutOut.Motif motif, boolean cut) {
		BufferedImage image() {
			return motif.image();
		}
	}

	static boolean active() {
		return StyleConfig.get().skySided && StyleConfig.get().skySides.stream().anyMatch(file -> !file.isEmpty());
	}

	/** Was wirklich zu sehen ist, Norden, Osten, Süden, Westen; "" heißt frei. */
	static String[] shown() {
		List<String> own = StyleConfig.get().skySides;
		String[] sides = own.toArray(new String[0]);

		if (!StyleConfig.get().skyFill) {
			return sides;
		}

		for (int i = 0; i < COUNT; i++) {
			// Am liebsten das Bild von gegenüber, dann wechseln sich zwei Bilder ab. Sonst das vom nächsten Nachbarn.
			for (int step : new int[] {2, 3, 1}) {
				if (sides[i].isEmpty()) {
					sides[i] = own.get((i + step) % COUNT);
				}
			}
		}

		return sides;
	}

	/** Ob das Bild gerade am Himmel hängt. */
	static boolean chosen(String file) {
		return active() ? StyleConfig.get().skySides.contains(file) : StyleConfig.get().skyFile.equals(file);
	}

	/** Klick auf ein Bild im Menü: kommt dazu oder geht wieder weg. Ab dem zweiten hängt jedes auf einer eigenen Seite. */
	static void toggle(String file) {
		StyleConfig config = StyleConfig.get();
		List<String> sides = config.skySides;

		if (file.equals(SkyRenderer.BUILT_IN) || !active() && config.skyFile.equals(SkyRenderer.BUILT_IN)) {
			config.skyFile = file;
			config.skySided = false;
			return;
		}

		if (chosen(file)) {
			List<String> rest = active() ? sides.stream().filter(other -> !other.isEmpty() && !other.equals(file)).distinct().toList() : List.of();

			if (!rest.isEmpty()) {
				sides.replaceAll(other -> other.equals(file) ? "" : other);
				config.skyFile = rest.get(0);
				config.skySided = rest.size() > 1;
			}

			return;
		}

		if (!active() && !(sides.contains(config.skyFile) && sides.contains(file))) {
			sides.replaceAll(other -> "");
			sides.set(0, config.skyFile);
		}

		if (!sides.contains(file)) {
			int free = sides.indexOf("");
			sides.set(free < 0 ? COUNT - 1 : free, file);
		}

		// Das zuletzt angeklickte öffnet sich bei "Motiv freistellen".
		config.skyFile = file;
		config.skySided = true;
	}

	/** Die Seiten, auf denen das Bild zu sehen ist, zum Beispiel "Norden, Süden". */
	static String where(String file) {
		String[] shown = shown();
		return java.util.stream.IntStream.range(0, COUNT).filter(i -> shown[i].equals(file)).mapToObj(i -> Lang.t(NAMES[i])).collect(java.util.stream.Collectors.joining(", "));
	}

	static Look load(String file, int most) throws IOException {
		BufferedImage source = SkyRenderer.read(file);

		if (SkyRenderer.cut(file)) {
			CutOut.Motif motif = CutOut.motif(source, ImageIO.read(SkyRenderer.mask(file).toFile()));

			if (motif != null) {
				return new Look(new CutOut.Motif(CutOut.limited(motif.image(), most), motif.grounded()), true);
			}
		}

		return new Look(new CutOut.Motif(CutOut.limited(source, most), true), false);
	}

	/** Ein ganzes Bild als gebogenes Stück Wand: halbe Breite in Grad, Unterkante und Höhe. */
	private record Wall(double half, double low, double high) {
		static Wall of(double aspect) {
			double half = (FULL + SOFT) * Math.min(1, StyleConfig.get().tune("sky.size"));
			double high = Math.min(2.4, 2 * Math.toRadians(half) / aspect);
			half = Math.toDegrees(high * aspect / 2);
			return new Wall(half, -0.17 * high + SkyRenderer.lift() * high, high);
		}

		double alpha(double across, double v) {
			double side = soft((1 - Math.abs(across)) * half / SOFT);
			return side * soft(v / 0.3) * soft((1 - v) / 0.1);
		}
	}

	private static double soft(double value) {
		double t = Math.max(0, Math.min(1, value));
		return t * t * (3 - 2 * t);
	}

	static void mesh(Mesh out, double aspect, boolean grounded, boolean cut, int side, int rgb, double alpha) {
		if (cut) {
			SkyMotif.mesh(out, aspect, grounded, YAW[side], WIDEST, StyleConfig.argb(alpha, rgb));
			return;
		}

		Wall wall = Wall.of(aspect);

		for (int step = 0; step < STEPS; step++) {
			for (int row = 0; row < ROWS; row++) {
				point(out, wall, side, step, row, rgb, alpha);
				point(out, wall, side, step, row + 1, rgb, alpha);
				point(out, wall, side, step + 1, row + 1, rgb, alpha);
				point(out, wall, side, step + 1, row, rgb, alpha);
			}
		}
	}

	private static void point(Mesh out, Wall wall, int side, int step, int row, int rgb, double alpha) {
		double v = (double) row / ROWS;
		// An den Rändern stehen die Punkte enger, dort wird weich übergeblendet.
		double even = 2.0 * step / STEPS - 1;
		double across = Math.sin(even * Math.PI / 2);
		double yaw = Math.toRadians(YAW[side] + across * wall.half);
		out.add((float) (-Math.sin(yaw) * RADIUS), (float) ((wall.low + wall.high * (1 - v)) * RADIUS), (float) (Math.cos(yaw) * RADIUS),
				StyleConfig.argb(alpha * wall.alpha(across, v), rgb), (float) ((across + 1) / 2), (float) v);
	}

	/** Zeichnet ein Bild ins Panorama für die Spiegelungen. */
	static void bake(BufferedImage panorama, Look look, int side) {
		if (look.cut) {
			SkyMotif.bake(panorama, look.motif, YAW[side], WIDEST);
			return;
		}

		BufferedImage image = look.image();
		Wall wall = Wall.of(look.motif.aspect());
		int width = panorama.getWidth();
		int height = panorama.getHeight();

		for (int x = 0; x < width; x++) {
			double around = (x + 0.5) / width * 2 * Math.PI;
			double yaw = Math.toDegrees(Math.atan2(-Math.cos(around), Math.sin(around)));
			double across = (((yaw - YAW[side]) % 360 + 540) % 360 - 180) / wall.half;

			if (Math.abs(across) >= 1) {
				continue;
			}

			for (int y = 1; y < height - 1; y++) {
				double v = 1 - (1 / Math.tan((y + 0.5) / height * Math.PI) - wall.low) / wall.high;

				if (v >= 0 && v < 1) {
					int pixel = image.getRGB((int) ((across + 1) / 2 * image.getWidth()), (int) (v * image.getHeight()));
					panorama.setRGB(x, y, 0xFF000000 | Controls.mix(panorama.getRGB(x, y), pixel, wall.alpha(across, v) * (pixel >>> 24) / 255.0));
				}
			}
		}
	}
}
