package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;

/** Das Mod-Menü: links die Kategorien, rechts eine Karte pro Modul. Einstellungen liegen auf der Seite des Moduls. */
public final class StyleMenu extends Fine {
	/** Größe der Fenster bei 100%. */
	static final int WIDTH = 700;
	static final int HEIGHT = 420;
	private static final int SIDEBAR = 96;
	private static final int PAD = 10;
	private static final int HEADER = 36;
	private static final int DESIGN = 19;
	/** Kopfzeile einer Karte, eine Textzeile und der Rand unten. */
	private static final int CARD_HEAD = 25;
	private static final int LINE = 11;
	private static final int CARD_END = 7;
	private static final int TEXT_LEFT = 33;
	private static final int COLUMN = 158;
	private static final int GAP = 5;
	private static final int HEADING = 17;
	private static final int FOOTER = 19;
	private static final int SEARCH = 116;
	private static final String ALL = MenuEntry.CATEGORIES.get(0);

	/** Bleiben beim erneuten Öffnen erhalten. */
	private static String category = ALL;
	private static double scroll;

	/** Karte oder Überschrift an ihrem Platz, y zählt ab dem Anfang der Liste. */
	private record Placed(MenuEntry entry, String heading, int x, int y, int height, List<String> lines) {
	}

	private final List<MenuEntry> entries = MenuEntry.all();
	private final Controls controls = new Controls();
	private List<String> categories = MenuEntry.CATEGORIES;
	private List<Placed> layout = List.of();
	private int contentHeight;
	private int measured;
	private String search = "";
	private KeyBinding rebinding;
	private int mouseX;
	private int mouseY;
	private int left;
	private int top;
	private int right;
	private int bottom;

	public StyleMenu() {
		super(Text.literal("Pingu Visuals"));

		// Nach dem Schließen ist wieder der Code nötig.
		if (category.equals(MenuEntry.SECRET)) {
			category = ALL;
		}
	}

	/** Zeigt die geheime Kategorie, bis das Menü zugeht. */
	void unlock() {
		List<String> all = new ArrayList<>(MenuEntry.CATEGORIES);
		all.add(MenuEntry.SECRET);
		categories = all;
		category = MenuEntry.SECRET;
		search = "";
		scroll = 0;
	}

	@Override
	protected void build() {
		double size = StyleConfig.get().tune("style.size");
		int panelWidth = Math.min((int) (WIDTH * size), width - 12);
		int panelHeight = Math.min((int) (HEIGHT * size), height - 12);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		right = left + panelWidth;
		bottom = top + panelHeight;

		TextFieldWidget field = new TextFieldWidget(textRenderer, right - PAD - SEARCH + 20, top + PAD + 5, SEARCH - 26, 10,
				Text.literal("Suche"));
		Theme.input(field);
		field.setMaxLength(40);
		field.setText(search);
		field.setChangedListener(text -> {
			search = text;
			scroll = 0;
			arrange();
		});
		addDrawableChild(field);
		setInitialFocus(field);
		arrange();
	}

	private int listLeft() {
		return left + SIDEBAR + PAD;
	}

	private int listTop() {
		return top + HEADER;
	}

	private int listBottom() {
		return bottom - FOOTER;
	}

	private int columns() {
		return Theme.look().layout == 3 ? 1 : Math.max(1, Math.min(3, (right - PAD - listLeft() + GAP) / (COLUMN + GAP)));
	}

	private int cardWidth() {
		return (right - PAD - listLeft() - (columns() - 1) * GAP) / columns();
	}

	/** Verteilt die Karten, jede Reihe so hoch wie ihr längster Text. "Alle" bekommt eine Überschrift pro Kategorie. */
	private void arrange() {
		List<Placed> result = new ArrayList<>();
		boolean headings = search.isBlank() && category.equals(ALL);
		String group = null;
		List<MenuEntry> row = new ArrayList<>();
		int y = 0;

		for (MenuEntry entry : entries) {
			if (entry.category().equals(MenuEntry.SECRET) && !(category.equals(MenuEntry.SECRET) && search.isBlank())) {
				continue;
			}

			// Die Suche geht immer über alle Kategorien.
			if (!(search.isBlank() ? headings || category.equals(entry.category()) : entry.matches(search))) {
				continue;
			}

			boolean heading = headings && !entry.category().equals(group);

			if (heading || row.size() == columns()) {
				y = finish(result, row, y);
			}

			if (heading) {
				y += group == null ? 0 : 5;
				group = entry.category();
				result.add(new Placed(null, group, listLeft(), y, HEADING, List.of()));
				y += HEADING;
			}

			row.add(entry);
		}

		contentHeight = finish(result, row, y) - GAP;
		layout = result;
		measured = measure();
	}

	private int finish(List<Placed> result, List<MenuEntry> row, int y) {
		if (row.isEmpty()) {
			return y;
		}

		List<List<String>> texts = new ArrayList<>();
		boolean words = words();
		int most = 1;

		for (MenuEntry entry : row) {
			List<String> lines = words ? Controls.wrap(entry.help(), cardWidth() - TEXT_LEFT - 8) : List.of();
			texts.add(lines);
			most = Math.max(most, lines.size() + (value(entry).isEmpty() ? 0 : 1));
		}

		int height = words ? CARD_HEAD + most * LINE + CARD_END : 30;

		for (int i = 0; i < row.size(); i++) {
			result.add(new Placed(row.get(i), null, listLeft() + i * (cardWidth() + GAP), y, height, texts.get(i)));
		}

		row.clear();
		return y + height + GAP;
	}

	/** Ohne Beschreibung auf den Karten steht sie unten, sobald man auf eine zeigt. */
	private static boolean words() {
		return Theme.look().layout == 2;
	}

	/** Was gerade gewählt ist, bei Karten ohne Schalter. */
	static String value(MenuEntry entry) {
		return Lang.t(entry.control() instanceof MenuEntry.Action action ? action.label().get()
				: entry.control() instanceof MenuEntry.Page page ? page.label().get() : "");
	}

	/** Ändert sich mit Schrift und Sprache, dann passen die Umbrüche nicht mehr. */
	private int measure() {
		return (textRenderer.getWidth("Hamburgefonstiv 0123") * 2 + StyleConfig.get().language) * 4 + Theme.look().layout;
	}

	private boolean over(int x, int y, int boxWidth, int boxHeight) {
		return mouseX >= x && mouseX < x + boxWidth && mouseY >= y && mouseY < y + boxHeight;
	}

	private Placed cardAt() {
		if (over(listLeft(), listTop(), right - listLeft(), listBottom() - listTop())) {
			for (Placed placed : layout) {
				if (placed.entry != null && over(placed.x, screenY(placed), cardWidth(), placed.height)) {
					return placed;
				}
			}
		}

		return null;
	}

	private int screenY(Placed placed) {
		return listTop() + placed.y - (int) scroll;
	}

	@Override
	protected void draw(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		controls.frame(mouseX);

		if (measured != measure()) {
			arrange();
		}

		Theme.window(context, left, top, right, bottom);
		sidebar(context);
		header(context);
		cards(context);
		footer(context);
		// Zeichnet das Suchfeld über dem Panel.
		super.draw(context, mouseX, mouseY, delta);
	}

	private static void title(DrawContext context, String text, int x, int y, float scale, int color) {
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate(x, y);
		matrices.scale(scale);
		Theme.write(context, MinecraftClient.getInstance().textRenderer, text, 0, 0, color);
		matrices.popMatrix();
	}

	private void sidebar(DrawContext context) {
		Theme.sidebar(context, left, top, left + SIDEBAR, bottom);
		StyleConfig config = StyleConfig.get();

		if (config.enabled && config.name && config.nameTitle) {
			Matrix3x2fStack matrices = context.getMatrices();
			matrices.pushMatrix();
			matrices.translate(left + 13, top + 11);
			matrices.scale(1.5f);
			Names.title(context, "Pingu");
			matrices.popMatrix();
		} else {
			title(context, "Pingu", left + 13, top + 11, 1.5f, Theme.text());
		}

		int dot = left + 14 + (int) (textRenderer.getWidth("Pingu") * 1.5);
		Ui.rounded(context, dot, top + 18, dot + 4, top + 22, 2, Theme.second());

		Heads.menu(context, left + SIDEBAR - 26, top + 10, 16);

		for (int i = 0; i < categories.size(); i++) {
			String name = categories.get(i);
			int y = categoryY(i);
			int height = categoryStep() - 1;
			boolean active = search.isBlank() && name.equals(category);
			double shade = controls.animate("category/" + name, active ? 1 : categoryAt() == i ? 0.4 : 0);

			if (shade > 0.01) {
				Ui.rounded(context, left + 8, y, left + SIDEBAR - 5, y + height, 6, StyleConfig.argb(shade * 0.16, active ? Theme.accent() : Theme.text()));
			}

			if (active) {
				Ui.rounded(context, left + 8, y + 4, left + 10, y + height - 4, 1, Theme.accent());
			}

			int textY = y + (height - 8) / 2;
			Ui.icon(context, MenuEntry.categoryIcon(name), left + 13, y + (height - 11) / 2, 11, active ? Theme.accent() : Theme.muted());
			Theme.write(context, textRenderer, Lang.t(name), left + 30, textY, Controls.mix(Theme.muted(), Theme.text(), shade));
		}

		boolean on = StyleConfig.get().enabled;
		Theme.write(context, textRenderer, Lang.t(on ? "Aktiv" : "Aus"), left + 14, powerY() + 5,
				on || overPower() ? Theme.text() : Theme.muted());
		Controls.knob(context, left + SIDEBAR - 32, powerY() + 4, controls.animate("power", on ? 1 : 0));
	}

	private int powerY() {
		return bottom - PAD - 17;
	}

	private boolean overPower() {
		return over(left + 7, powerY(), SIDEBAR - 14, 18);
	}

	private int categoryY(int index) {
		return top + 35 + index * categoryStep();
	}

	/** Rückt auf kleinen Bildschirmen zusammen, damit alles über den Hauptschalter passt. */
	private int categoryStep() {
		return Math.min(19, (powerY() - top - 38) / categories.size());
	}

	private int categoryAt() {
		int index = Math.floorDiv(mouseY - categoryY(0), categoryStep());
		return mouseX >= left + 7 && mouseX < left + SIDEBAR - 7 && index >= 0 && index < categories.size() ? index : -1;
	}

	private void header(DrawContext context) {
		long found = layout.stream().filter(placed -> placed.entry != null).count();
		title(context, search.isBlank() ? Lang.t(category) : found + Lang.t(" Treffer"), listLeft(), top + PAD + 3, 1.5f, Theme.text());
		int x = right - PAD - SEARCH;
		boolean design = overDesign();
		Theme.colored(context, designX(), top + PAD, designX() + DESIGN, top + PAD + DESIGN, 6, design ? Theme.accent() : Theme.tile());
		Ui.icon(context, "palette", designX() + 4, top + PAD + 4, 11, design ? Theme.onAccent() : Theme.accent());
		Theme.field(context, x, top + PAD, right - PAD, top + PAD + 19);
		Ui.icon(context, "search", x + 6, top + PAD + 5, 9, search.isEmpty() ? Theme.muted() : Theme.accent());

		if (search.isEmpty()) {
			Theme.write(context, textRenderer, Lang.t("Suchen"), x + 22, top + PAD + 5, Theme.muted());
		}
	}

	private int designX() {
		return right - PAD - SEARCH - DESIGN - 5;
	}

	private boolean overDesign() {
		return over(designX(), top + PAD, DESIGN, DESIGN);
	}

	private void cards(DrawContext context) {
		int view = listBottom() - listTop();
		scroll = Math.max(0, Math.min(scroll, contentHeight - view));

		if (layout.isEmpty()) {
			Theme.write(context, textRenderer, Lang.t("Dazu gibt es nichts."), listLeft(), listTop() + 6, Theme.muted());
			return;
		}

		Placed hovered = cardAt();
		context.enableScissor(listLeft() - 1, listTop(), right, listBottom());

		for (Placed placed : layout) {
			int y = screenY(placed);

			if (y + placed.height <= listTop() || y >= listBottom()) {
				continue;
			} else if (placed.heading != null) {
				Ui.rounded(context, placed.x, y + 4, placed.x + 2, y + 12, 1, Theme.accent());
				Theme.write(context, textRenderer, Lang.t(placed.heading), placed.x + 6, y + 4, Theme.muted());
			} else {
				card(context, placed, y, placed == hovered);
			}
		}

		context.disableScissor();

		if (contentHeight > view) {
			int size = Math.max(16, view * view / contentHeight);
			int y = listTop() + (int) (scroll / (contentHeight - view) * (view - size));
			Ui.rounded(context, right - 6, y, right - 3, y + size, 1, Theme.off());
		}
	}

	private void card(DrawContext context, Placed placed, int y, boolean hovered) {
		MenuEntry entry = placed.entry;
		int x = placed.x;
		int end = x + cardWidth();
		int low = y + placed.height;
		boolean isToggle = entry.control() instanceof MenuEntry.Toggle;
		double hover = controls.animate("hover/" + entry.name(), hovered ? 1 : 0);
		double on = entry.control() instanceof MenuEntry.Toggle toggle ? controls.animate("toggle/" + entry.name(), toggle.value().getAsBoolean() ? 1 : 0) : 0;

		// Eingeschaltete Karten sind leicht eingefärbt, das sieht man auch ohne auf den Schalter zu schauen.
		Theme.card(context, x, y, end, low, Controls.mix(Controls.mix(Theme.card(), Theme.cardHover(), hover), Theme.chosen(), on), on);

		if (on > 0.99) {
			Theme.colored(context, x + 7, y + 6, x + 26, y + 25, Theme.tileRadius(), Theme.accent());
		} else {
			Ui.rounded(context, x + 7, y + 6, x + 26, y + 25, Theme.tileRadius(), isToggle ? Controls.mix(Theme.tile(), Theme.accent(), on) : Theme.tile());
		}

		Ui.icon(context, entry.icon(), x + 10, y + 9, 13, isToggle ? Controls.mix(Theme.muted(), Theme.onAccent(), on) : Theme.text());
		int textEnd = end - 8;

		if (isToggle) {
			Controls.knob(context, end - 28, y + 8, on);
			textEnd = end - 32;
		} else if (entry.control() instanceof MenuEntry.Key key) {
			textEnd = keyCap(context, key.binding(), end - 7, y - 2, hovered);
		} else {
			Ui.icon(context, "chevron", end - 16, y + 9, 9, hovered ? Theme.text() : Theme.muted());
			textEnd = end - 20;
		}

		if (entry.hasPage() && (words() || isToggle)) {
			// Zeigt: Hier gibt es mit Rechtsklick noch etwas einzustellen.
			int iconX = words() ? x + 11 : textEnd - 12;
			Ui.icon(context, "sliders", iconX, words() ? y + 29 : y + 10, 10, Controls.mix(Theme.muted(), Theme.text(), hover));
			textEnd -= words() ? 0 : 15;
		}

		String value = value(entry);

		if (!words() && !value.isEmpty()) {
			String small = Controls.fit(value, (textEnd - x - TEXT_LEFT) / 2);
			textEnd -= textRenderer.getWidth(small) + 3;
			Theme.write(context, textRenderer, small, textEnd, y + 11, Theme.accent());
			textEnd -= 4;
		}

		title(context, entry.title(), x + TEXT_LEFT, words() ? y + 9 : y + 11, textEnd - x - TEXT_LEFT);
		int line = y + CARD_HEAD;

		for (String text : placed.lines) {
			Theme.write(context, textRenderer, text, x + TEXT_LEFT, line, Theme.muted());
			line += LINE;
		}

		if (words() && !value.isEmpty()) {
			Theme.write(context, textRenderer, Controls.fit(value, end - 8 - x - TEXT_LEFT), x + TEXT_LEFT, line, Theme.accent());
		}
	}

	/** Lange Namen werden etwas kleiner statt abgeschnitten. */
	private void title(DrawContext context, String text, int x, int y, int space) {
		int wide = textRenderer.getWidth(text);

		if (wide <= space) {
			Theme.write(context, textRenderer, text, x, y, Theme.text());
			return;
		}

		float scale = Math.max(0.7f, (float) space / wide);
		title(context, Controls.fit(text, (int) (space / scale) + 1), x, y + Math.round(4 * (1 - scale)), scale, Theme.text());
	}

	private int keyCap(DrawContext context, KeyBinding binding, int end, int y, boolean hovered) {
		boolean waiting = rebinding == binding;
		String label = Controls.fit(waiting ? "..." : binding.getBoundKeyLocalizedText().getString(), 62);
		int width = Math.max(18, textRenderer.getWidth(label) + 10);
		int x = end - width;
		Theme.colored(context, x, y + 7, end, y + 23, 5, waiting ? Theme.accent() : hovered ? Theme.off() : Theme.tile());
		Theme.label(context, textRenderer, label, x + (width - textRenderer.getWidth(label) + 1) / 2, y + 11,
				waiting ? Theme.onAccent() : Theme.text(), !waiting);
		return x - 5;
	}

	private void footer(DrawContext context) {
		Placed hovered = cardAt();
		String text;

		if (rebinding != null) {
			text = "Taste drücken. ESC entfernt die Belegung.";
		} else if (overDesign()) {
			text = "Design: Farben, Form und Vorlagen";
		} else if (hovered != null && !words()) {
			text = hovered.entry.help();
		} else if (hovered != null) {
			MenuEntry entry = hovered.entry;
			String first = entry.control() instanceof MenuEntry.Toggle ? "Linksklick: an und aus" : entry.control() instanceof MenuEntry.Key ? "Linksklick: Taste ändern" : "Linksklick: öffnen";
			text = Lang.t(first) + (entry.hasPage() && !(entry.control() instanceof MenuEntry.Page) ? "     " + Lang.t("Rechtsklick: Einstellungen") : "");
		} else if (category.equals("Musik") && StyleConfig.get().spotifyNeeded()) {
			text = SpotifyWatcher.status();
		} else {
			text = "Klick schaltet um, Rechtsklick öffnet die Einstellungen";
		}

		Theme.write(context, textRenderer, Controls.fit(Lang.t(text), right - PAD - listLeft()), listLeft() + 1, bottom - 13, Theme.muted());
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (rebinding != null) {
			rebinding = null;
			return true;
		}

		if (super.mouseClicked(click, doubled)) {
			return true;
		}

		StyleConfig config = StyleConfig.get();
		Placed card = cardAt();

		if (card != null) {
			click(card, click.button());
		} else if (click.button() == 1) {
			return false;
		} else if (over(left + 10, top + 8, 52, 20)) {
			MinecraftClient.getInstance().setScreen(new CodeScreen(this, this::unlock));
		} else if (overDesign()) {
			MinecraftClient.getInstance().setScreen(new DesignScreen());
		} else if (overPower()) {
			config.enabled = !config.enabled;
		} else if (categoryAt() >= 0) {
			category = categories.get(categoryAt());
			clearChildren();
			search = "";
			scroll = 0;
			build();
		} else {
			return false;
		}

		config.save();
		arrange();
		return true;
	}

	private void click(Placed card, int button) {
		MenuEntry entry = card.entry;
		// Links schaltet immer, egal wo auf der Karte; rechts öffnet immer die Einstellungen.
		boolean page = button == 1 || entry.control() instanceof MenuEntry.Page;

		if (page && entry.hasPage()) {
			MinecraftClient.getInstance().setScreen(new PreviewScreen(this, entry));
		} else if (button == 1) {
			return;
		} else if (entry.control() instanceof MenuEntry.Toggle toggle) {
			toggle.change().accept(!toggle.value().getAsBoolean());
		} else if (entry.control() instanceof MenuEntry.Action action) {
			action.run().run();
		} else if (entry.control() instanceof MenuEntry.Key key) {
			rebinding = key.binding();
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		// Die Grenzen setzt cards(), dort ist die Inhaltshöhe bekannt.
		scroll -= vertical * 40;
		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (rebinding == null) {
			return super.keyPressed(input);
		}

		bind(rebinding, input);
		rebinding = null;
		return true;
	}

	/** Belegt eine Taste neu und merkt sie sich. */
	static void bind(KeyBinding binding, KeyInput input) {
		InputUtil.Key key = InputUtil.fromKeyCode(input);
		boolean remove = key.equals(InputUtil.fromTranslationKey("key.keyboard.escape"));
		binding.setBoundKey(remove ? InputUtil.UNKNOWN_KEY : key);
		KeyBinding.updateKeysByCode();

		if (binding == GedxnkenStyles.invseeKey) {
			StyleConfig.get().invseeKey = binding.getBoundKeyTranslationKey();
			StyleConfig.get().save();
		} else if (binding == GedxnkenStyles.spaceKey) {
			StyleConfig.get().spaceKey = binding.getBoundKeyTranslationKey();
			StyleConfig.get().save();
		} else if (GedxnkenStyles.EXTRA_KEYS.containsKey(binding)) {
			StyleConfig.get().extraKeys.put(GedxnkenStyles.EXTRA_KEYS.get(binding), binding.getBoundKeyTranslationKey());
			StyleConfig.get().save();
		}

		MinecraftClient.getInstance().options.write();
		Keys.store();
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
