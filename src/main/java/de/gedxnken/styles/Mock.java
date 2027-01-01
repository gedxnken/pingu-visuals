package de.gedxnken.styles;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** Kleines Abbild des Menüs, um ein Aussehen zu zeigen, bevor man es nimmt. */
final class Mock {
	private static final String[] ICONS = {"halo", "sword", "moon", "music", "star", "cube", "flame", "user"};
	private static final String[] NAMES = {"Halo", "Kampf", "Himmel", "Musik", "Aura", "Welt", "Totems", "Spieler"};

	private Mock() {
	}

	static void draw(DrawContext context, Look look, int x, int y, int width, int height) {
		Theme.with(look, () -> paint(context, x, y, width, height));
	}

	private static void paint(DrawContext context, int x, int y, int width, int height) {
		// Angedeutete Landschaft, damit man sieht, wie durchsichtig die Flächen sind.
		int ground = y + height * 11 / 20;
		context.fill(x, y, x + width, ground, 0xFF6C93C4);
		context.fill(x, ground, x + width, ground + height / 10, 0xFF6A8E4C);
		context.fill(x, ground + height / 10, x + width, y + height, 0xFF7A5B3E);

		boolean large = width >= 170;
		int inset = large ? 10 : 5;
		int left = x + inset;
		int top = y + inset;
		int right = x + width - inset;
		int bottom = y + height - inset;
		int pad = large ? 8 : 4;
		Theme.sheet(context, left, top, right, bottom, large ? 11 : 7);
		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		int head = large ? 14 : 6;

		if (large) {
			Theme.write(context, font, "Pingu", left + pad, top + pad + 3, Theme.text());
			Theme.field(context, left + pad + 38, top + pad, right - pad - 34, top + pad + head);
			Theme.colored(context, right - pad - 30, top + pad, right - pad, top + pad + head, 6, Theme.accent());
		} else {
			Ui.rounded(context, left + pad, top + pad + 1, left + pad + width / 5, top + pad + 4, 1, Theme.text());
			Theme.colored(context, right - pad - width / 6, top + pad, right - pad, top + pad + head, 3, Theme.accent());
		}

		int first = top + pad + head + (large ? 6 : 3);
		int gap = large ? 5 : 3;
		int tall = large ? 20 : 9;
		int column = (right - left - 2 * pad - gap) / 2;
		int count = Math.max(1, (bottom - pad - first - gap) / (tall + (large ? 3 : 2)));
		int low = first + gap + count * (tall + (large ? 3 : 2));

		for (int side = 0; side < 2; side++) {
			int from = left + pad + side * (column + gap);
			Theme.card(context, from, first, from + column, low, Theme.card());

			for (int i = 0; i < count; i++) {
				boolean on = (i * 2 + side) % 3 == 0;
				int rowX = from + gap;
				int rowY = first + gap + i * (tall + (large ? 3 : 2));
				int end = from + column - gap;
				int index = (i * 2 + side) % ICONS.length;
				Ui.rounded(context, rowX, rowY, end, rowY + tall, large ? 6 : 3, on ? Theme.chosen() : Theme.row());

				if (large) {
					Theme.colored(context, rowX + 3, rowY + 3, rowX + 17, rowY + 17, 5, on ? Theme.accent() : Theme.tile());
					Ui.icon(context, ICONS[index], rowX + 6, rowY + 6, 8, on ? Theme.onAccent() : Theme.muted());
					Theme.write(context, font, Controls.fit(Lang.t(NAMES[index]), end - rowX - 24), rowX + 21, rowY + 6, on ? Theme.text() : Theme.muted());
				} else {
					Theme.colored(context, rowX + 2, rowY + 2, rowX + 7, rowY + 7, 2, on ? Theme.accent() : Theme.off());
					Ui.rounded(context, rowX + 10, rowY + 3, rowX + 10 + Math.max(4, (end - rowX - 14) * (3 + index % 3) / 5), rowY + 6, 1, on ? Theme.text() : Theme.muted());
				}
			}
		}
	}
}
