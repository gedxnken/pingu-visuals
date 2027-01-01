package de.gedxnken.styles;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

/** Farben, Rundungen und Flächen aus dem gewählten Aussehen. Gilt für Menü, HUD und alle Fenster. */
final class Theme {
	private static final Look DEFAULT = new Look();
	private static final int BLACK = 0;
	private static final int WHITE = 0xFFFFFF;

	/** Nur für Vorschaubilder gesetzt. */
	private static Look shown;

	private Theme() {
	}

	static Look look() {
		Look own = StyleConfig.get().look;
		return shown != null ? shown : own == null ? DEFAULT : own;
	}

	/** Zeichnet etwas in einem anderen Aussehen. */
	static void with(Look look, Runnable painter) {
		Look before = shown;
		shown = look;

		try {
			painter.run();
		} finally {
			shown = before;
		}
	}

	static boolean glass() {
		return look().surface == Look.GLASS;
	}

	static boolean light() {
		return Look.light(look().back) > 0.55;
	}

	private static int solid(int from, int to, double part) {
		return 0xFF000000 | Names.mix(from, to, part);
	}

	static int text() {
		return 0xFF000000 | look().text;
	}

	/** Schrift und Icons auf der Akzentfarbe. */
	static int onAccent() {
		return Look.light(accent() & WHITE) > 0.5 ? 0xFF141416 : 0xFFFFFFFF;
	}

	static int accent() {
		StyleConfig config = StyleConfig.get();
		int own = look().accent;
		return 0xFF000000 | (shown == null && config.ownColor() ? config.rgb(0) : own == Look.RAINBOW ? StyleConfig.rainbowNow() : own);
	}

	/** Zweites Ende der Verläufe. */
	static int second() {
		return !look().gradient || shown == null && StyleConfig.get().ownColor() ? accent() : 0xFF000000 | look().second;
	}

	/** Zweitrangiger Text. Auf Glas kräftiger, weil dahinter das Spiel durchscheint. */
	static int muted() {
		return solid(look().text, look().card, glass() ? 0.2 : 0.38);
	}

	static int off() {
		return glass() ? 0x50000000 | look().text : solid(look().card, look().text, 0.2);
	}

	static int tile() {
		return glass() ? 0x2E000000 | look().text : solid(look().card, look().text, 0.09);
	}

	static int field() {
		return glass() ? light() ? 0x80FFFFFF : 0x48000000 : light() ? solid(look().back, look().text, 0.07) : solid(look().back, BLACK, 0.35);
	}

	static int card() {
		return glass() ? 0x17000000 | look().text : 0xFF000000 | look().card;
	}

	static int cardHover() {
		return glass() ? 0x38000000 | look().text : solid(look().card, look().text, 0.06);
	}

	/** Eintrag auf einer Karte. */
	static int row() {
		return glass() ? 0x14000000 | look().text : solid(look().card, look().text, 0.045);
	}

	/** Beschreibungen, noch eine Stufe ruhiger als muted. */
	static int faint() {
		return solid(look().text, look().card, glass() ? 0.36 : 0.5);
	}

	/** Karte, die gerade gewählt oder eingeschaltet ist. */
	static int chosen() {
		return glass() ? 0x42000000 | accent() & WHITE : solid(look().card, accent() & WHITE, light() ? 0.22 : 0.17);
	}

	/** Gewählte Kachel in Listen, immer deckend, weil darunter ein farbiger Rahmen liegt. */
	static int picked() {
		return solid(look().card, accent() & WHITE, light() ? 0.12 : 0.1);
	}

	static int cardRadius() {
		return 8;
	}

	static int tileRadius() {
		return 6;
	}

	/** Deckkraft des Fensters aus dem Menü. */
	private static int see(int color) {
		return (int) Math.min(255, (color >>> 24) * StyleConfig.get().tune("style.alpha")) << 24 | color & WHITE;
	}

	/** Hintergrund einer Anzeige, je Anzeige einstellbar. */
	private static int back(int color) {
		return (int) Math.min(255, (color >>> 24) * StyleConfig.tuned("back")) << 24 | color & WHITE;
	}

	private static int line() {
		return solid(look().back, look().text, light() ? 0.2 : 0.16);
	}

	/** Großes Fenster mit weichem Schatten. */
	static void window(DrawContext context, int left, int top, int right, int bottom) {
		int radius = 13;
		Fine.window(left, top, right, bottom);

		for (int i = 5; i >= 1; i--) {
			Ui.rounded(context, left - i, top - i + 2, right + i, bottom + i + 2, radius + i, glass() ? 0x0B000000 : 0x12000000);
		}

		sheet(context, left, top, right, bottom, radius);
	}

	/** Das Fenster ohne Schatten. */
	static void sheet(DrawContext context, int left, int top, int right, int bottom, int radius) {
		Look look = look();
		int top1 = look.gradient ? Names.mix(look.back, accent() & WHITE, light() ? 0.16 : 0.11) : look.back;
		int alpha = glass() ? 0xBE000000 : 0xFF000000;

		if (look.surface == Look.RAISED) {
			Ui.rounded(context, left - 1, top - 1, right + 1, bottom + 2, radius + 1, solid(look.back, BLACK, 0.55));
			Ui.rounded(context, left, top, right, bottom, radius, solid(look.back, WHITE, 0.16));
			Ui.tall(context, left, top + 1, right, bottom, radius, see(alpha | top1), see(alpha | look.back));
		} else {
			if (!glass()) {
				Ui.rounded(context, left - 1, top - 1, right + 1, bottom + 1, radius + 1, see(look.surface == Look.BORDER ? line() : solid(look.back, look.text, 0.09)));
			}

			Ui.tall(context, left, top, right, bottom, radius, see(alpha | top1), see(alpha | look.back));
		}

		if (look.pattern > 0) {
			// Etwas eingerückt, damit nichts über die runden Ecken steht.
			int inset = Math.max(1, Math.round(radius * look.round / 100f * 0.3f));
			Ui.pattern(context, look.pattern, left + inset, top + inset, right - inset, bottom - inset, (light() ? 0x16000000 : 0x12000000) | look.text);
		}

		if (glass()) {
			Ui.rim(context, left, top, right, bottom, radius, 0x80FFFFFF);
		}
	}

	/** Bereich links im Menü, eine eigene schwebende Fläche. */
	static void sidebar(DrawContext context, int left, int top, int right, int bottom) {
		Look look = look();
		int color = glass() ? 0x24000000 | look.text : light() ? 0xB0FFFFFF : 0x48000000;
		Ui.rounded(context, left + 4, top + 4, right - 1, bottom - 4, 10, color);

		if (glass()) {
			Ui.rim(context, left + 4, top + 4, right - 1, bottom - 4, 10, 0x38FFFFFF);
		}
	}

	static void card(DrawContext context, int x1, int y1, int x2, int y2, int color) {
		card(context, x1, y1, x2, y2, color, 0);
	}

	/** on färbt den Rand in der Akzentfarbe, 0 bis 1. */
	static void card(DrawContext context, int x1, int y1, int x2, int y2, int color, double on) {
		int radius = cardRadius();

		switch (look().surface) {
			case Look.BORDER -> {
				Ui.rounded(context, x1, y1, x2, y2, radius, Controls.mix(solid(color & WHITE, look().text, 0.14), accent(), on * 0.8));
				Ui.rounded(context, x1 + 1, y1 + 1, x2 - 1, y2 - 1, radius - 1, color);
			}
			case Look.RAISED -> raised(context, x1, y1, x2, y2, radius, color);
			case Look.GLASS -> {
				Ui.rounded(context, x1, y1, x2, y2, radius, color);
				Ui.rim(context, x1, y1, x2, y2, radius, 0x38FFFFFF);
			}
			default -> Ui.rounded(context, x1, y1, x2, y2, radius, color);
		}
	}

	/** Steht hervor: oben eine helle Kante, unten eine dunkle. */
	private static void raised(DrawContext context, int x1, int y1, int x2, int y2, int radius, int color) {
		int rgb = color & WHITE;
		Ui.rounded(context, x1, y1, x2, y2, radius, solid(rgb, BLACK, light() ? 0.22 : 0.45));
		Ui.rounded(context, x1, y1, x2, y2 - 2, radius, solid(rgb, WHITE, light() ? 0.7 : 0.2));
		Ui.rounded(context, x1, y1 + 1, x2, y2 - 2, radius, 0xFF000000 | rgb);
	}

	static void field(DrawContext context, int x1, int y1, int x2, int y2) {
		Ui.rounded(context, x1, y1, x2, y2, 8, field());

		if (glass()) {
			Ui.rim(context, x1, y1, x2, y2, 8, 0x30FFFFFF);
		} else if (look().surface == Look.BORDER) {
			Ui.rounded(context, x1, y1, x2, y2, 8, line());
			Ui.rounded(context, x1 + 1, y1 + 1, x2 - 1, y2 - 1, 7, field());
		}
	}

	/** Hintergrund einer HUD-Anzeige. */
	static void hud(DrawContext context, int x1, int y1, int x2, int y2, int radius) {
		int round = radius + 1;

		if (glass()) {
			Ui.rounded(context, x1, y1, x2, y2, round, back(0x80000000 | look().back));
			Ui.rim(context, x1, y1, x2, y2, round, back(0x66FFFFFF));
			return;
		}

		if (look().surface != Look.FLAT) {
			Ui.rounded(context, x1 - 1, y1 - 1, x2 + 1, y2 + 1, round + 1, back(0xA0000000 | Names.mix(look().back, look().text, 0.2)));
		}

		Ui.rounded(context, x1, y1, x2, y2, round, back(0xC0000000 | look().back));
	}

	/** Farbige Fläche, zum Beispiel ein aktives Icon. Die Akzentfarbe bekommt ihren Verlauf. */
	static void colored(DrawContext context, int x1, int y1, int x2, int y2, int radius, int color) {
		if (look().surface == Look.RAISED) {
			raised(context, x1, y1, x2, y2, radius, color);
		} else if (color == accent() && second() != color) {
			Ui.wide(context, x1, y1, x2, y2, radius, color, second());
		} else {
			Ui.rounded(context, x1, y1, x2, y2, radius, color);
		}

		if (glass()) {
			Ui.rim(context, x1, y1, x2, y2, radius, 0x38FFFFFF);
		}
	}

	/** Dunkle Schrift auf hellem Grund braucht keinen Schatten, der macht sie nur unscharf. */
	static boolean shadow() {
		return !light();
	}

	static void write(DrawContext context, TextRenderer font, String text, int x, int y, int color) {
		context.drawText(font, text, x, y, color, shadow());
	}

	static void write(DrawContext context, TextRenderer font, OrderedText text, int x, int y, int color) {
		context.drawText(font, text, x, y, color, shadow());
	}

	static void write(DrawContext context, TextRenderer font, Text text, int x, int y, int color) {
		context.drawText(font, text, x, y, color, shadow());
	}

	static void label(DrawContext context, TextRenderer font, String text, int x, int y, int color, boolean shadow) {
		context.drawText(font, text, x, y, color, shadow && shadow());
	}

	/** Eingabefeld in der Schriftfarbe des Menüs. */
	static void input(TextFieldWidget field) {
		field.setDrawsBackground(false);
		field.setEditableColor(text());
		field.setTextShadow(shadow());
	}
}
