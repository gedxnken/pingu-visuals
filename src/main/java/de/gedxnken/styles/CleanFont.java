package de.gedxnken.styles;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import de.gedxnken.styles.mixin.BitmapGlyphAccessor;
import de.gedxnken.styles.mixin.MinecraftClientAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.BakedGlyph;
import net.minecraft.client.font.BakedGlyphImpl;
import net.minecraft.client.font.Glyph;
import net.minecraft.client.font.GlyphMetrics;
import net.minecraft.client.font.TextRenderLayerSet;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Glatte Schrift statt der Pixelschrift. Ausgetauscht wird erst beim Nachschlagen der Buchstaben, dadurch gilt sie auch
 * für die eigenen Schriften eines Servers. Deren Größe, Höhe und Farbe bleiben dabei erhalten, Bilder und Zeichen,
 * die keine Buchstaben sind, bleiben unberührt.
 */
public final class CleanFont {
	static final String MODULE = "font";
	/** Erst die pixeligen, dann die kantigen, die runden und zuletzt die Handschrift. */
	static final String[] FILES = {"silkscreen", "pixelify", "pressstart", "vt323", "jersey", "oxanium", "chakra", "rajdhani", "orbitron", "audiowide", "russo", "bebas", "bungee",
			"inter", "barlow", "jetbrains", "rubik", "lexend", "poppins", "nunito", "fredoka", "caveat"};
	static final String[] NAMES = {"Silkscreen", "Pixelify Sans", "Press Start 2P", "VT323", "Jersey 10", "Oxanium", "Chakra Petch", "Rajdhani", "Orbitron", "Audiowide", "Russo One",
			"Bebas Neue", "Bungee", "Inter", "Barlow", "JetBrains Mono", "Rubik", "Lexend", "Poppins", "Nunito", "Fredoka", "Caveat"};
	/** Pixelschriften und wie viele ihrer Pixel ein Großbuchstabe hoch ist. */
	private static final Map<String, Integer> GRIDS = Map.of("silkscreen", 5, "pressstart", 7, "jersey", 10);
	private static final String FALLBACK = "inter";
	static final String[] WIDTHS = {"Schön", "Wie Minecraft"};
	static final String[] SHADOWS = {"Aus", "Fein", "Minecraft"};
	static final Path FOLDER = StyleConfig.DIR.resolve("fonts");

	/** Höhe eines Großbuchstabens der Minecraft-Schrift und der Leerraum hinter jedem Zeichen. */
	private static final double CAP = 7;
	private static final double SPACE = 1;
	private static final int PADDING = 2;
	/** Kleine Großbuchstaben, die viele Server statt normaler Schrift nehmen, und was dafür gezeichnet wird. */
	static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱѕᴛᴜᴠᴡʏᴢ";
	static final String CAPITALS = "ABCDEFGHIJKLMNOPQRSSTUVWYZ";
	private static final double SMALL = 0.76;
	private static final String EXTRA = "–—‘’‚“”„…‹›€™ẞ";
	private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
	private static final Identifier TEXTURE = Identifier.of("gedxnkenstyles", "font_atlas");
	private static final int SETTLE_TICKS = 4;

	/** Wo die Buchstaben einer Schrift sitzen: Grundlinie und Großbuchstabenhöhe in Pixeln, dazu ihre eigene Farbe. */
	public record Look(double baseline, double cap, int argb, boolean normal) {
	}

	/** Eine geladene Schrift, height ist die Höhe von "H" bei Größe 1. */
	record Face(Font font, double height, int grid) {
		Shape outline(String text, double pixels) {
			return font.deriveFont((float) (pixels / height)).createGlyphVector(CONTEXT, text).getOutline();
		}

		double advance(String text, double pixels) {
			return font.deriveFont((float) (pixels / height)).createGlyphVector(CONTEXT, text).getLogicalBounds().getWidth();
		}
	}

	/** Platz im gemeinsamen Bild und die Lage zur Grundlinie bei normaler Größe. */
	private record Slot(int u, int v, int width, int height, double x, double y) {
	}

	private static final class Atlas extends NativeImageBackedTexture {
		final int size;
		final Map<String, Slot> slots = new HashMap<>();
		int x;
		int y;
		int row;

		Atlas(int size) {
			super(() -> "Pingu Schrift", new NativeImage(size, size, true));
			this.size = size;
			sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
		}
	}

	private static final Map<String, Face> FACES = new ConcurrentHashMap<>();

	private static Face face;
	private static Atlas atlas;
	private static TextRenderLayerSet layers;
	/** Bildpunkte je Minecraft-Pixel auf dem Bildschirm und in unserem Bild. */
	private static int screen = 2;
	private static double detail = 4;
	private static String applied = "";
	private static String wanted = "";
	private static int waited;
	private static boolean broken;

	private CleanFont() {
	}

	static List<String> own() {
		try (var files = Files.list(FOLDER)) {
			return files.map(file -> file.getFileName().toString()).filter(name -> name.toLowerCase(Locale.ROOT).matches(".*\\.(ttf|otf)")).sorted().toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	/** Eingebaute Schrift oder Datei aus dem Ordner. */
	static Face face(String name) {
		return FACES.computeIfAbsent(name, key -> {
			boolean builtIn = List.of(FILES).contains(key);

			try (InputStream in = builtIn ? CleanFont.class.getResourceAsStream("/assets/gedxnkenstyles/fonts/" + key + ".ttf")
					: Files.newInputStream(FOLDER.resolve(key))) {
				Font font = Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(100f);
				double height = font.createGlyphVector(CONTEXT, "H").getOutline().getBounds2D().getHeight();

				if (height < 1) {
					throw new IOException("Schrift ohne Buchstaben");
				}

				return new Face(font, height / 100, GRIDS.getOrDefault(key, 0));
			} catch (IOException | FontFormatException | RuntimeException e) {
				GedxnkenStyles.LOGGER.warn("Schrift " + key + " nicht geladen", e);

				if (key.equals(FALLBACK)) {
					throw new IllegalStateException(e);
				}

				return face0();
			}
		});
	}

	/** Ohne den Zwischenspeicher, weil der gerade beschäftigt ist. */
	private static Face face0() {
		try (InputStream in = CleanFont.class.getResourceAsStream("/assets/gedxnkenstyles/fonts/" + FALLBACK + ".ttf")) {
			Font font = Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(100f);
			return new Face(font, font.createGlyphVector(CONTEXT, "H").getOutline().getBounds2D().getHeight() / 100, 0);
		} catch (IOException | FontFormatException e) {
			throw new IllegalStateException(e);
		}
	}

	private static boolean active() {
		StyleConfig config = StyleConfig.get();
		return config.enabled && config.cleanFont && !broken;
	}

	/** Baut die Schrift neu, sobald sich etwas geändert hat und der Regler kurz stillsteht. */
	static void tick(MinecraftClient client) {
		StyleConfig config = StyleConfig.get();
		int scale = Math.max(1, client.getWindow().getScaleFactor());
		String now = active() ? config.fontFile + "/" + config.fontWidth + "/" + config.fontShadow + "/" + config.tune("font.size") + "/" + scale : "";

		if (!now.equals(wanted)) {
			wanted = now;
			waited = 0;
		}

		if (wanted.equals(applied) || ++waited < SETTLE_TICKS) {
			return;
		}

		applied = wanted;
		screen = scale;
		atlas = null;
		// Leert alle Zeichensätze, danach fragt das Spiel jeden Buchstaben neu ab.
		((MinecraftClientAccessor) client).gedxnken$fontOptionsChanged();
	}

	/** Vermisst das "A" einer Schrift. Null heißt: Hier stehen keine normalen Buchstaben, also Finger weg. */
	public static Look look(List<net.minecraft.client.font.Font> fonts, boolean normal) {
		double[] big = ink(fonts, 'A');
		double[] high = ink(fonts, 'H');
		double[] thin = ink(fonts, 'i');
		double[] small = ink(fonts, 'n');

		if (big == null || high == null || thin == null || small == null) {
			return null;
		}

		double cap = big[1] - big[0];
		// Gleiche Grundlinie, gleich hohe Großbuchstaben, schmales i: Das ist Schrift und kein Satz Symbole.
		boolean text = Math.abs(big[1] - high[1]) < cap * 0.2 && Math.abs(big[0] - high[0]) < cap * 0.2 && Math.abs(big[1] - small[1]) < cap * 0.2
				&& thin[2] < big[2] * 0.75 && small[1] - small[0] < cap * 0.95 && cap >= 2 && cap <= 60 && big[2] > cap * 0.4 && big[2] < cap * 1.3;
		return text ? new Look(big[1], cap, (int) (long) big[3], normal) : null;
	}

	/** Oberkante, Unterkante und Breite der gefärbten Fläche in Minecraft-Pixeln, dazu die Farbe. */
	private static double[] ink(List<net.minecraft.client.font.Font> fonts, int codePoint) {
		for (net.minecraft.client.font.Font font : fonts) {
			Glyph glyph = font.getGlyph(codePoint);

			if (glyph == null) {
				continue;
			}

			if (!(glyph instanceof BitmapGlyphAccessor bitmap)) {
				return null;
			}

			NativeImage image = bitmap.gedxnken$image();
			int first = -1;
			int last = -1;
			int left = Integer.MAX_VALUE;
			int right = -1;
			long[] sum = new long[3];
			int count = 0;
			int alpha = 0;

			for (int y = 0; y < bitmap.gedxnken$height(); y++) {
				for (int x = 0; x < bitmap.gedxnken$width(); x++) {
					int color = image.getColorArgb(bitmap.gedxnken$x() + x, bitmap.gedxnken$y() + y);

					if (color >>> 24 < 20) {
						continue;
					}

					first = first < 0 ? y : first;
					last = y;
					left = Math.min(left, x);
					right = Math.max(right, x);
					alpha = Math.max(alpha, color >>> 24);
					sum[0] += color >> 16 & 255;
					sum[1] += color >> 8 & 255;
					sum[2] += color & 255;
					count++;
				}
			}

			if (count == 0) {
				return null;
			}

			double scale = bitmap.gedxnken$scaleFactor();
			double top = CAP - bitmap.gedxnken$ascent();
			int argb = alpha << 24 | (int) (sum[0] / count) << 16 | (int) (sum[1] / count) << 8 | (int) (sum[2] / count);
			return new double[] {top + first * scale, top + (last + 1) * scale, (right + 1 - left) * scale, argb};
		}

		return null;
	}

	/** Der Buchstabe in unserer Schrift oder original, wenn wir keinen dafür haben. */
	public static Glyph replace(Glyph original, int codePoint, Look look) {
		if (original == null || look == null || !active() || applied.isEmpty() || !covers(codePoint)) {
			return original;
		}

		try {
			if (face == null || atlas == null) {
				start();
			}

			String text = text(codePoint);
			return face.font.canDisplay(text.codePointAt(0)) ? new Clean(original, codePoint, look) : original;
		} catch (RuntimeException | LinkageError e) {
			fail(e);
			return original;
		}
	}

	private static void fail(Throwable e) {
		broken = true;
		GedxnkenStyles.LOGGER.warn("Eigene Schrift abgeschaltet", e);
	}

	private static void start() {
		face = face(StyleConfig.get().fontFile);
		detail = Math.max(4, Math.min(10, screen * 2));

		if (face.grid > 0) {
			// Jeder Schriftpixel bekommt genau gleich viele Bildpunkte, sonst würden die Kanten matschig.
			detail = Math.max(2, Math.round(CAP * detail / face.grid)) * face.grid / CAP;
		}

		atlas = new Atlas(detail > 6 ? 2048 : 1024);
		MinecraftClient.getInstance().getTextureManager().registerTexture(TEXTURE, atlas);
		layers = TextRenderLayerSet.of(TEXTURE);
	}

	/** Buchstaben, Ziffern und Satzzeichen, aber keine Symbole. */
	public static boolean covers(int c) {
		return c > 32 && c < 127 || c >= 0xC0 && c < 0x180 && c != 0xD7 && c != 0xF7 || c == 0xA1 || c == 0xAB || c == 0xBB || c == 0xBF || c == 0xDF
				|| c < 0x10000 && (EXTRA.indexOf(c) >= 0 || SMALL_CAPS.indexOf(c) >= 0);
	}

	private static double shrink(int codePoint) {
		return SMALL_CAPS.indexOf(codePoint) >= 0 ? SMALL : 1;
	}

	private static String text(int codePoint) {
		int small = SMALL_CAPS.indexOf(codePoint);
		return small >= 0 ? CAPITALS.substring(small, small + 1) : Character.toString(codePoint);
	}

	private static double snap(double value) {
		return Math.max(1, Math.round(value * screen)) / (double) screen;
	}

	/** Pixelschriften nur in Größen, bei denen jeder ihrer Pixel ganze Bildschirmpixel füllt. */
	private static double crisp(double scale) {
		if (face.grid == 0) {
			return scale;
		}

		double target = CAP * scale * screen / face.grid;
		double whole = Math.max(1, Math.round(target));
		return Math.abs(whole / target - 1) < 0.25 ? whole * face.grid / (CAP * screen) : scale;
	}

	private static final class Clean implements Glyph, GlyphMetrics {
		private final Glyph original;
		private final Look look;
		private final String text;
		private final double shrink;
		/** Wie viel größer als die normale Schrift. */
		private final double scale;
		private final boolean exact;
		private final float advance;

		Clean(Glyph original, int codePoint, Look look) {
			StyleConfig config = StyleConfig.get();
			this.original = original;
			this.look = look;
			text = text(codePoint);
			shrink = shrink(codePoint);
			// Server rechnen in ihren eigenen Schriften mit festen Breiten, dort muss jeder Buchstabe gleich breit bleiben.
			exact = !look.normal || config.fontWidth == 1;
			scale = crisp(look.cap / CAP * config.tune("font.size"));
			advance = exact ? original.getMetrics().getAdvance(false) : (float) snap(face.advance(text, CAP * shrink) * scale);
		}

		@Override
		public GlyphMetrics getMetrics() {
			return this;
		}

		@Override
		public float getAdvance() {
			return advance;
		}

		@Override
		public float getAdvance(boolean bold) {
			return !bold ? advance : exact ? original.getMetrics().getAdvance(true) : advance + getBoldOffset();
		}

		@Override
		public float getBoldOffset() {
			return (float) snap(0.5 * scale);
		}

		@Override
		public float getShadowOffset() {
			int shadow = StyleConfig.get().fontShadow;
			return shadow == 0 ? 0 : shadow == 2 ? original.getMetrics().getShadowOffset() : (float) snap(0.5);
		}

		@Override
		public BakedGlyph bake(AbstractGlyphBaker baker) {
			try {
				Slot slot = slot();

				if (slot != null) {
					float size = atlas.size;
					float minX = (float) (slot.x * scale);
					float minY = (float) (look.baseline + slot.y * scale);
					return new BakedGlyphImpl(this, layers, atlas.getGlTextureView(), slot.u / size, (slot.u + slot.width) / size, slot.v / size,
							(slot.v + slot.height) / size, minX, (float) (minX + slot.width * scale / detail), minY, (float) (minY + slot.height * scale / detail));
				}
			} catch (RuntimeException | LinkageError e) {
				fail(e);
			}

			return original.bake(baker);
		}

		private Slot slot() {
			// Bei fester Breite wird das Zeichen so weit gestaucht, dass es in seinen alten Platz passt.
			double space = exact ? advance / scale - SPACE * 0.8 : 0;
			String key = text + "/" + shrink + "/" + Math.round(space * 8) + "/" + look.argb;
			Slot known = atlas.slots.get(key);

			if (known == null) {
				known = paint(space);

				if (known != null) {
					atlas.slots.put(key, known);
				}
			}

			return known;
		}

		private Slot paint(double space) {
			Shape shape = placed(face, text, shrink, space, detail);
			Rectangle2D box = shape.getBounds2D();

			if (box.isEmpty()) {
				return null;
			}

			int left = (int) Math.floor(box.getMinX()) - PADDING;
			int top = (int) Math.floor(box.getMinY()) - PADDING;
			int width = (int) Math.ceil(box.getMaxX()) + PADDING - left;
			int height = (int) Math.ceil(box.getMaxY()) + PADDING - top;

			if (atlas.x + width > atlas.size) {
				atlas.x = 0;
				atlas.y += atlas.row;
				atlas.row = 0;
			}

			if (width > atlas.size || atlas.y + height > atlas.size) {
				return null;
			}

			BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = image.createGraphics();
			smooth(g);
			g.translate(-left, -top);
			g.setColor(Color.WHITE);
			g.fill(shape);
			g.dispose();

			try (NativeImage pixels = new NativeImage(width, height, false)) {
				for (int y = 0; y < height; y++) {
					for (int x = 0; x < width; x++) {
						int alpha = (image.getRGB(x, y) >>> 24) * (look.argb >>> 24) / 255;
						pixels.setColorArgb(x, y, alpha << 24 | look.argb & 0xFFFFFF);
					}
				}

				RenderSystem.getDevice().createCommandEncoder().writeToTexture(atlas.getGlTexture(), pixels, 0, 0, atlas.x, atlas.y, width, height, 0, 0);
			}

			Slot slot = new Slot(atlas.x, atlas.y, width, height, (double) left / detail, (double) top / detail);
			atlas.x += width;
			atlas.row = Math.max(atlas.row, height);
			return slot;
		}
	}

	/** Umriss mit der Grundlinie bei 0, in Bildpunkten. space ist die feste Breite oder 0. */
	private static Shape placed(Face face, String text, double shrink, double space, double detail) {
		Shape shape = face.outline(text, CAP * shrink * detail);

		if (space > 0) {
			Rectangle2D box = shape.getBounds2D();
			double wide = space * detail;
			double squeeze = Math.min(1, wide / Math.max(1, box.getWidth()));
			AffineTransform move = AffineTransform.getTranslateInstance((wide - box.getWidth() * squeeze) / 2, 0);
			move.scale(squeeze, 1);
			move.translate(-box.getMinX(), 0);
			return move.createTransformedShape(shape);
		}

		return shape;
	}

	private static void smooth(Graphics2D g) {
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
	}

	/** Probetext für die Auswahl im Menü. */
	static BufferedImage sample(String name, int width, int height) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		smooth(g);
		Face shown = face(name);
		double size = StyleConfig.get().tune("font.size");
		List<String> lines = List.of("Pingu Visuals", "HugoSMP 1.234", "abc äöü ß !?");
		int[] colors = {0xFFFFFFFF, 0xFFFFD35A, 0xFFB9C0CC};
		double cap = Math.min(height / 9.0, width / 14.0) * size;

		for (int i = 0; i < lines.size(); i++) {
			double scale = i == 0 ? 1.25 : 1;
			Shape shape = shown.outline(lines.get(i), cap * scale);
			double room = width * 0.88 / shape.getBounds2D().getWidth();
			shape = room < 1 ? shown.outline(lines.get(i), cap * scale * room) : shape;
			Rectangle2D box = shape.getBounds2D();
			g.setTransform(AffineTransform.getTranslateInstance((width - box.getWidth()) / 2 - box.getMinX(), height * (0.34 + 0.23 * i)));
			g.setColor(new Color(colors[i], true));
			g.fill(shape);
		}

		g.dispose();
		return image;
	}

	public static boolean isOurs(Object textureView) {
		return atlas != null && textureView != null && atlas.getGlTextureView() == textureView;
	}
}
