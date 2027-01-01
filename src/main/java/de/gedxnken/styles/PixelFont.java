package de.gedxnken.styles;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

/**
 * Die Schrift aus dem Spiel, zum Zeichnen in eigene Bilder. Liest die Schriftdateien, die gerade
 * aktiv sind, also auch die aus einem Resource Pack.
 */
final class PixelFont {
	private static final String DEFINITION = "font/include/default.json";
	private static final int SPACE = 4;

	/** Öffnet eine Datei aus dem Ordner assets/minecraft. */
	interface Source {
		InputStream open(String path) throws IOException;
	}

	/** Ausschnitt im Schriftbild. scale rechnet hochauflösende Schriften auf Schriftpixel um. */
	private record Glyph(BufferedImage sheet, int x, int y, int width, int height, double scale, int ascent) {
		int advance() {
			return (int) (0.5 + width * scale) + 1;
		}
	}

	private final Map<Integer, Glyph> glyphs = new HashMap<>();

	static PixelFont load() throws IOException {
		return new PixelFont(path -> MinecraftClient.getInstance().getResourceManager()
				.getResource(Identifier.of("minecraft", path))
				.orElseThrow(() -> new IOException("Schriftdatei fehlt: " + path)).getInputStream());
	}

	PixelFont(Source source) throws IOException {
		JsonObject root;

		try (InputStream stream = source.open(DEFINITION)) {
			root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
		}

		for (JsonElement element : root.getAsJsonArray("providers")) {
			JsonObject provider = element.getAsJsonObject();

			if (provider.get("type").getAsString().equals("bitmap")) {
				addSheet(source, provider);
			}
		}
	}

	private void addSheet(Source source, JsonObject provider) throws IOException {
		String file = provider.get("file").getAsString();
		BufferedImage sheet;

		try (InputStream stream = source.open("textures/" + file.substring(file.indexOf(':') + 1))) {
			sheet = read(stream.readAllBytes());
		}

		JsonArray rows = provider.getAsJsonArray("chars");
		int height = provider.has("height") ? provider.get("height").getAsInt() : 8;
		int ascent = provider.get("ascent").getAsInt();
		int cellHeight = sheet.getHeight() / rows.size();

		for (int row = 0; row < rows.size(); row++) {
			int[] chars = rows.get(row).getAsString().codePoints().toArray();
			int cellWidth = sheet.getWidth() / chars.length;

			for (int column = 0; column < chars.length; column++) {
				if (chars[column] != 0 && chars[column] != ' ') {
					int x = column * cellWidth;
					int y = row * cellHeight;
					// Wie im Spiel gilt der erste Eintrag für ein Zeichen.
					glyphs.putIfAbsent(chars[column], new Glyph(sheet, x, y,
							usedWidth(sheet, x, y, cellWidth, cellHeight), cellHeight, (double) height / cellHeight, ascent));
				}
			}
		}
	}

	/** Manche Server liefern Bilder mit falscher Prüfsumme. Java lehnt die ab, das Spiel selbst kann sie lesen. */
	private static BufferedImage read(byte[] png) throws IOException {
		try {
			BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));

			if (image != null) {
				return image;
			}
		} catch (IOException | RuntimeException e) {
			// Weiter mit dem Leser des Spiels.
		}

		try (NativeImage image = NativeImage.read(new ByteArrayInputStream(png))) {
			BufferedImage copy = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);

			for (int y = 0; y < image.getHeight(); y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					copy.setRGB(x, y, image.getColorArgb(x, y));
				}
			}

			return copy;
		}
	}

	private static int usedWidth(BufferedImage sheet, int x, int y, int width, int height) {
		for (int column = width - 1; column >= 0; column--) {
			for (int row = 0; row < height; row++) {
				if (sheet.getRGB(x + column, y + row) >>> 24 != 0) {
					return column + 1;
				}
			}
		}

		return 0;
	}

	/** Setzt zerlegte Umlaute zusammen und vereinheitlicht Leerzeichen und Anführungszeichen. */
	static String clean(String text) {
		return Normalizer.normalize(text, Normalizer.Form.NFC).replaceAll("\\s", " ").replace('\u2019', '\'')
				.replace('\u2018', '\'');
	}

	boolean supports(String text) {
		return text.codePoints().allMatch(c -> c == ' ' || glyphs.containsKey(c));
	}

	/** Breite in Schriftpixeln. */
	int width(String text) {
		return text.codePoints().map(c -> c == ' ' ? SPACE : glyphs.containsKey(c) ? glyphs.get(c).advance() : 0).sum();
	}

	/** Zeichnet mit dem versetzten Schatten, den Text im Spiel hat. baseline ist die Grundlinie. */
	void draw(Graphics2D g, String text, int x, int baseline, int pixel, Color color, Color shadow) {
		draw(g, text, x + pixel, baseline + pixel, pixel, shadow);
		draw(g, text, x, baseline, pixel, color);
	}

	private void draw(Graphics2D g, String text, int x, int baseline, int pixel, Color color) {
		g.setColor(color);

		for (int c : text.codePoints().toArray()) {
			Glyph glyph = glyphs.get(c);

			if (glyph == null) {
				x += c == ' ' ? SPACE * pixel : 0;
				continue;
			}

			double size = pixel * glyph.scale;

			for (int row = 0; row < glyph.height; row++) {
				for (int column = 0; column < glyph.width; column++) {
					if (glyph.sheet.getRGB(glyph.x + column, glyph.y + row) >>> 24 > 127) {
						int left = (int) Math.round(x + column * size);
						int top = (int) Math.round(baseline - glyph.ascent * pixel + row * size);
						g.fillRect(left, top, (int) Math.round(x + (column + 1) * size) - left,
								(int) Math.round(baseline - glyph.ascent * pixel + (row + 1) * size) - top);
					}
				}
			}

			x += glyph.advance() * pixel;
		}
	}
}
