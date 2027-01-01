package de.gedxnken.styles;

import java.awt.Color;
import java.util.function.IntConsumer;

import net.minecraft.client.gui.DrawContext;

/** Farbfeld mit Leiste für den Farbton. Meldet jede Änderung sofort. */
final class ColorPicker {
	static final int HUE = 10;
	private static final int SPACE = 5;

	private final int width;
	private final int height;
	private final IntConsumer change;
	private final Canvas square;
	private final Canvas hues;
	private float hue;
	private float saturation;
	private float value = 1;
	private float painted = -1;
	/** 0 nichts, 1 Farbfeld, 2 Farbton. */
	private int drag;
	private int x;
	private int y;

	/** height ist die Höhe des Farbfelds, der Farbton kommt darunter. */
	ColorPicker(int width, int height, IntConsumer change) {
		this.width = width;
		this.height = height;
		this.change = change;
		square = new Canvas(width * 2, height * 2, 8);
		hues = new Canvas(width * 2, HUE * 2, 8);
		hues.paint((px, py) -> Color.HSBtoRGB((float) px / hues.width, 1, 1));
	}

	int total() {
		return height + SPACE + HUE;
	}

	void set(int rgb) {
		float[] hsb = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);

		// Grau hat keinen Farbton, dann bleibt der alte stehen.
		if (hsb[1] > 0.001f && hsb[2] > 0.001f) {
			hue = hsb[0];
		}

		saturation = hsb[1];
		value = hsb[2];
	}

	void draw(DrawContext context, int x, int y, int mouseX, int mouseY) {
		this.x = x;
		this.y = y;
		move(mouseX, mouseY);

		if (painted != hue) {
			painted = hue;
			square.paint((px, py) -> Color.HSBtoRGB(hue, (float) px / (square.width - 1), 1 - (float) py / (square.height - 1)));
		}

		square.draw(context, x, y, width, height);
		hues.draw(context, x, y + height + SPACE, width, HUE);
		knob(context, x + Math.round(saturation * (width - 1)), y + Math.round((1 - value) * (height - 1)), Color.HSBtoRGB(hue, saturation, value));
		knob(context, x + Math.round(hue * (width - 1)), y + height + SPACE + HUE / 2, Color.HSBtoRGB(hue, 1, 1));
	}

	private static void knob(DrawContext context, int x, int y, int color) {
		Ui.rounded(context, x - 5, y - 5, x + 5, y + 5, 5, 0xFF141416);
		Ui.rounded(context, x - 4, y - 4, x + 4, y + 4, 4, 0xFFFFFFFF);
		Ui.rounded(context, x - 3, y - 3, x + 3, y + 3, 3, color | 0xFF000000);
	}

	private void move(int mouseX, int mouseY) {
		if (drag == 0) {
			return;
		}

		float across = Math.max(0, Math.min(1, (float) (mouseX - x) / (width - 1)));
		float oldHue = hue;
		float oldSaturation = saturation;
		float oldValue = value;

		if (drag == 2) {
			hue = Math.min(0.9999f, across);
			// Bei Weiß, Grau und Schwarz änderte der Farbton allein nichts.
			saturation = saturation < 0.05f ? 0.8f : saturation;
			value = value < 0.1f ? 1 : value;
		} else {
			saturation = across;
			value = 1 - Math.max(0, Math.min(1, (float) (mouseY - y) / (height - 1)));
		}

		if (hue != oldHue || saturation != oldSaturation || value != oldValue) {
			change.accept(Color.HSBtoRGB(hue, saturation, value) & 0xFFFFFF);
		}
	}

	boolean click(int mouseX, int mouseY) {
		if (mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + total() + 2) {
			return false;
		}

		drag = mouseY < y + height + 2 ? 1 : 2;
		move(mouseX, mouseY);
		return true;
	}

	boolean release() {
		boolean was = drag != 0;
		drag = 0;
		return was;
	}

	void close() {
		square.close();
		hues.close();
	}
}
