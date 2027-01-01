package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import de.gedxnken.styles.mixin.EntryListAccessor;
import de.gedxnken.styles.mixin.KeyCategoryAccessor;
import de.gedxnken.styles.mixin.KeyEntryAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.ControlsListWidget;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.client.gui.widget.OptionListWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

/** Suche und Aussehen der Einstellungsseiten von Minecraft. Die Einstellungen selbst bleiben die des Spiels. */
public final class Settings {
	public static final int HEADER = 48;
	private static final int TITLE_Y = 9;
	private static final int FIELD_Y = 24;
	private static final int FIELD_WIDTH = 200;
	private static final int FIELD_HEIGHT = 18;
	/** Breiter passt nicht neben eine zweite Einstellung. */
	private static final int HALF = 150;
	private static final double SMALLEST = 0.7;

	private static boolean broken;

	private static Page page;

	private Settings() {
	}

	/** Eine offene Seite mit allen Zeilen, auch denen, die die Suche gerade versteckt. */
	private static final class Page {
		final Screen screen;
		final EntryListWidget<?> list;
		final List<EntryListWidget.Entry<?>> entries;
		final List<Integer> heights = new ArrayList<>();
		TextFieldWidget field;
		boolean filtered;
		boolean empty;

		Page(Screen screen, EntryListWidget<?> list) {
			this.screen = screen;
			this.list = list;
			this.entries = new ArrayList<>(list.children());
			this.entries.forEach(entry -> heights.add(entry.getHeight()));
		}
	}

	/** Suchfeld mit eigenem Hintergrund und Lupe. */
	private static final class Field extends TextFieldWidget {
		Field(TextRenderer font, int width) {
			super(font, 0, FIELD_Y + 5, width - 30, 10, Text.literal(Lang.t("Einstellung suchen")));
		}

		@Override
		public void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
			int left = getX() - 21;
			int top = getY() - 5;
			Theme.field(context, left, top, left + getWidth() + 30, top + FIELD_HEIGHT);
			Ui.icon(context, "search", left + 6, top + 4, 10, Theme.muted());

			if (getText().isEmpty()) {
				Theme.label(context, MinecraftClient.getInstance().textRenderer, Lang.t("Einstellung suchen"), getX() + 3, getY(), Theme.muted(), false);
			}

			super.renderWidget(context, mouseX, mouseY, delta);
		}
	}

	private static boolean on() {
		return !broken && StyleConfig.get().enabled;
	}

	/** Nur die Seiten des Spiels, Seiten anderer Mods haben oft einen eigenen Aufbau. */
	public static boolean searchable(Screen screen) {
		return on() && StyleConfig.get().settingsSearch && screen instanceof GameOptionsScreen && !(screen instanceof LanguageOptionsScreen)
				&& screen.getClass().getName().startsWith("net.minecraft.");
	}

	public static boolean styled() {
		Screen screen = MinecraftClient.getInstance().currentScreen;
		return on() && StyleConfig.get().settingsStyle && (screen instanceof GameOptionsScreen || screen instanceof OptionsScreen)
				&& screen.getClass().getName().startsWith("net.minecraft.");
	}

	private static void fail(Throwable e) {
		broken = true;
		GedxnkenStyles.LOGGER.warn("Einstellungsseiten wieder normal", e);
	}

	/** Zeichnet das eigene Aussehen. false heißt: das Spiel soll selbst zeichnen. */
	public static boolean paint(Runnable run) {
		if (!styled()) {
			return false;
		}

		try {
			run.run();
			return true;
		} catch (RuntimeException | LinkageError e) {
			fail(e);
			return false;
		}
	}

	/** Nach dem Aufbau der Seite. Beim Ändern der Fenstergröße kommt das noch einmal für dieselbe Seite. */
	static void open(Screen screen) {
		if (!searchable(screen)) {
			return;
		}

		try {
			List<ClickableWidget> widgets = Screens.getButtons(screen);

			if (page != null && page.screen == screen && widgets.contains(page.field)) {
				listen(page, widgets);
				return;
			}

			EntryListWidget<?> list = null;

			for (Element child : screen.children()) {
				if (child instanceof EntryListWidget<?> found) {
					list = found;
				}
			}

			if (list == null) {
				return;
			}

			Page opened = new Page(screen, list);
			TextFieldWidget field = new Field(MinecraftClient.getInstance().textRenderer, FIELD_WIDTH);
			Theme.input(field);
			field.setMaxLength(40);
			field.setChangedListener(text -> search(opened, text));
			opened.field = field;
			page = opened;
			widgets.add(field);
			screen.setFocused(field);
			listen(opened, widgets);
		} catch (RuntimeException | LinkageError e) {
			fail(e);
		}
	}

	/** Fabric vergisst die Anmeldungen, sobald sich die Fenstergröße ändert. */
	private static void listen(Page opened, List<ClickableWidget> widgets) {
		ScreenEvents.beforeRender(opened.screen).register((current, context, mouseX, mouseY, delta) -> arrange(opened, widgets));
		ScreenEvents.afterRender(opened.screen).register((current, context, mouseX, mouseY, delta) -> nothing(opened, context));
	}

	private static void arrange(Page opened, List<ClickableWidget> widgets) {
		opened.field.setX((opened.screen.width - FIELD_WIDTH) / 2 + 21);
		opened.field.setY(FIELD_Y + 5);

		for (ClickableWidget widget : widgets) {
			// Die Überschrift rutscht hoch und macht Platz für das Suchfeld.
			if (widget instanceof TextWidget && widget.getY() < HEADER) {
				widget.setY(TITLE_Y);
			}
		}
	}

	private static void nothing(Page opened, DrawContext context) {
		if (opened.empty) {
			String text = Lang.t("Nichts gefunden.");
			TextRenderer font = MinecraftClient.getInstance().textRenderer;
			Theme.write(context, font, text, (opened.screen.width - font.getWidth(text)) / 2, HEADER + 24, Theme.muted());
		}
	}

	/** Vor dem Schließen: Das Spiel übernimmt noch offene Werte und geht dafür alle Zeilen durch. */
	public static void close(Screen screen) {
		if (page != null && page.screen == screen) {
			search(page, "");
			page = null;
		}
	}

	private static void search(Page opened, String text) {
		try {
			List<String> words = words(text);

			if (words.isEmpty() && !opened.filtered) {
				return;
			}

			EntryListAccessor access = (EntryListAccessor) opened.list;
			access.gedxnken$clear();
			opened.filtered = !words.isEmpty();

			if (words.isEmpty()) {
				for (int i = 0; i < opened.entries.size(); i++) {
					access.gedxnken$add(opened.entries.get(i), opened.heights.get(i));
				}
			} else if (opened.list instanceof OptionListWidget options) {
				options(opened, options, words);
			} else {
				keys(opened, access, words);
			}

			opened.empty = opened.list.children().isEmpty();
			opened.list.setScrollY(0);
		} catch (RuntimeException | LinkageError e) {
			fail(e);
		}
	}

	private static void options(Page opened, OptionListWidget list, List<String> words) {
		String title = "";
		int titleIndex = -1;
		List<ClickableWidget> found = new ArrayList<>();

		for (int i = 0; i <= opened.entries.size(); i++) {
			List<ClickableWidget> widgets = i < opened.entries.size() ? widgets(opened.entries.get(i)) : List.of();
			boolean heading = !widgets.isEmpty() && widgets.stream().allMatch(TextWidget.class::isInstance);

			if (heading || i == opened.entries.size()) {
				if (!found.isEmpty() && titleIndex >= 0) {
					((EntryListAccessor) list).gedxnken$add(opened.entries.get(titleIndex), opened.heights.get(titleIndex));
				}

				for (List<ClickableWidget> row : rows(found)) {
					list.addWidgetEntry(row.get(0), row.size() > 1 ? row.get(1) : null);
				}

				found.clear();
				title = heading ? widgets.get(0).getMessage().getString() : "";
				titleIndex = i;
				continue;
			}

			for (ClickableWidget widget : widgets) {
				// Auch die Überschrift zählt: "Maus" findet alles darunter.
				if (matches(title + " " + widget.getMessage().getString(), words)) {
					found.add(widget);
				}
			}
		}
	}

	private static List<ClickableWidget> widgets(EntryListWidget.Entry<?> entry) {
		List<ClickableWidget> result = new ArrayList<>();

		if (entry instanceof net.minecraft.client.gui.ParentElement parent) {
			for (Element child : parent.children()) {
				if (child instanceof ClickableWidget widget) {
					result.add(widget);
				}
			}
		}

		return result;
	}

	/** Die Treffer rücken zusammen, zwei schmale in eine Zeile. */
	static List<List<ClickableWidget>> rows(List<ClickableWidget> found) {
		List<List<ClickableWidget>> rows = new ArrayList<>();
		boolean open = false;

		for (ClickableWidget widget : found) {
			boolean narrow = widget.getWidth() <= HALF;

			if (open && narrow) {
				rows.get(rows.size() - 1).add(widget);
				open = false;
			} else {
				rows.add(new ArrayList<>(List.of(widget)));
				open = narrow;
			}
		}

		return rows;
	}

	private static void keys(Page opened, EntryListAccessor access, List<String> words) {
		String title = "";
		int titleIndex = -1;

		for (int i = 0; i < opened.entries.size(); i++) {
			EntryListWidget.Entry<?> entry = opened.entries.get(i);

			if (entry instanceof KeyCategoryAccessor category) {
				title = category.gedxnken$title().getMessage().getString();
				titleIndex = i;
				continue;
			}

			String text = title;

			if (entry instanceof KeyEntryAccessor key) {
				// Auch die Taste selbst: "F5" findet, was darauf liegt.
				text += " " + key.gedxnken$name().getString() + " " + key.gedxnken$binding().getBoundKeyLocalizedText().getString();
			}

			if (matches(text, words)) {
				if (titleIndex >= 0) {
					access.gedxnken$add(opened.entries.get(titleIndex), opened.heights.get(titleIndex));
					titleIndex = -1;
				}

				access.gedxnken$add(entry, opened.heights.get(i));
			}
		}
	}

	static List<String> words(String text) {
		String plain = plain(text).trim();
		return plain.isEmpty() ? List.of() : List.of(plain.split("\\s+"));
	}

	static boolean matches(String text, List<String> words) {
		String plain = plain(text);
		return words.stream().allMatch(plain::contains);
	}

	/** "lautstaerke" und "Lautstärke" sollen dasselbe finden. */
	private static String plain(String text) {
		return text.toLowerCase(Locale.ROOT).replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss");
	}

	/** Fläche hinter der Liste statt des dunklen Streifens über die ganze Breite. */
	public static void panel(DrawContext context, EntryListWidget<?> list) {
		int left = Math.max(4, list.getRowLeft() - 18);
		int right = Math.min(list.getX() + list.getWidth() - 4, list.getRowRight() + 18);
		int top = list.getY();
		int bottom = top + list.getHeight();
		Ui.rounded(context, left, top, right, bottom, 10, (Theme.glass() ? 0x9C000000 : 0xE0000000) | Theme.look().back);

		if (Theme.glass()) {
			Ui.rim(context, left, top, right, bottom, 10, 0x80FFFFFF);
		}
	}

	public static void scrollbar(DrawContext context, int x, int top, int height, int thumb, int thumbHeight, boolean hovered) {
		Ui.rounded(context, x + 1, top + 4, x + 5, top + height - 4, 2, Theme.field());
		Ui.rounded(context, x + 1, thumb + 4, x + 5, Math.max(thumb + 12, thumb + thumbHeight - 4), 2, hovered ? Theme.accent() : Theme.muted());
	}

	public static void button(DrawContext context, ClickableWidget widget) {
		card(context, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), widget.active, widget.isHovered(), widget.isFocused());
	}

	static void card(DrawContext context, int x, int y, int width, int height, boolean active, boolean hovered, boolean focused) {
		if (focused) {
			Ui.rounded(context, x - 1, y - 1, x + width + 1, y + height + 1, 6, Theme.accent());
		}

		int color = !active ? Theme.card() : hovered ? Controls.mix(Theme.tile(), Theme.text(), 0.1) : Theme.tile();
		// Der Rahmen darf nicht durchscheinen, auch nicht auf Glas.
		Ui.rounded(context, x, y, x + width, y + height, 5, focused ? 0xFF000000 | Controls.mix(Theme.tile(), color, 0.4) : color);

		if (Theme.glass() && !focused) {
			Ui.rim(context, x, y, x + width, y + height, 5, 0x59FFFFFF);
		}
	}

	/** Ein Knopf, der durch Werte schaltet: Name links, Wert rechts, bei An und Aus ein Schalter. */
	public static boolean cycle(DrawContext context, ClickableWidget widget, Object value) {
		String[] parts = split(widget.getMessage().getString());

		if (parts == null || widget.getWidth() < 80) {
			return false;
		}

		button(context, widget);
		boolean toggle = value instanceof Boolean state && parts[1].equals(ScreenTexts.onOrOff(state).getString());
		option(context, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), parts[0], parts[1], widget.active, toggle ? (Boolean) value : null);
		return true;
	}

	static void option(DrawContext context, int x, int y, int width, int height, String name, String value, boolean active, Boolean toggle) {
		int left = x + 7;
		int right = x + width - 7;
		int textY = y + (height - 8) / 2;
		int end = right;

		if (toggle != null) {
			Controls.knob(context, right - 20, y + (height - 10) / 2, toggle ? 1 : 0);
			end = right - 26;
		} else {
			// Der Wert bekommt höchstens gut die Hälfte, sonst bleibt vom Namen nichts übrig.
			end = text(context, value, left, right, textY, (right - left) * 55 / 100, active ? Theme.accent() : Theme.muted(), true) - 6;
		}

		text(context, name, left, end, textY, end - left, active ? Theme.text() : Theme.muted(), false);
	}

	public static void slider(DrawContext context, ClickableWidget widget, double value) {
		button(context, widget);
		slider(context, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), widget.getMessage().getString(), value, widget.active, widget.isHovered());
	}

	static void slider(DrawContext context, int x, int y, int width, int height, String message, double value, boolean active, boolean hovered) {
		String[] parts = split(message);
		int left = x + 7;
		int right = x + width - 7;
		int textY = y + (height - 8) / 2 - 3;
		int end = right;

		if (parts != null) {
			end = text(context, parts[1], left, right, textY, (right - left) * 55 / 100, active ? Theme.accent() : Theme.muted(), true) - 6;
		}

		text(context, parts == null ? message : parts[0], left, end, textY, end - left, active ? Theme.text() : Theme.muted(), false);
		// Genau dort, wo auch die Maus greift: Das Spiel rechnet mit 4 Pixeln Rand.
		int knob = x + 4 + (int) Math.round(Math.max(0, Math.min(1, value)) * (width - 8));
		int line = y + height - 5;
		context.fill(left, line, right, line + 2, Theme.off());
		context.fill(left, line, Math.max(left, Math.min(right, knob)), line + 2, active ? Theme.accent() : Theme.muted());
		int size = hovered ? 3 : 2;
		knob = Math.max(left + 1, Math.min(right - 1, knob));
		Ui.rounded(context, knob - size, line + 1 - size, knob + size, line + 1 + size, size, 0xFFFFFFFF);
	}

	/** Das Spiel baut "Name: Wert" zu einem Text zusammen. */
	static String[] split(String message) {
		int colon = message.indexOf(": ");
		return colon <= 0 || colon + 2 >= message.length() ? null : new String[] {message.substring(0, colon), message.substring(colon + 2)};
	}

	/** Zu lange Texte werden erst kleiner und dann gekürzt. Gibt die linke Kante zurück. */
	private static int text(DrawContext context, String text, int left, int right, int y, int space, int color, boolean toRight) {
		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		double scale = Math.max(SMALLEST, Math.min(1, space / (double) Math.max(1, font.getWidth(text))));
		String shown = Controls.fit(text, (int) Math.ceil(space / scale));
		int width = (int) Math.ceil(font.getWidth(shown) * scale);
		int x = toRight ? right - width : left;
		context.getMatrices().pushMatrix();
		context.getMatrices().translate(x, (float) (y + 4 * (1 - scale)));
		context.getMatrices().scale((float) scale);
		Theme.write(context, font, shown, 0, 0, color);
		context.getMatrices().popMatrix();
		return x;
	}
}
