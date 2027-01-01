package de.gedxnken.styles;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;

/** Eigenes Fadenkreuz. Gezeichnet wird in echten Bildpunkten, damit es bei jeder GUI-Größe scharf und mittig ist. */
public final class Crosshair {
	static final String MODULE = "crosshair";
	static final String[] SHAPES = {"Kreuz", "Punkt", "Kreuz + Punkt", "Kreis", "T-Form", "X", "Ecken", "Pfeil", "Kreis + Punkt", "Selbst gepixelt"};
	static final int OWN = SHAPES.length - 1;
	/** Ungerade, damit es einen Pixel genau in der Mitte gibt. */
	static final int GRID = 31;
	private static final Path FILE = StyleConfig.DIR.resolve("fadenkreuz.png");
	private static final int HIT = 0xFFFF4B4B;
	private static final int EDGE = 0xC0000000;

	/** Rechteck in Bildpunkten um die Mitte herum, rechts und unten nicht mehr dabei. */
	record Box(int left, int top, int right, int bottom) {
	}

	private static BufferedImage own;
	private static Canvas canvas;
	/** Wofür canvas gerade gezeichnet ist. */
	private static String painted = "";

	private Crosshair() {
	}

	/** Gibt true zurück, wenn das Spiel sein eigenes nicht mehr zeichnen soll. */
	public static boolean render(DrawContext context) {
		StyleConfig config = StyleConfig.get();
		MinecraftClient client = MinecraftClient.getInstance();

		if (!config.enabled || !config.crosshair || client.player == null || client.player.isSpectator()) {
			return false;
		}

		if (!client.options.getPerspective().isFirstPerson()) {
			return true;
		}

		int scale = Math.max(1, client.getWindow().getScaleFactor());
		boolean target = config.crosshairTarget && client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity;
		int color = target ? HIT : 0xFF000000 | config.rgb(MODULE, 0);
		context.getMatrices().pushMatrix();
		context.getMatrices().scale(1f / scale);
		int x = client.getWindow().getFramebufferWidth() / 2;
		int y = client.getWindow().getFramebufferHeight() / 2;
		int below;

		if (config.crosshairShape == OWN) {
			own(context, x, y, target);
			below = y + reach(own()) * config.crosshairScale;
		} else {
			List<Box> boxes = boxes(config.crosshairShape, config.crosshairSize, config.crosshairThickness, config.crosshairGap);
			shape(context, boxes, x, y, color);
			below = y + bottom(boxes);
		}

		float ready = client.player.getAttackCooldownProgress(0);

		if (config.crosshairCooldown && ready < 1) {
			int half = 12;
			int top = below + 6;
			context.fill(x - half - 1, top - 1, x + half + 1, top + 3, EDGE);
			context.fill(x - half, top, x - half + Math.round(half * 2 * ready), top + 2, color);
		}

		context.getMatrices().popMatrix();
		return true;
	}

	private static void shape(DrawContext context, List<Box> boxes, int x, int y, int color) {
		if (StyleConfig.get().crosshairEdge) {
			for (Box box : boxes) {
				context.fill(x + box.left - 1, y + box.top - 1, x + box.right + 1, y + box.bottom + 1, EDGE);
			}
		}

		for (Box box : boxes) {
			context.fill(x + box.left, y + box.top, x + box.right, y + box.bottom, color);
		}
	}

	/** Das gemalte Bild liegt als Textur bereit, das kostet pro Bild nur einen Zeichenbefehl. */
	private static void own(DrawContext context, int x, int y, boolean target) {
		StyleConfig config = StyleConfig.get();
		String wanted = config.crosshairEdge + "|" + target;

		if (canvas == null) {
			canvas = new Canvas(GRID + 2, GRID + 2, 0);
			painted = "";
		}

		if (!painted.equals(wanted)) {
			painted = wanted;
			BufferedImage image = own();
			canvas.paint((px, py) -> pixel(image, px - 1, py - 1, config.crosshairEdge, target));
		}

		int scale = config.crosshairScale;
		int size = (GRID + 2) * scale;
		canvas.draw(context, x - size / 2, y - size / 2, size, size);
	}

	/** Farbe einer Stelle; auch einen Pixel außerhalb des Bildes, dort liegt höchstens der Rand. */
	static int pixel(BufferedImage image, int x, int y, boolean edge, boolean target) {
		int argb = at(image, x, y);

		if (argb >>> 24 > 0) {
			return target ? argb & 0xFF000000 | HIT & 0xFFFFFF : argb;
		}

		for (int i = 0; edge && i < 9; i++) {
			if (at(image, x + i % 3 - 1, y + i / 3 - 1) >>> 24 > 127) {
				return EDGE;
			}
		}

		return 0;
	}

	private static int at(BufferedImage image, int x, int y) {
		return x < 0 || y < 0 || x >= GRID || y >= GRID ? 0 : image.getRGB(x, y);
	}

	/** So viele Pixel reicht das Bild von der Mitte nach unten. */
	private static int reach(BufferedImage image) {
		for (int y = GRID - 1; y > GRID / 2; y--) {
			for (int x = 0; x < GRID; x++) {
				if (image.getRGB(x, y) >>> 24 > 0) {
					return y + 1 - GRID / 2;
				}
			}
		}

		return 1;
	}

	static BufferedImage own() {
		if (own == null) {
			own = template(2);

			if (Files.exists(FILE)) {
				try {
					BufferedImage read = ImageIO.read(FILE.toFile());

					if (read != null && read.getWidth() == GRID && read.getHeight() == GRID) {
						own = read;
					}
				} catch (IOException | RuntimeException e) {
					GedxnkenStyles.LOGGER.warn("Fadenkreuz nicht lesbar", e);
				}
			}
		}

		return own;
	}

	/** Die gewählte Form als Vorlage zum Weitermalen. */
	static BufferedImage template(int shape) {
		StyleConfig config = StyleConfig.get();
		BufferedImage image = new BufferedImage(GRID, GRID, BufferedImage.TYPE_INT_ARGB);

		// Ein gemalter Pixel ist mehrere Bildpunkte groß, darum eine schmale Form.
		for (Box box : boxes(shape, 5, 1, 2)) {
			for (int y = box.top; y < box.bottom; y++) {
				for (int x = box.left; x < box.right; x++) {
					image.setRGB(GRID / 2 + x, GRID / 2 + y, 0xFF000000 | config.rgb(MODULE, 0));
				}
			}
		}

		return image;
	}

	static void edit() {
		int shape = StyleConfig.get().crosshairShape;
		BufferedImage start = shape == OWN || Files.exists(FILE) ? own() : template(shape);
		MinecraftClient client = MinecraftClient.getInstance();
		client.setScreen(new PixelEditor(Lang.t("Fadenkreuz pixeln"), List.of(new PixelEditor.Sheet("", start)), true,
				() -> client.setScreen(Board.menu()), changed -> save(changed.get(0).image())));
	}

	static void save(BufferedImage image) {
		own = image;
		painted = "";
		StyleConfig.get().crosshair = true;
		StyleConfig.get().crosshairShape = OWN;
		StyleConfig.get().save();

		try {
			Files.createDirectories(FILE.getParent());
			ImageIO.write(image, "png", FILE.toFile());
		} catch (IOException e) {
			GedxnkenStyles.LOGGER.warn("Fadenkreuz nicht gespeichert", e);
			GedxnkenStyles.message("Fadenkreuz nicht gespeichert, siehe latest.log");
		}
	}

	private static int bottom(List<Box> boxes) {
		return boxes.stream().mapToInt(Box::bottom).max().orElse(0);
	}

	static List<Box> boxes(int shape, int size, int thickness, int gap) {
		List<Box> boxes = new ArrayList<>();
		int low = -(thickness / 2);
		int high = low + thickness;

		switch (shape) {
			case 1 -> dot(boxes, Math.max(1, thickness));
			case 2 -> {
				arms(boxes, size, low, high, gap + thickness, true);
				dot(boxes, thickness);
			}
			case 3 -> circle(boxes, size + gap, thickness);
			case 4 -> arms(boxes, size, low, high, gap, false);
			case 5 -> {
				for (int i = gap; i < size + gap; i++) {
					// Rechts und unten liegt die Mitte einen Punkt weiter, sonst wird das X schief.
					for (int sx = 0; sx < 2; sx++) {
						for (int sy = 0; sy < 2; sy++) {
							int px = sx == 0 ? low + i : low - i;
							int py = sy == 0 ? low + i : low - i;
							boxes.add(new Box(px, py, px + thickness, py + thickness));
						}
					}
				}
			}
			case 6 -> {
				int out = size + gap;
				int length = Math.max(thickness + 1, size * 2 / 3);

				for (int sx = -1; sx < 2; sx += 2) {
					for (int sy = -1; sy < 2; sy += 2) {
						boxes.add(box(sx * out, sy * out, sx * (out - length), sy * (out - thickness)));
						boxes.add(box(sx * out, sy * (out - thickness), sx * (out - thickness), sy * (out - length)));
					}
				}
			}
			case 7 -> {
				for (int i = 0; i < size; i++) {
					boxes.add(new Box(low - i, gap + i, high - i, gap + i + thickness));

					if (i > 0) {
						boxes.add(new Box(low + i, gap + i, high + i, gap + i + thickness));
					}
				}
			}
			case 8 -> {
				circle(boxes, size + gap, thickness);
				dot(boxes, thickness);
			}
			default -> arms(boxes, size, low, high, gap, true);
		}

		return boxes;
	}

	private static Box box(int x1, int y1, int x2, int y2) {
		return new Box(Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2));
	}

	private static void dot(List<Box> boxes, int size) {
		boxes.add(new Box(-(size / 2), -(size / 2), -(size / 2) + size, -(size / 2) + size));
	}

	private static void arms(List<Box> boxes, int size, int low, int high, int gap, boolean top) {
		if (gap == 0) {
			// Ohne Lücke ein durchgehender Strich, sonst liegen halbdurchsichtige Ränder übereinander.
			boxes.add(new Box(low - size, low, high + size, high));
			boxes.add(new Box(low, top ? low - size : low, high, high + size));
			return;
		}

		boxes.add(new Box(low - gap - size, low, low - gap, high));
		boxes.add(new Box(high + gap, low, high + gap + size, high));
		boxes.add(new Box(low, high + gap, high, high + gap + size));

		if (top) {
			boxes.add(new Box(low, low - gap - size, high, low - gap));
		}
	}

	/** Zeile für Zeile die Abschnitte, die auf dem Ring liegen. */
	private static void circle(List<Box> boxes, int radius, int thickness) {
		double outer = radius + thickness / 2.0;
		double inner = Math.max(0, outer - thickness);
		int reach = (int) Math.ceil(outer);

		for (int y = -reach; y < reach; y++) {
			int start = Integer.MIN_VALUE;

			for (int x = -reach; x <= reach; x++) {
				double distance = Math.hypot(x + 0.5, y + 0.5);
				boolean inside = x < reach && distance <= outer && distance >= inner;

				if (inside && start == Integer.MIN_VALUE) {
					start = x;
				} else if (!inside && start != Integer.MIN_VALUE) {
					boxes.add(new Box(start, y, x, y + 1));
					start = Integer.MIN_VALUE;
				}
			}
		}
	}
}
