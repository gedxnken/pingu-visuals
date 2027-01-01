package de.gedxnken.styles;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

/**
 * Glatte Rundungen und Icons. Die Bilder entstehen genau in der Auflösung des Bildschirms, darum
 * bleiben die Kanten bei jeder GUI-Skalierung sauber.
 */
final class Ui {
	private static final Map<String, Identifier> TEXTURES = new HashMap<>();
	private static final Set<String> BROKEN = new HashSet<>();

	private Ui() {
	}

	private static int scale() {
		return Fine.unit();
	}

	/** Wendet die Rundung aus dem Menü an. Was als Kreis gedacht ist, bleibt einer. */
	private static int radius(int wanted, int width, int height) {
		int half = Math.min(width, height) / 2;
		int round = Theme.look().round;
		return round == 0 ? 0 : wanted >= half && half <= 7 ? half : Math.min(half, (int) Math.round(wanted * round / 100.0));
	}

	/** Rechteck mit runden Ecken. Die Teile überlappen nicht, durchsichtige Farben bleiben gleichmäßig. */
	static void rounded(DrawContext context, int x1, int y1, int x2, int y2, int radius, int color) {
		int r = radius(radius, x2 - x1, y2 - y1);

		if (r <= 0) {
			context.fill(x1, y1, x2, y2, color);
			return;
		}

		context.fill(x1 + r, y1, x2 - r, y1 + r, color);
		context.fill(x1, y1 + r, x2, y2 - r, color);
		context.fill(x1 + r, y2 - r, x2 - r, y2, color);

		int pixels = 2 * r * scale();
		Identifier circle = circle(pixels);
		int half = pixels / 2;
		corner(context, circle, x1, y1, 0, 0, r, half, pixels, color);
		corner(context, circle, x2 - r, y1, half, 0, r, half, pixels, color);
		corner(context, circle, x1, y2 - r, 0, half, r, half, pixels, color);
		corner(context, circle, x2 - r, y2 - r, half, half, r, half, pixels, color);
	}

	/** Wie rounded, mit einem Verlauf von oben nach unten. Für große Flächen. */
	static void tall(DrawContext context, int x1, int y1, int x2, int y2, int radius, int from, int to) {
		int r = radius(radius, x2 - x1, y2 - y1);

		if (from == to) {
			rounded(context, x1, y1, x2, y2, radius, from);
			return;
		}

		context.fillGradient(x1, y1 + r, x2, y2 - r, from, to);

		if (r > 0) {
			context.fill(x1 + r, y1, x2 - r, y1 + r, from);
			context.fill(x1 + r, y2 - r, x2 - r, y2, to);
			int pixels = 2 * r * scale();
			int half = pixels / 2;
			Identifier circle = circle(pixels);
			corner(context, circle, x1, y1, 0, 0, r, half, pixels, from);
			corner(context, circle, x2 - r, y1, half, 0, r, half, pixels, from);
			corner(context, circle, x1, y2 - r, 0, half, r, half, pixels, to);
			corner(context, circle, x2 - r, y2 - r, half, half, r, half, pixels, to);
		}
	}

	/** Verlauf von links nach rechts, in schmalen Streifen. Für Knöpfe und Kacheln. */
	static void wide(DrawContext context, int x1, int y1, int x2, int y2, int radius, int from, int to) {
		int width = x2 - x1;
		int r = radius(radius, width, y2 - y1);
		int unit = scale();
		int pixels = 2 * r * unit;
		int half = pixels / 2;
		Identifier circle = r > 0 ? circle(pixels) : null;

		for (int i = 0; i < r; i++) {
			int left = Controls.mix(from, to, (i + 0.5) / width);
			int right = Controls.mix(from, to, (width - r + i + 0.5) / width);
			slice(context, circle, x1 + i, y1, i * unit, 0, r, unit, half, pixels, left);
			slice(context, circle, x1 + i, y2 - r, i * unit, half, r, unit, half, pixels, left);
			slice(context, circle, x2 - r + i, y1, half + i * unit, 0, r, unit, half, pixels, right);
			slice(context, circle, x2 - r + i, y2 - r, half + i * unit, half, r, unit, half, pixels, right);

			if (y2 - r > y1 + r) {
				context.fill(x1 + i, y1 + r, x1 + i + 1, y2 - r, left);
				context.fill(x2 - r + i, y1 + r, x2 - r + i + 1, y2 - r, right);
			}
		}

		int step = Math.max(1, (width - 2 * r) / 14);

		for (int x = x1 + r; x < x2 - r; x += step) {
			int end = Math.min(x2 - r, x + step);
			context.fill(x, y1, end, y2, Controls.mix(from, to, ((x + end) / 2.0 - x1) / width));
		}
	}

	private static void slice(DrawContext context, Identifier circle, int x, int y, int u, int v, int height, int regionWidth, int regionHeight, int texture, int color) {
		context.drawTexture(RenderPipelines.GUI_TEXTURED, circle, x, y, u, v, 1, height, regionWidth, regionHeight, texture, texture, color);
	}

	private static final int PATTERN = 96;

	/** Feines Muster über eine Fläche gekachelt, in den Pixeln des Menüs. */
	static void pattern(DrawContext context, int kind, int x1, int y1, int x2, int y2, int color) {
		Identifier id = TEXTURES.computeIfAbsent("pattern/" + kind, key -> {
			NativeImage image = new NativeImage(PATTERN, PATTERN, false);
			boolean[][] dots = patternDots(kind);

			for (int y = 0; y < PATTERN; y++) {
				for (int x = 0; x < PATTERN; x++) {
					image.setColorArgb(x, y, dots[x][y] ? 0xFFFFFFFF : 0);
				}
			}

			return register(key, image);
		});

		for (int y = y1; y < y2; y += PATTERN) {
			for (int x = x1; x < x2; x += PATTERN) {
				int width = Math.min(PATTERN, x2 - x);
				int height = Math.min(PATTERN, y2 - y);
				context.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, width, height, width, height, PATTERN, PATTERN, color);
			}
		}
	}

	private static boolean[][] patternDots(int kind) {
		boolean[][] dots = new boolean[PATTERN][PATTERN];
		java.util.Random random = new java.util.Random(kind * 97L);

		switch (kind) {
			case 1 -> {
				for (int i = 0; i < PATTERN * PATTERN; i++) {
					int x = i % PATTERN;
					int y = i / PATTERN;
					dots[x][y] = x % 12 == 5 && y % 12 == 5 || x % 12 == 11 && y % 12 == 11;
				}
			}
			case 2 -> {
				for (int i = 0; i < PATTERN * PATTERN; i++) {
					dots[i % PATTERN][i / PATTERN] = (i % PATTERN / 16 + i / PATTERN / 16) % 2 == 0;
				}
			}
			case 3 -> {
				for (int i = 0; i < 34; i++) {
					stamp(dots, random.nextInt(PATTERN), random.nextInt(PATTERN), i % 7 == 0 ? new int[] {0, 0, 1, 0, -1, 0, 0, 1, 0, -1, 2, 0, -2, 0, 0, 2, 0, -2} : new int[] {0, 0});
				}
			}
			case 4 -> {
				int[] flake = {0, 0, 1, 1, -1, -1, 1, -1, -1, 1, 2, 0, -2, 0, 0, 2, 0, -2};

				for (int i = 0; i < 9; i++) {
					stamp(dots, 12 + i % 3 * 32 + random.nextInt(12), 10 + i / 3 * 32 + random.nextInt(14), flake);
					stamp(dots, random.nextInt(PATTERN), random.nextInt(PATTERN), new int[] {0, 0});
					stamp(dots, random.nextInt(PATTERN), random.nextInt(PATTERN), new int[] {0, 0, 1, 0, 0, 1, 1, 1});
				}
			}
			default -> {
				for (int i = 0; i < PATTERN * PATTERN; i++) {
					dots[i % PATTERN][i / PATTERN] = (i % PATTERN + i / PATTERN) % 12 == 0;
				}
			}
		}

		return dots;
	}

	private static void stamp(boolean[][] dots, int x, int y, int[] shape) {
		for (int i = 0; i < shape.length; i += 2) {
			dots[Math.floorMod(x + shape[i], PATTERN)][Math.floorMod(y + shape[i + 1], PATTERN)] = true;
		}
	}

	private static void corner(DrawContext context, Identifier circle, int x, int y, int u, int v, int size, int region,
			int texture, int color) {
		context.drawTexture(RenderPipelines.GUI_TEXTURED, circle, x, y, u, v, size, size, region, region, texture,
				texture, color);
	}

	private static Identifier circle(int pixels) {
		return TEXTURES.computeIfAbsent("circle/" + pixels, key -> {
			NativeImage image = new NativeImage(pixels, pixels, false);
			double radius = pixels / 2.0;

			for (int y = 0; y < pixels; y++) {
				for (int x = 0; x < pixels; x++) {
					double distance = Math.hypot(x + 0.5 - radius, y + 0.5 - radius);
					double cover = Math.max(0, Math.min(1, radius - distance + 0.5));
					image.setColorArgb(x, y, StyleConfig.argb(cover, 0xFFFFFF));
				}
			}

			return register(key, image);
		});
	}

	/**
	 * Lichtkante einer Glasscheibe: Licht von links oben, Gegenlicht rechts unten, dazu ein schwacher
	 * Schein nach innen. Ecken in Originalgröße, die Kanten werden dazwischen gestreckt.
	 */
	static void rim(DrawContext context, int x1, int y1, int x2, int y2, int radius, int color) {
		int r = radius(radius, x2 - x1, y2 - y1);

		if (r <= 0) {
			return;
		}

		int unit = scale();
		int corner = r * unit;
		int size = 2 * corner + unit;
		Identifier id = rimTexture(corner, unit, size);
		int[] xs = {x1, x1 + r, x2 - r, x2};
		int[] ys = {y1, y1 + r, y2 - r, y2};
		int[] uv = {0, corner, corner + unit};
		int[] part = {corner, unit, corner};

		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 3; column++) {
				int width = xs[column + 1] - xs[column];
				int height = ys[row + 1] - ys[row];

				// Die Mitte ist leer.
				if ((row != 1 || column != 1) && width > 0 && height > 0) {
					context.drawTexture(RenderPipelines.GUI_TEXTURED, id, xs[column], ys[row], uv[column], uv[row], width, height,
							part[column], part[row], size, size, color);
				}
			}
		}
	}

	private static Identifier rimTexture(int corner, int unit, int size) {
		return TEXTURES.computeIfAbsent("rim/" + corner + "_" + unit, key -> {
			NativeImage image = new NativeImage(size, size, false);

			for (int y = 0; y < size; y++) {
				for (int x = 0; x < size; x++) {
					// Abstand zum geraden Mittelstück; darüber hinaus zählt der Kreisbogen der Ecke.
					double dx = x + 0.5 - Math.max(corner, Math.min(corner + unit, x + 0.5));
					double dy = y + 0.5 - Math.max(corner, Math.min(corner + unit, y + 0.5));
					double distance = Math.hypot(dx, dy);
					double depth = corner - distance;
					double alpha = 0;

					if (depth > -0.5 && distance > 0) {
						double facing = -(dx * 0.6 + dy * 0.8) / distance;
						double light = facing > 0 ? facing : -facing * 0.55;
						double line = Math.exp(-Math.max(0, depth - 0.5) / (0.45 * unit)) * (0.16 + 0.84 * light * light);
						double glow = Math.exp(-Math.max(0, depth) / (2.2 * unit)) * 0.13;
						// Bis zur Mitte auf null, sonst sähe man dort eine Stufe.
						double fade = Math.min(1, Math.max(0, depth / corner < 0.6 ? 1 : (1 - depth / corner) / 0.4));
						alpha = Math.min(1, line + glow) * fade * Math.min(1, depth + 0.5);
					}

					image.setColorArgb(x, y, StyleConfig.argb(alpha, 0xFFFFFF));
				}
			}

			return register(key, image);
		});
	}

	/** Kreis mit allen Farbtönen rundherum. */
	static void rainbow(DrawContext context, int x, int y, int size) {
		int pixels = size * scale();
		Identifier id = TEXTURES.computeIfAbsent("rainbow/" + pixels, key -> {
			NativeImage image = new NativeImage(pixels, pixels, false);
			double radius = pixels / 2.0;

			for (int py = 0; py < pixels; py++) {
				for (int px = 0; px < pixels; px++) {
					double dx = px + 0.5 - radius;
					double dy = py + 0.5 - radius;
					double cover = Math.max(0, Math.min(1, radius - Math.hypot(dx, dy) + 0.5));
					image.setColorArgb(px, py,
							StyleConfig.argb(cover, StyleConfig.hsv(Math.atan2(dy, dx) / (2 * Math.PI) + 0.5)));
				}
			}

			return register(key, image);
		});
		context.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, size, size, pixels, pixels, pixels, pixels,
				0xFFFFFFFF);
	}

	static void icon(DrawContext context, String name, int x, int y, int size, int color) {
		int pixels = size * scale();
		String key = "icon/" + name + "/" + pixels;

		if (BROKEN.contains(key)) {
			return;
		}

		Identifier id = TEXTURES.get(key);

		if (id == null) {
			try {
				BufferedImage source = Icons.render(name, pixels);
				NativeImage image = new NativeImage(pixels, pixels, false);

				for (int py = 0; py < pixels; py++) {
					for (int px = 0; px < pixels; px++) {
						image.setColorArgb(px, py, source.getRGB(px, py));
					}
				}

				id = register(key, image);
				TEXTURES.put(key, id);
			} catch (RuntimeException | LinkageError e) {
				// Ohne Icon bleibt das Menü trotzdem benutzbar.
				BROKEN.add(key);
				GedxnkenStyles.LOGGER.warn("Icon nicht gezeichnet: " + name, e);
				return;
			}
		}

		context.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, size, size, pixels, pixels, pixels, pixels,
				color);
	}

	private static Identifier register(String key, NativeImage image) {
		Identifier id = Identifier.of("gedxnkenstyles", "ui/" + key);
		SkyRenderer.upload(id, image);
		return id;
	}
}
