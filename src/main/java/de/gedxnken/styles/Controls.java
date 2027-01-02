package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** Schalter, Regler und Auswahlfelder, wie sie im Menü und auf den Einstellungsseiten aussehen. */
final class Controls {
	static final int SETTING_HEIGHT = 27;
	private static final int SIDE = 8;

	private final Map<String, Double> animation = new HashMap<>();
	private long lastFrame = System.nanoTime();
	private double frameSeconds;

	/** Regler, der gerade gezogen wird, mit seinem linken und rechten Ende. */
	private MenuEntry.Slider dragged;
	private int dragLeft;
	private int dragRight;

	/** Einmal pro Bild, vor allem anderen. */
	void frame(int mouseX) {
		long now = System.nanoTime();
		frameSeconds = Math.min(0.1, (now - lastFrame) / 1e9);
		lastFrame = now;

		if (dragged != null) {
			double part = Math.max(0, Math.min(1, (double) (mouseX - dragLeft) / (dragRight - dragLeft)));
			double raw = part * (dragged.max() - dragged.min()) / dragged.step();
			dragged.change().accept(dragged.min() + (int) Math.round(raw) * dragged.step());
		}
	}

	/** Nähert den gespeicherten Wert weich an das Ziel an. */
	double animate(String key, double target) {
		double value = StyleConfig.get().animations ? animation.getOrDefault(key, target) : target;
		value += (target - value) * (1 - Math.exp(-frameSeconds * 18));
		animation.put(key, value);
		return value;
	}

	static int mix(int from, int to, double part) {
		int result = 0;

		for (int shift = 24; shift >= 0; shift -= 8) {
			int a = from >>> shift & 255;
			int b = to >>> shift & 255;
			result |= (int) Math.round(a + (b - a) * part) << shift;
		}

		return result;
	}

	private static TextRenderer font() {
		return MinecraftClient.getInstance().textRenderer;
	}

	static String fit(String text, int maxWidth) {
		return font().getWidth(text) <= maxWidth ? text
				: font().trimToWidth(text, Math.max(0, maxWidth - font().getWidth("..."))) + "...";
	}

	/** Bricht an Leerzeichen um, damit nichts abgeschnitten wird. */
	static List<String> wrap(String text, int maxWidth) {
		List<String> lines = new ArrayList<>();
		String line = "";

		for (String word : text.split(" ")) {
			String longer = line.isEmpty() ? word : line + " " + word;

			if (!line.isEmpty() && font().getWidth(longer) > maxWidth) {
				lines.add(line);
				longer = word;
			}

			line = longer;
		}

		lines.add(line);
		return lines;
	}

	static void knob(DrawContext context, int x, int y, double on) {
		if (on > 0.99) {
			Ui.wide(context, x, y, x + 20, y + 10, 5, Theme.accent(), Theme.second());
		} else {
			Ui.rounded(context, x, y, x + 20, y + 10, 5, mix(Theme.off(), Theme.accent(), on));
		}

		int left = x + 2 + (int) Math.round(10 * on);
		Ui.rounded(context, left, y + 2, left + 6, y + 8, 3, mix(Theme.light() ? 0xFFFFFFFF : Theme.muted(), Theme.onAccent(), on));
	}

	/** Eine Einstellung mit Namen und Bedienelement, SETTING_HEIGHT hoch. */
	void setting(DrawContext context, MenuEntry entry, int x, int y, int width, boolean hovered) {
		int end = x + width - SIDE;
		int left = x + SIDE;
		Theme.card(context, x, y, x + width, y + SETTING_HEIGHT,
				mix(Theme.card(), Theme.cardHover(), animate("setting/" + entry.name(), hovered ? 1 : 0)));
		int nameEnd = end;

		if (entry.control() instanceof MenuEntry.Toggle toggle) {
			knob(context, end - 20, y + 9, animate("on/" + entry.name(), toggle.value().getAsBoolean() ? 1 : 0));
			Theme.write(context, font(), fit(entry.title(), end - 26 - left), left, y + 10, Theme.text());
			return;
		} else if (entry.control() instanceof MenuEntry.Action action) {
			Ui.icon(context, "chevron", end - 8, y + 9, 9, hovered ? Theme.text() : Theme.muted());
			String label = Lang.t(action.label().get());
			int labelLeft = end - 14 - font().getWidth(label);
			Theme.write(context, font(), label, labelLeft, y + 10, Theme.accent());
			Theme.write(context, font(), fit(entry.title(), labelLeft - 4 - left), left, y + 10, Theme.text());
			return;
		} else if (entry.control() instanceof MenuEntry.Slider slider) {
			int number = slider.value().getAsInt();
			String label = number + slider.unit();
			nameEnd = end - font().getWidth(label) - 5;
			Theme.write(context, font(), label, nameEnd + 5, y + 4,
					number == slider.standard() ? Theme.muted() : Theme.accent());
			double part = Math.max(0, Math.min(1, (double) (number - slider.min()) / (slider.max() - slider.min())));
			int knob = left + (int) Math.round(part * (end - left));
			Ui.rounded(context, left, y + 18, end, y + 20, 1, Theme.off());
			Ui.wide(context, left, y + 18, Math.max(left + 2, knob), y + 20, 1, Theme.accent(), Theme.second());
			Ui.rounded(context, knob - 4, y + 15, knob + 4, y + 23, 4, Theme.accent());
			Ui.rounded(context, knob - 3, y + 16, knob + 3, y + 22, 3, 0xFFFFFFFF);
		} else if (entry.control() instanceof MenuEntry.Choice choice) {
			choice(context, choice, left - 3, end + 3, y + 13);
		}

		Theme.write(context, font(), fit(entry.title(), nameEnd - left), left, y + (entry.control() instanceof MenuEntry.Choice ? 3 : 4),
				Theme.text());
	}

	private static void choice(DrawContext context, MenuEntry.Choice choice, int x, int end, int y) {
		int count = choice.names().length;
		Ui.rounded(context, x, y, end, y + 11, 4, Theme.field());

		for (int i = 0; i < count; i++) {
			int from = x + (end - x) * i / count;
			int to = x + (end - x) * (i + 1) / count;
			boolean active = choice.value().getAsInt() == i;

			if (active) {
				Ui.wide(context, from, y, to, y + 11, 4, Theme.accent(), Theme.second());
			}

			String label = fit(Lang.t(choice.names()[i]), to - from - 2);
			Theme.label(context, font(), label, (from + to - font().getWidth(label) + 1) / 2, y + 2, active ? Theme.onAccent() : Theme.muted(),
					!active);
		}
	}

	/** Klick auf eine Einstellung. Die rechte Taste stellt Regler auf ihren Startwert. */
	void click(MenuEntry entry, int x, int width, int mouseX, int button) {
		int left = x + SIDE;
		int end = x + width - SIDE;

		if (entry.control() instanceof MenuEntry.Slider slider) {
			if (button == 1) {
				slider.change().accept(slider.standard());
			} else {
				dragged = slider;
				dragLeft = left;
				dragRight = end;
			}
		} else if (entry.control() instanceof MenuEntry.Toggle toggle) {
			toggle.change().accept(!toggle.value().getAsBoolean());
		} else if (entry.control() instanceof MenuEntry.Action action) {
			action.run().run();
		} else if (entry.control() instanceof MenuEntry.Choice choice) {
			int part = Math.floorDiv((mouseX - left + 3) * choice.names().length, end - left + 6);
			choice.change().accept(Math.max(0, Math.min(choice.names().length - 1, part)));
		}
	}

	boolean release() {
		boolean was = dragged != null;
		dragged = null;
		return was;
	}
}
