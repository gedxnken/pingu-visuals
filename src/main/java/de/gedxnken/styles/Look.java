package de.gedxnken.styles;

import java.awt.Color;
import java.util.List;
import java.util.Random;

/** Ein komplettes Aussehen für Menü, HUD und Fenster. Alles davon lässt sich im Design-Fenster ändern. */
final class Look {
	static final String[] SURFACES = {"Flach", "Rand", "3D", "Glas"};
	static final String[] CORNERS = {"Eckig", "Leicht", "Rund", "Extra rund"};
	static final int[] ROUND = {0, 50, 100, 170};
	static final String[] PATTERNS = {"Keins", "Punkte", "Karos", "Sterne", "Schnee", "Linien"};
	static final String[] LAYOUTS = {"Übersicht", "Kompakt", "Mit Text", "Liste"};
	static final int RAINBOW = -1;
	static final int FLAT = 0;
	static final int BORDER = 1;
	static final int RAISED = 2;
	static final int GLASS = 3;

	/** RGB oder RAINBOW. */
	int accent = 0x5BC8FF;
	int second = 0x7C6BFF;
	int back = 0x14161D;
	int card = 0x262A35;
	int text = 0xF3F5FA;
	/** Rundung in Prozent. */
	int round = 70;
	int surface = GLASS;
	int pattern = 0;
	/** Verlauf in Knöpfen und im Hintergrund. */
	boolean gradient = true;
	/** Wie die Karten im Menü liegen. Gehört nicht zu den Vorlagen. */
	int layout = 0;
	/** Neue Farben gelten auch für alle Effekte, die keine eigene haben. Gehört nicht zu den Vorlagen. */
	boolean effects = false;

	record Preset(String name, Look look) {
	}

	static final List<Preset> PRESETS = List.of(
			preset("Rauchglas", 0x5BC8FF, 0x7C6BFF, 0x14161D, 0x262A35, 0xF3F5FA, 70, GLASS, 0),
			preset("Mitternacht", 0x5BC8FF, 0x7C6BFF, 0x11131A, 0x1C1F2A, 0xEEF1F8, 100, FLAT, 0),
			preset("Pingu", 0xFFB23E, 0x4FA3FF, 0x0F1B2D, 0x1A2C47, 0xF2F8FF, 130, FLAT, 4),
			preset("Sakura", 0xFF8FB8, 0xC68BFF, 0x231821, 0x35242F, 0xFFEFF5, 150, FLAT, 1),
			preset("Lava", 0xFF6A2B, 0xFFC53A, 0x17100F, 0x281A17, 0xFFF1E8, 60, BORDER, 0),
			preset("Smaragd", 0x3DDC97, 0xB7F06A, 0x0D1613, 0x172620, 0xEAFBF2, 90, FLAT, 5),
			preset("Galaxie", 0xB07CFF, 0xFF7AD9, 0x130E20, 0x221A36, 0xF4EEFF, 110, FLAT, 3),
			preset("Kaffee", 0xE0A86A, 0xF2D6A6, 0x1B1411, 0x2B201A, 0xF8EEE3, 80, RAISED, 0),
			preset("Hell", 0x3B6CFF, 0x8A5CFF, 0xE9ECF3, 0xFFFFFF, 0x1C2030, 110, BORDER, 0),
			preset("Minze", 0x12A57A, 0x3FC1C9, 0xE3F1EB, 0xFAFFFC, 0x15322A, 140, FLAT, 1),
			preset("Blockwelt", 0x6CC24A, 0xA6DB5A, 0x2E2B28, 0x474340, 0xFFFFFF, 0, RAISED, 2),
			preset("Schwarzweiß", 0xF2F2F2, 0xA8A8A8, 0x0B0B0C, 0x18181A, 0xF5F5F5, 50, BORDER, 0));

	private static Preset preset(String name, int accent, int second, int back, int card, int text, int round, int surface, int pattern) {
		Look look = new Look();
		look.accent = accent;
		look.second = second;
		look.back = back;
		look.card = card;
		look.text = text;
		look.round = round;
		look.surface = surface;
		look.pattern = pattern;
		return new Preset(name, look);
	}

	Look copy() {
		Look copy = new Look();
		copy.wear(this);
		copy.layout = layout;
		copy.effects = effects;
		return copy;
	}

	/** Übernimmt Farben und Form, aber nicht, was nur die Bedienung betrifft. */
	void wear(Look other) {
		accent = other.accent;
		second = other.second;
		back = other.back;
		card = other.card;
		text = other.text;
		round = other.round;
		surface = other.surface;
		pattern = other.pattern;
		gradient = other.gradient;
	}

	boolean same(Look other) {
		return accent == other.accent && second == other.second && back == other.back && card == other.card && text == other.text && round == other.round
				&& surface == other.surface && pattern == other.pattern && gradient == other.gradient;
	}

	/** Name der Vorlage oder null, wenn etwas geändert ist. */
	String name() {
		return PRESETS.stream().filter(preset -> same(preset.look)).map(Preset::name).findFirst().orElse(null);
	}

	/** Die Form, die der eingestellten Rundung am nächsten kommt. */
	int corners() {
		int best = 0;

		for (int i = 1; i < ROUND.length; i++) {
			best = Math.abs(ROUND[i] - round) < Math.abs(ROUND[best] - round) ? i : best;
		}

		return best;
	}

	/** Für Einstellungen aus älteren Versionen und von Hand geänderte Dateien. */
	void repair() {
		accent = accent < 0 ? RAINBOW : accent & 0xFFFFFF;
		second &= 0xFFFFFF;
		back &= 0xFFFFFF;
		card &= 0xFFFFFF;
		text &= 0xFFFFFF;
		round = Math.max(0, Math.min(200, round));
		surface = Math.floorMod(surface, SURFACES.length);
		pattern = Math.floorMod(pattern, PATTERNS.length);
		layout = Math.floorMod(layout, LAYOUTS.length);
	}

	static double light(int rgb) {
		return ((rgb >> 16 & 255) * 0.299 + (rgb >> 8 & 255) * 0.587 + (rgb & 255) * 0.114) / 255;
	}

	/** Wie gut man zwei Farben auseinanderhält, 1 bis 21 wie in den Regeln für lesbare Webseiten. */
	static double contrast(int a, int b) {
		double first = luminance(a);
		double other = luminance(b);
		return (Math.max(first, other) + 0.05) / (Math.min(first, other) + 0.05);
	}

	private static double luminance(int rgb) {
		double[] weights = {0.2126, 0.7152, 0.0722};
		double sum = 0;

		for (int i = 0; i < 3; i++) {
			double part = (rgb >> 16 - 8 * i & 255) / 255.0;
			sum += weights[i] * (part <= 0.04045 ? part / 12.92 : Math.pow((part + 0.055) / 1.055, 2.4));
		}

		return sum;
	}

	/** Gewürfelt, aber mit Farben, die zusammenpassen und lesbar bleiben. */
	static Look random(Random random) {
		Look look = new Look();
		float hue = random.nextFloat();
		float step = 0.06f + random.nextFloat() * 0.3f;
		boolean bright = random.nextInt(5) == 0;
		look.accent = hsb(hue, 0.5f + random.nextFloat() * 0.35f, bright ? 0.75f : 1);
		look.second = hsb(hue + step, 0.45f + random.nextFloat() * 0.35f, bright ? 0.8f : 1);
		float base = hue + (random.nextBoolean() ? step : 0.5f);
		float tint = 0.12f + random.nextFloat() * 0.35f;
		look.back = bright ? hsb(base, tint * 0.2f, 0.93f) : hsb(base, tint, 0.10f);
		look.card = bright ? hsb(base, tint * 0.06f, 1) : hsb(base, tint * 0.9f, 0.17f);
		look.text = bright ? hsb(base, 0.4f, 0.16f) : hsb(base, 0.04f, 0.98f);
		look.round = ROUND[random.nextInt(ROUND.length)];
		look.surface = random.nextInt(SURFACES.length);
		look.pattern = random.nextInt(PATTERNS.length);
		look.gradient = random.nextInt(4) > 0;
		return look;
	}

	private static int hsb(float hue, float saturation, float brightness) {
		return Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF;
	}
}
