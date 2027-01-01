package de.gedxnken.styles;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

/** Zeichnet Songzeilen in der Spielschrift; Zeichen, die dort fehlen, in einer glatten Schrift. */
final class LyricsImage {
	static final int WIDTH = 2048;
	static final int HEIGHT = 512;
	private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
	private static final int MARGIN = 60;

	private LyricsImage() {
	}

	/** font ist die Schrift aus dem Spiel oder null, wenn sie nicht geladen werden konnte. */
	static BufferedImage render(String line, String next, int rgb, PixelFont font) {
		BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		String current = PixelFont.clean(line);
		String upcoming = PixelFont.clean(next);

		if (font != null && font.supports(current) && font.supports(upcoming)) {
			pixelText(g, current, upcoming, rgb, font);
		} else {
			// Zum Beispiel Japanisch oder Koreanisch: das fehlt in den Bilddateien der Spielschrift.
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			smoothText(g, current, upcoming, rgb);
		}

		g.dispose();
		return image;
	}

	private static void pixelText(Graphics2D g, String line, String next, int rgb, PixelFont font) {
		int space = WIDTH - 2 * MARGIN;
		// Unter 9 Bildpunkten pro Schriftpixel wird umgebrochen.
		List<String> rows = font.width(line) * 9 > space ? split(line) : List.of(line);
		int widest = Math.max(1, rows.stream().mapToInt(font::width).max().orElse(1));
		int pixel = Math.max(3, Math.min(rows.size() > 1 ? 12 : 14, space / widest));
		int y = rows.size() > 1 ? 130 : 200;
		Color shadow = new Color((rgb >> 16 & 255) / 3, (rgb >> 8 & 255) / 3, (rgb & 255) / 3);

		for (String row : rows) {
			font.draw(g, row, (WIDTH - font.width(row) * pixel) / 2, y, pixel, Color.WHITE, shadow);
			y += 12 * pixel;
		}

		if (!next.isBlank()) {
			int small = Math.max(3, Math.min(7, space / Math.max(1, font.width(next))));
			font.draw(g, next, (WIDTH - font.width(next) * small) / 2, 440, small, new Color(0xA8A8A8),
					new Color(0x2A2A2A));
		}
	}

	private static void smoothText(Graphics2D g, String line, String next, int rgb) {
		List<String> rows = wrap(line, 120);
		int size = rows.size() > 1 ? 105 : 120;
		int y = rows.size() > 1 ? 130 : 210;

		for (String row : rows) {
			neon(g, row, size, y, rgb, 1);
			y += 130;
		}

		if (!next.isBlank()) {
			neon(g, next, 64, 440, rgb, 0.45);
		}
	}

	static List<String> wrap(String line, int size) {
		if (line.isBlank()) {
			return List.of();
		}

		return bounds(line, size).getWidth() > WIDTH - 2 * MARGIN ? split(line) : List.of(line);
	}

	/** Teilt am Leerzeichen, das der Mitte am nächsten liegt. */
	private static List<String> split(String line) {
		int middle = line.length() / 2;
		int split = -1;

		for (int i = 0; i < line.length(); i++) {
			if (line.charAt(i) == ' ' && Math.abs(i - middle) < Math.abs(split - middle)) {
				split = i;
			}
		}

		return split > 0 ? List.of(line.substring(0, split).trim(), line.substring(split).trim()) : List.of(line);
	}

	private static Rectangle2D bounds(String text, int size) {
		return outline(text, size).getBounds2D();
	}

	private static Shape outline(String text, int size) {
		// "SansSerif" sucht sich fehlende Zeichen (z. B. japanische) in anderen Schriften.
		return new TextLayout(text, new Font(Font.SANS_SERIF, Font.BOLD, size), CONTEXT).getOutline(null);
	}

	private static void neon(Graphics2D g, String text, int size, int y, int rgb, double alpha) {
		Shape shape = outline(text, size);
		Rectangle2D bounds = shape.getBounds2D();
		double scale = Math.min(1, (WIDTH - 2 * MARGIN) / Math.max(1, bounds.getWidth()));
		AffineTransform transform = AffineTransform.getTranslateInstance(
				WIDTH / 2.0 - bounds.getCenterX() * scale, y);
		transform.scale(scale, scale);
		shape = transform.createTransformedShape(shape);

		for (int width = 26; width >= 6; width -= 4) {
			g.setColor(new Color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (alpha * 16)));
			g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.draw(shape);
		}

		g.setColor(new Color(255, 255, 255, (int) (alpha * 255)));
		g.fill(shape);
	}
}
