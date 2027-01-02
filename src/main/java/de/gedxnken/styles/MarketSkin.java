package de.gedxnken.styles;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * Gibt der HugoSMP-Market-Mod das Aussehen des eigenen Menüs. Ihre Datei bleibt unverändert, nur Farben und Flächen
 * kommen von hier. Fehlt die Mod oder baut sie etwas um, bleibt einfach ihr eigenes Aussehen.
 */
public final class MarketSkin {
	/** Flächen, wie die Mod sie durchzählt. */
	private static final int PANEL = 0;
	private static final int BUTTON = 1;
	private static final int BUTTON_HOT = 2;
	private static final int DISC = 3;
	private static final int PETAL_HOT = 5;
	private static final int CENTER = 6;
	private static final int ROW_HOT = 8;
	private static final int MENU = 9;
	private static final int SELECTED = 10;
	private static final int WHITE = 0xFFFFFF;
	private static final int DARK = 0x14161D;

	private static String painted = "";
	private static volatile int bright = 0x5BC8FF;
	private static volatile int second = 0x7C6BFF;
	private static volatile int back = DARK;
	private static Method rect;
	private static boolean searched;

	private MarketSkin() {
	}

	public static boolean on() {
		return StyleConfig.get().marketSkin && StyleConfig.get().enabled;
	}

	public static boolean font() {
		return on() && StyleConfig.get().marketFont;
	}

	/** Für Schrift und Ränder. */
	public static int bright() {
		return bright;
	}

	/** Merkt sich die Farben. Die Mod rechnet ihre Bilder auch nebenher, da dürfen sie sich nicht mittendrin ändern. */
	private static void read() {
		// Bei wandernden Farben müsste die Mod jedes Bild ständig neu rechnen, da bleibt es bei einer festen.
		boolean moving = Theme.look().accent == Look.RAINBOW;
		bright = moving ? 0x5BC8FF : Theme.accent() & WHITE;
		second = moving ? 0x7C6BFF : Theme.second() & WHITE;
		// Die Schrift der Mod ist immer hell, ein heller Hintergrund geht also nicht.
		back = Theme.light() ? DARK : Theme.look().back & WHITE;
	}

	/** Für Flächen: so dunkel, dass weiße Schrift und Icons darauf lesbar sind. */
	public static int deep() {
		return deep(bright());
	}

	private static int deep(int rgb) {
		double light = ((rgb >> 16 & 255) * 0.2126 + (rgb >> 8 & 255) * 0.7152 + (rgb & 255) * 0.0722) / 255;
		return light > 0.5 ? Names.mix(rgb, 0, 1 - 0.5 / light) : rgb;
	}

	public static int top() {
		return 0xFF000000 | Names.mix(back, bright(), 0.13);
	}

	public static int bottom() {
		return 0xFF000000 | Names.mix(back, 0, 0.25);
	}

	public static int base() {
		return 0xFF000000 | back;
	}

	/** Flächen mit Schatten oder Schein brauchen rundherum Platz. */
	public static boolean wide(int kind) {
		return kind == PANEL || kind == MENU || glows(kind);
	}

	private static boolean glows(int kind) {
		return kind == BUTTON_HOT || kind == ROW_HOT || kind == SELECTED;
	}

	/** Ein Pixel einer Fläche: distance zum Rand (innen negativ), down von oben 0 bis unten 1. Läuft auch nebenher. */
	public static int glass(double distance, double down, int kind, int scale) {
		double cover = clamp(0.5 - distance);
		double outside = Math.max(0, distance);
		double soft = 2.6 * Math.max(1, scale);
		double halo = wide(kind) ? (glows(kind) ? 0.30 : 0.26) * Math.exp(-0.5 * outside * outside / (soft * soft)) : 0;
		int around = glows(kind) ? bright() : 0;

		if (cover <= 0) {
			return argb(halo, around);
		}

		boolean solid = kind == DISC || kind == PETAL_HOT || kind == SELECTED;
		boolean marked = kind == BUTTON_HOT || kind == ROW_HOT || kind == CENTER;
		int from;
		int to;
		double alpha;

		if (solid) {
			from = deep();
			to = deep(second);
			alpha = 1;
		} else if (kind == BUTTON_HOT || kind == ROW_HOT) {
			from = Names.mix(back, bright(), 0.36);
			to = Names.mix(back, bright(), 0.22);
			alpha = 0.92;
		} else if (kind == PANEL || kind == MENU || kind == CENTER) {
			from = Names.mix(back, bright(), 0.13);
			to = Names.mix(back, 0, 0.1);
			alpha = kind == MENU ? 0.94 : 0.84;
		} else {
			double step = kind == BUTTON ? 0.2 : 0.12;
			from = Names.mix(tinted(), WHITE, step);
			to = Names.mix(tinted(), WHITE, step * 0.7);
			alpha = 0.82;
		}

		int color = Names.mix(from, to, down);
		// Oben fällt etwas Licht auf das Glas.
		color = Names.mix(color, WHITE, 0.07 * Math.max(0, 1 - down / 0.5));
		double rim = clamp(Math.max(1, scale * 0.45) + 0.5 + distance);
		double shine = rim * (solid ? 0.34 : 0.40 - 0.28 * down);
		color = Names.mix(color, marked ? bright() : WHITE, marked ? rim * 0.85 : shine);
		alpha = alpha + (1 - alpha) * rim * 0.5;
		double shown = alpha * cover;
		return argb(shown + halo * (1 - cover), color);
	}

	private static double clamp(double value) {
		return Math.max(0, Math.min(1, value));
	}

	private static int argb(double alpha, int rgb) {
		int part = (int) Math.round(clamp(alpha) * 255);
		return part == 0 ? 0 : part << 24 | rgb & WHITE;
	}

	/** Die festen Grautöne der Mod bekommen den Ton des eigenen Hintergrunds. Alles andere bleibt. */
	public static int color(int color) {
		return switch (color) {
			case 0xFF26272C -> tone(0, 0.38);
			case 0xFF3C3E46 -> 0xFF000000 | Names.mix(deep(), back, 0.25);
			case 0xFF303238 -> tone(WHITE, 0.1);
			case 0xFF34363C -> tone(WHITE, 0.2);
			case 0xFF2C2E33 -> tone(WHITE, 0.11);
			case 0xFF3A3C42 -> tone(WHITE, 0.14);
			default -> color >>> 24 == 0x3D && (color & WHITE) == bright() ? 0x75000000 | color & WHITE : color;
		};
	}

	private static int tone(int with, double part) {
		return 0xFF000000 | Names.mix(tinted(), with, part);
	}

	/** Der Hintergrund mit einem Hauch der Akzentfarbe, damit Grau nicht fremd wirkt. */
	private static int tinted() {
		return Names.mix(back, bright, 0.1);
	}

	/** Die Mod rundet beim Mischen etwas anders. */
	private static boolean near(int one, int two) {
		for (int shift = 24; shift >= 0; shift -= 8) {
			if (Math.abs((one >>> shift & 255) - (two >>> shift & 255)) > 2) {
				return false;
			}
		}

		return true;
	}

	/** Große Knöpfe in der Akzentfarbe bekommen statt einer flachen Farbe dasselbe Glas mit Verlauf. */
	public static boolean button(DrawContext context, int x, int y, int width, int height, int radius, int color) {
		boolean hovered = near(color, 0xFF000000 | Names.mix(deep(), WHITE, 0.14));

		if (width < 30 || height < 14 || !hovered && !near(color, 0xFF000000 | deep())) {
			return false;
		}

		try {
			if (!searched) {
				searched = true;
				rect = Arrays.stream(Class.forName("hugo.Gfx").getMethods()).filter(method -> method.getName().equals("rect") && method.getParameterCount() == 7).findFirst().orElse(null);
			}

			if (rect != null) {
				rect.invoke(null, context, x, y, width, height, radius, hovered ? SELECTED : PETAL_HOT);
				return true;
			}
		} catch (ReflectiveOperationException | LinkageError e) {
			rect = null;
		}

		return false;
	}

	/** Die Mod hebt fertig gemalte Flächen auf. Ändert sich das Aussehen, müssen sie weg. */
	static void tick() {
		read();
		String wanted = on() ? bright() + "|" + second + "|" + back : "aus";

		if (wanted.equals(painted)) {
			return;
		}

		painted = wanted;

		try {
			Field field = Class.forName("hugo.Gfx").getDeclaredField("cache");
			field.setAccessible(true);
			Map<?, ?> cache = (Map<?, ?>) field.get(null);

			for (Object texture : cache.values()) {
				for (Field part : texture.getClass().getDeclaredFields()) {
					if (part.getType() == Identifier.class) {
						part.setAccessible(true);
						MinecraftClient.getInstance().getTextureManager().destroyTexture((Identifier) part.get(texture));
					}
				}
			}

			cache.clear();
		} catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
			// Ohne die Mod gibt es nichts zu leeren.
			return;
		}
	}
}
