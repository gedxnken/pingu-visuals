package de.gedxnken.styles;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;

/**
 * Der eigene Name mit Farbverlauf und Bewegung. Gesucht wird er erst beim Zeichnen, darum klappt es auch mit den
 * Namen, die ein Server selbst zusammenbaut. Rang und Clan daneben bleiben, wie sie sind.
 */
public final class Names {
	static final String MODULE = "name";
	static final String[] PALETTES = {"Eigene Farbe", "Regenbogen", "Neon", "Feuer", "Eis", "Gold", "Galaxie", "Sakura", "Gift", "Silber"};
	static final String[] EFFECTS = {"Fließen", "Glanz", "Puls", "Glitch"};
	static final String[] MOVES = {"Keine", "Welle", "Hüpfen", "Zittern"};
	/** Je Palette die Farben, durch die der Verlauf im Kreis läuft. Die ersten beiden werden gerechnet. */
	private static final int[][] COLORS = {{}, {}, {0xFF2FD0, 0x7A3CFF, 0x21E6FF}, {0xFF2A12, 0xFF8A1E, 0xFFE25A, 0xFF8A1E}, {0xEAFBFF, 0x7FDBFF, 0x3C8CFF, 0x7FDBFF},
			{0xFFF3B0, 0xFFC933, 0xD98A12, 0xFFC933}, {0x6A5BFF, 0xC04DFF, 0xFF6FB5, 0x4FA3FF}, {0xFFE3EF, 0xFF9CC6, 0xFF6BA6, 0xFF9CC6}, {0xC8FF3D, 0x3DFF6E, 0x12B886, 0x3DFF6E},
			{0xFFFFFF, 0xB4BDC9, 0x79838F, 0xB4BDC9}};
	/** Kennzeichen im Stil, danach zwei Zeichen: Platz im Namen und Länge. */
	private static final String MARK = "pingu:name:";
	private static final char FIRST = '0';
	/** In der Welt ist die Schrift klein, da braucht es mehr Bewegung, damit man sie sieht. */
	private static final float WORLD = 1.7f;
	private static final String GLITCH = "#%&$@?!*";

	/** Das Spiel zeichnet gerade etwas auf dem Bildschirm und nicht in der Welt. */
	public static boolean gui;

	/** Ein Buchstabe in diesem Moment. lift geht nach oben, in Pixeln der Minecraft-Schrift. */
	record Letter(int rgb, float lift, boolean scrambled) {
	}

	private static final class Probe implements CharacterVisitor {
		int first;
		int second;
		int before;
		boolean hit;

		@Override
		public boolean accept(int index, Style style, int code) {
			int letter = plain(code);
			hit |= second < 0 ? letter == first : before == first && letter == second;
			before = letter;
			return !hit;
		}
	}

	private static final Probe PROBE = new Probe();
	private static final Map<String, List<Shape>> SHAPES = new HashMap<>();

	private Names() {
	}

	/** Kleinbuchstabe ohne Zierschrift, Server schreiben Namen gern als ɢᴇᴅxɴᴋᴇɴ. */
	static int plain(int code) {
		if (code >= 'A' && code <= 'Z') {
			return code + 32;
		}

		int small = code < 128 ? -1 : CleanFont.SMALL_CAPS.indexOf(code);
		return small < 0 ? code : CleanFont.CAPITALS.charAt(small) + 32;
	}

	private static double now() {
		return System.nanoTime() / 1e9;
	}

	/** Beim Zeichnen jedes Textes: Ohne den eigenen Namen kommt er unverändert zurück. */
	public static OrderedText paint(OrderedText text) {
		StyleConfig config = StyleConfig.get();

		if (!config.enabled || !config.name || text == null || !(gui ? config.nameGui : config.nameWorld)) {
			return text;
		}

		MinecraftClient client = MinecraftClient.getInstance();
		String name = client.getSession() == null ? null : client.getSession().getUsername();
		return name == null || name.isEmpty() ? text : paint(text, name, now());
	}

	static OrderedText paint(OrderedText text, String username, double time) {
		String name = username.toLowerCase(Locale.ROOT);
		// Fast jeder Text fällt hier schon raus: Es fehlen die ersten beiden Buchstaben hintereinander.
		PROBE.first = plain(name.charAt(0));
		PROBE.second = name.length() > 1 ? plain(name.charAt(1)) : -1;
		PROBE.before = -1;
		PROBE.hit = false;
		text.accept(PROBE);

		if (!PROBE.hit) {
			return text;
		}

		StringBuilder line = new StringBuilder(48);
		text.accept((index, style, code) -> {
			line.append(code < 0xFFFF ? (char) plain(code) : '\uFFFF');
			return true;
		});
		int first = find(line, name, 0);

		if (first < 0) {
			return text;
		}

		int length = name.length();
		// Für jede Stelle im Text der Platz im Namen oder -1.
		int[] letters = new int[line.length()];
		Arrays.fill(letters, -1);

		for (int at = first; at >= 0; at = find(line, name, at + length)) {
			for (int i = 0; i < length; i++) {
				letters[at + i] = i;
			}
		}

		String[] marks = new String[length];

		for (int i = 0; i < length; i++) {
			marks[i] = MARK + (char) (FIRST + i) + (char) (FIRST + length);
		}

		return visitor -> {
			int[] place = {0};
			return text.accept((index, style, code) -> {
				int at = place[0]++;
				int letter = at < letters.length ? letters[at] : -1;
				return letter < 0 ? visitor.accept(index, style, code) : draw(visitor, index, style, code, letter(letter, length, time), marks[letter]);
			});
		};
	}

	private static boolean draw(CharacterVisitor visitor, int index, Style style, int code, Letter letter, String mark) {
		Style painted = style.withColor(letter.rgb).withInsertion(mark);
		return visitor.accept(index, letter.scrambled ? painted.withObfuscated(true) : painted, code);
	}

	/**
	 * Wie weit dieser Buchstabe gerade nach oben rutscht. Der Platz im Namen steckt im Stil und nicht im Text, so
	 * übersteht er auch, wenn eine andere Mod das Namensschild umbaut oder zwischenspeichert.
	 */
	public static float lift(Style style) {
		String mark = style.getInsertion();

		if (mark == null || !mark.startsWith(MARK)) {
			return 0;
		}

		int place = mark.charAt(MARK.length()) - FIRST;
		int count = mark.charAt(MARK.length() + 1) - FIRST;
		return letter(place, count, now()).lift * (gui ? 1 : WORLD);
	}

	/** Nur als ganzes Wort, sonst würde auch ein Teil von längeren Namen bunt. */
	static int find(CharSequence line, String name, int from) {
		String text = line.toString();

		for (int at = text.indexOf(name, from); at >= 0; at = text.indexOf(name, at + 1)) {
			int end = at + name.length();

			if ((at == 0 || !part(text.charAt(at - 1))) && (end == text.length() || !part(text.charAt(end)))) {
				return at;
			}
		}

		return -1;
	}

	private static boolean part(char c) {
		return c == '_' || c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
	}

	static Letter letter(int index, int count, double time) {
		return letter(index, count, time, StyleConfig.get().namePalette);
	}

	static Letter letter(int index, int count, double time, int palette) {
		StyleConfig config = StyleConfig.get();
		double t = time * config.tune(MODULE + ".speed");
		double place = index / (double) Math.max(8, count);
		int rgb = color(palette, place - t * 0.35);
		boolean scrambled = false;

		switch (config.nameEffect) {
			case 1 -> {
				// Ruhige Farben, darüber läuft alle zwei Sekunden ein heller Streifen.
				double shine = 1 - Math.abs(cycle(t * 0.5) * 2.2 - 0.6 - index / (double) Math.max(1, count - 1)) * 4;
				rgb = mix(color(palette, place * 0.6), 0xFFFFFF, Math.max(0, shine));
			}
			case 2 -> rgb = mix(0x101018, color(palette, t * 0.15), 0.62 + 0.38 * Math.sin(t * 4));
			case 3 -> {
				double beat = noise(index * 31 + (long) Math.floor(t * 12) * 7919);
				// Kurze Störungen, dazwischen bleibt der Name lesbar.
				boolean burst = cycle(t * 0.4) < 0.22;
				scrambled = burst && beat < 0.35;
				rgb = burst && beat > 0.75 ? 0xFFFFFF : rgb;
			}
			default -> {
			}
		}

		double height = 1.3 * config.tune(MODULE + ".size");
		double lift = switch (config.nameMove) {
			case 1 -> Math.sin(t * 5 - index * 0.8) * height * 0.8;
			case 2 -> Math.max(0, Math.sin(t * 5 - index * 0.55)) * height * 1.6;
			case 3 -> (noise(index * 131 + (long) Math.floor(t * 18) * 104729) - 0.5) * height;
			default -> 0;
		};
		return new Letter(rgb, (float) lift, scrambled);
	}

	private static int color(int palette, double at) {
		if (palette == 1) {
			return StyleConfig.hsv(cycle(at));
		}

		int[] colors = COLORS[palette];

		if (palette == 0) {
			// Aus einer Farbe werden drei: heller, normal und zur Nachbarfarbe gedreht.
			int own = StyleConfig.get().rgb(MODULE, at);
			float[] hsb = Color.RGBtoHSB(own >> 16 & 255, own >> 8 & 255, own & 255, null);
			int turned = Color.HSBtoRGB(hsb[0] + 0.1f, hsb[1], Math.max(0.55f, hsb[2] * 0.85f)) & 0xFFFFFF;
			colors = new int[] {own, mix(own, 0xFFFFFF, 0.6), own, turned};
		}

		double spot = cycle(at) * colors.length;
		int index = (int) spot % colors.length;
		return mix(colors[index], colors[(index + 1) % colors.length], spot - Math.floor(spot));
	}

	private static double cycle(double value) {
		return value - Math.floor(value);
	}

	private static double noise(long seed) {
		long mixed = (seed ^ seed >>> 13) * 0x9E3779B97F4A7C15L;
		return ((mixed ^ mixed >>> 31) >>> 40 & 1023) / 1024.0;
	}

	static int mix(int from, int to, double amount) {
		double part = Math.max(0, Math.min(1, amount));
		int result = 0;

		for (int shift = 16; shift >= 0; shift -= 8) {
			result |= (int) Math.round((from >> shift & 255) * (1 - part) + (to >> shift & 255) * part) << shift;
		}

		return result;
	}

	/** Über dem eigenen Kopf zeigt das Spiel sonst nichts, auch nicht mit F5. */
	public static boolean showOwn(Entity entity) {
		StyleConfig config = StyleConfig.get();
		MinecraftClient client = MinecraftClient.getInstance();
		return config.enabled && (config.name && config.nameOwn || config.heads && config.headsOwn) && entity == client.player && client.currentScreen == null && !client.options.getPerspective().isFirstPerson()
				&& MinecraftClient.isHudEnabled() && !entity.isInvisible() && !entity.hasPassengers();
	}

	/** Der Schriftzug im Menü, Buchstabe für Buchstabe. */
	static void title(DrawContext context, String text) {
		MinecraftClient client = MinecraftClient.getInstance();
		double time = now();

		for (int i = 0; i < text.length(); i++) {
			Letter letter = letter(i, text.length(), time);
			context.getMatrices().pushMatrix();
			context.getMatrices().translate(client.textRenderer.getWidth(text.substring(0, i)), -letter.lift);
			context.drawTextWithShadow(client.textRenderer, text.substring(i, i + 1), 0, 0, 0xFF000000 | letter.rgb);
			context.getMatrices().popMatrix();
		}
	}

	/** Vorschau im Menü: das Namensschild vor dem Himmel. */
	static BufferedImage sample(int palette, int width, int height, double time) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		MinecraftClient client = MinecraftClient.getInstance();
		String name = client.getSession() == null ? "Pingu" : client.getSession().getUsername();
		double cap = Math.min(height / 4.0, width * 0.8 / name.length());
		List<Shape> shapes = SHAPES.computeIfAbsent(name + "/" + (int) (cap * 8), key -> shapes(name, cap));
		double total = shapes.get(shapes.size() - 1).getBounds2D().getMaxX();
		double x = (width - total) / 2;
		double y = height / 2.0 + cap / 2;
		double pixel = cap / 7;
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(new Color(0, 0, 0, 90));
		g.fillRect((int) (x - pixel * 3), (int) (y - cap - pixel * 3), (int) (total + pixel * 6), (int) (cap + pixel * 6));

		for (int i = 0; i < name.length(); i++) {
			Letter letter = letter(i, name.length(), time, palette);
			Shape shape = shapes.get(i);

			if (letter.scrambled) {
				String other = String.valueOf(GLITCH.charAt((int) (noise(i + (long) (time * 20)) * GLITCH.length())));
				double left = shape.getBounds2D().getX();
				shape = AffineTransform.getTranslateInstance(left, 0).createTransformedShape(shapes(other, cap).get(0));
			}

			g.setTransform(AffineTransform.getTranslateInstance(x + pixel, y - letter.lift * pixel + pixel));
			g.setColor(new Color(mix(0, letter.rgb, 0.25)));
			g.fill(shape);
			g.setTransform(AffineTransform.getTranslateInstance(x, y - letter.lift * pixel));
			g.setColor(new Color(letter.rgb));
			g.fill(shape);
		}

		g.dispose();
		return image;
	}

	private static List<Shape> shapes(String name, double cap) {
		CleanFont.Face face = CleanFont.face("pixelify");
		List<Shape> result = new ArrayList<>();
		double x = 0;

		for (int i = 0; i < name.length(); i++) {
			String letter = name.substring(i, i + 1);
			result.add(AffineTransform.getTranslateInstance(x, 0).createTransformedShape(face.outline(letter, cap)));
			x += face.advance(letter, cap);
		}

		return result;
	}
}
