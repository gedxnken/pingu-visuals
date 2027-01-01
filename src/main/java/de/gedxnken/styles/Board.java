package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;

/** Das Menü: links die Bereiche, rechts die Module dazu mit Zwischenüberschriften, oben die Suche über alles. */
final class Board extends Fine {
	private static final int WIDTH = 860;
	private static final int HEIGHT = 500;
	private static final int PAD = 12;
	private static final int BAR = 20;
	private static final int GAP = 6;
	private static final int ROW = 32;
	private static final int HEADING = 21;
	private static final int TILE = 48;
	private static final int FOOTER = 24;
	private static final int STEP = 23;
	private static final int RECENT = 6;
	private static final String START = "Start";
	private static final String ACTIVE = "Eingeschaltet";
	private static final int HEART = 0xFFFF5470;

	/** Bleiben beim erneuten Öffnen erhalten. */
	private static String page = START;
	private static double scroll;

	/** note steht statt der Beschreibung in der Zeile, zum Beispiel wo ein Suchtreffer steckt. */
	private record Row(MenuEntry entry, String note, int x, int y, int width) {
	}

	private record Heading(String text, int y) {
	}

	/** Große Kachel auf der Startseite, führt zu einem Bereich. */
	private record Tile(Sections.Section section, int x, int y, int width) {
	}

	private record Chip(String id, String icon, String label, int x, int y, int width) {
	}

	private record Place(String name, String icon, int count) {
	}

	private final List<MenuEntry> entries = MenuEntry.all();
	private final List<Sections.Section> sections = Sections.of(entries);
	private final Controls controls = new Controls();
	private final String version;
	private boolean unlocked;
	private List<Place> places = List.of();
	private List<Row> rows = List.of();
	private List<Heading> headings = List.of();
	private List<Tile> tiles = List.of();
	private List<Chip> footer = List.of();
	private int contentHeight;
	private int measured;
	private double shownScroll = scroll;
	private String search = "";
	private KeyBinding rebinding;
	private int mouseX;
	private int mouseY;
	private int left;
	private int top;
	private int right;
	private int bottom;

	Board() {
		super(Text.literal("Pingu Visuals"));
		version = version();

		// Nach dem Schließen ist wieder der Code nötig.
		if (page.equals(MenuEntry.SECRET)) {
			page = START;
		}
	}

	/** Das Menü in der Anordnung, die im Design-Fenster gewählt ist. */
	static Screen menu() {
		return Theme.look().layout == 0 ? new Board() : new StyleMenu();
	}

	private static String version() {
		return FabricLoader.getInstance().getModContainer("gedxnkenstyles").map(mod -> mod.getMetadata().getVersion().getFriendlyString().replaceFirst("\\+.*", "")).orElse("");
	}

	private void unlock() {
		unlocked = true;
		show(MenuEntry.SECRET);
	}

	private void show(String name) {
		page = name;
		search = "";
		scroll = 0;
		shownScroll = 0;
		clearChildren();
		build();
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

		TextFieldWidget field = new TextFieldWidget(textRenderer, searchLeft() + 21, top + PAD + 6, searchWidth() - 27, 10, Text.literal("Suche"));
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

	private boolean wide() {
		return right - left >= 620;
	}

	private int powerLeft() {
		return right - PAD - 20;
	}

	private int designWidth() {
		return wide() ? textRenderer.getWidth("Design") + 27 : BAR;
	}

	private int designLeft() {
		return powerLeft() - 10 - designWidth();
	}

	private int searchWidth() {
		return wide() ? 190 : 104;
	}

	private int searchLeft() {
		return designLeft() - 7 - searchWidth();
	}

	private int sideWidth() {
		return wide() ? 148 : 30;
	}

	private int listLeft() {
		return left + sideWidth() + PAD;
	}

	private int listRight() {
		return right - PAD - 4;
	}

	private int sideTop() {
		return top + PAD + BAR + 11;
	}

	private int step() {
		return Math.max(13, Math.min(STEP, (bottom - FOOTER - sideTop()) / Math.max(1, places.size())));
	}

	private int placeY(int i) {
		// Start, Eingeschaltet und Favoriten stehen etwas abgesetzt über den Bereichen.
		return sideTop() + i * step();
	}

	private int listTop() {
		return sideTop() + 24;
	}

	private int listBottom() {
		return bottom - FOOTER;
	}

	private int measure() {
		return (textRenderer.getWidth("Hamburgefonstiv 0123") * 2 + StyleConfig.get().language) * 31 + StyleConfig.get().favorites.size();
	}

	private static boolean active(MenuEntry entry) {
		return entry.control() instanceof MenuEntry.Toggle toggle && toggle.value().getAsBoolean();
	}

	private List<MenuEntry> open() {
		return entries.stream().filter(entry -> !entry.category().equals(MenuEntry.SECRET)).toList();
	}

	private MenuEntry named(String name) {
		return open().stream().filter(entry -> entry.name().equals(name)).findFirst().orElse(null);
	}

	private List<MenuEntry> named(Iterable<String> names) {
		List<MenuEntry> result = new ArrayList<>();
		names.forEach(name -> {
			MenuEntry entry = named(name);

			if (entry != null) {
				result.add(entry);
			}
		});
		return result;
	}

	private int columns() {
		return Math.max(1, Math.min(2, (listRight() - listLeft() + GAP) / (205 + GAP)));
	}

	private int columnWidth() {
		return (listRight() - listLeft() - (columns() - 1) * GAP) / columns();
	}

	private void arrange() {
		rows = new ArrayList<>();
		headings = new ArrayList<>();
		tiles = new ArrayList<>();
		places = new ArrayList<>();
		places.add(new Place(START, "grid", 0));
		places.add(new Place(ACTIVE, "power", (int) open().stream().filter(Board::active).count()));
		sections.forEach(section -> places.add(new Place(section.name(), section.icon(), section.count())));

		if (unlocked) {
			places.add(new Place(MenuEntry.SECRET, "lock", 0));
		}

		int y = 0;

		if (!search.isBlank()) {
			for (Search.Hit hit : Search.find(open(), search)) {
				String where = sections.stream().filter(section -> section.groups().stream().anyMatch(group -> group.entries().contains(hit.entry()))).map(section -> Lang.t(section.name())).findFirst().orElse("");
				y = add(List.of(hit.entry()), where + (hit.setting().isEmpty() ? ": " + hit.entry().help() : " > " + hit.setting()), y, rows.size() % columns());
			}

			y += rows.size() % columns() == 0 ? 0 : ROW + GAP;
		} else if (page.equals(START)) {
			y = start();
		} else if (page.equals(ACTIVE)) {
			for (Sections.Section section : sections) {
				y = group(section.name(), section.groups().stream().flatMap(group -> group.entries().stream()).filter(Board::active).toList(), y);
			}
		} else if (page.equals(MenuEntry.SECRET)) {
			y = group("", entries.stream().filter(entry -> entry.category().equals(MenuEntry.SECRET)).toList(), 0);
		} else {
			for (Sections.Section section : sections) {
				if (section.name().equals(page)) {
					for (Sections.Group group : section.groups()) {
						y = group(group.title(), group.entries(), y);
					}
				}
			}
		}

		contentHeight = y - GAP;
		footer = footer();
		measured = measure();
	}

	/** Setzt eine Reihe Module untereinander und gibt zurück, wo es weitergeht. column ist die erste Spalte. */
	private int add(List<MenuEntry> list, String note, int y, int column) {
		for (MenuEntry entry : list) {
			rows.add(new Row(entry, note, listLeft() + column * (columnWidth() + GAP), y, columnWidth()));
			column++;

			if (column == columns()) {
				column = 0;
				y += ROW + GAP;
			}
		}

		return y;
	}

	private int group(String title, List<MenuEntry> list, int y) {
		if (list.isEmpty()) {
			return y;
		} else if (!title.isEmpty()) {
			y += y == 0 ? 0 : 5;
			headings.add(new Heading(title, y));
			y += HEADING - 4;
		}

		int end = add(list, "", y, 0);
		return list.size() % columns() == 0 ? end : end + ROW + GAP;
	}

	private int start() {
		int across = listRight() - listLeft() >= 480 ? 3 : listRight() - listLeft() >= 290 ? 2 : 1;
		int width = (listRight() - listLeft() - (across - 1) * GAP) / across;
		int count = 0;

		for (Sections.Section section : sections) {
			tiles.add(new Tile(section, listLeft() + count % across * (width + GAP), count / across * (TILE + GAP), width));
			count++;
		}

		int y = (count + across - 1) / across * (TILE + GAP);
		y = group("Favoriten", named(StyleConfig.get().favorites), y);
		return group("Zuletzt benutzt", named(StyleConfig.get().recent), y);
	}

	private List<Chip> footer() {
		List<Chip> result = new ArrayList<>();
		int x = left + PAD;
		String[][] all = {{"hud", "move", "HUD verschieben"}, {"language", "globe", Lang.NAMES[StyleConfig.get().language]}};

		for (String[] one : all) {
			int chip = textRenderer.getWidth(Lang.t(one[2])) + 23;
			result.add(new Chip(one[0], one[1], Lang.t(one[2]), x, bottom - 20, chip));
			x += chip + 5;
		}

		return result;
	}

	private boolean over(int x, int y, int w, int h) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	private boolean overList() {
		return over(listLeft(), listTop(), right - listLeft(), listBottom() - listTop());
	}

	private int screenY(int y) {
		return listTop() + y - (int) Math.round(shownScroll);
	}

	private Row rowAt() {
		return !overList() ? null : rows.stream().filter(row -> over(row.x, screenY(row.y), row.width, ROW)).findFirst().orElse(null);
	}

	private Tile tileAt() {
		return !overList() ? null : tiles.stream().filter(tile -> over(tile.x, screenY(tile.y), tile.width, TILE)).findFirst().orElse(null);
	}

	private Place placeAt() {
		for (int i = 0; i < places.size(); i++) {
			if (over(left + 7, placeY(i), sideWidth() - 7, step())) {
				return places.get(i);
			}
		}

		return null;
	}

	private Chip chipAt() {
		return footer.stream().filter(chip -> over(chip.x, chip.y, chip.width, 15)).findFirst().orElse(null);
	}

	/** Rechts in der Zeile von außen nach innen: Schalter oder Pfeil, Einstellungen, Herz. */
	private static int gearLeft(Row row) {
		return row.x + row.width - (row.entry.control() instanceof MenuEntry.Toggle ? 46 : 32);
	}

	private static boolean gear(Row row) {
		return row.entry.hasPage() && row.entry.control() instanceof MenuEntry.Toggle;
	}

	private static int heartLeft(Row row) {
		return gear(row) ? gearLeft(row) - 17 : gearLeft(row);
	}

	private static boolean key(Row row) {
		return row.entry.control() instanceof MenuEntry.Key;
	}

	private boolean overHeart(Row row) {
		return !key(row) && over(heartLeft(row) - 2, screenY(row.y), 17, ROW);
	}

	private boolean overGear(Row row) {
		return gear(row) && over(gearLeft(row) - 2, screenY(row.y), 17, ROW);
	}

	private boolean overPower() {
		return over(powerLeft() - 4, top + PAD, 28, BAR);
	}

	private boolean overDesign() {
		return over(designLeft(), top + PAD, designWidth(), BAR);
	}

	private boolean overTitle() {
		return over(left + PAD - 2, top + PAD - 2, (int) (textRenderer.getWidth("Pingu") * 2f) + 4, 22);
	}

	@Override
	protected void draw(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		controls.frame(mouseX);

		if (measured != measure()) {
			arrange();
		}

		int view = listBottom() - listTop();
		scroll = Math.max(0, Math.min(scroll, contentHeight - view));
		shownScroll = controls.animate("scroll/" + page + search.isBlank(), scroll);

		if (Math.abs(shownScroll - scroll) < 0.5) {
			shownScroll = scroll;
		}

		Theme.window(context, left, top, right, bottom);
		header(context);
		side(context);
		title(context);
		list(context, view);
		foot(context);
		super.draw(context, mouseX, mouseY, delta);
	}

	private void header(DrawContext context) {
		StyleConfig config = StyleConfig.get();
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate(left + PAD, top + PAD + 2);
		matrices.scale(2);

		if (config.enabled && config.name && config.nameTitle) {
			Names.title(context, "Pingu");
		} else {
			Theme.write(context, textRenderer, "Pingu", 0, 0, Theme.text());
		}

		matrices.popMatrix();
		int x = left + PAD + textRenderer.getWidth("Pingu") * 2 + 6;

		if (config.heads && config.headsMenu && MinecraftClient.getInstance().player != null) {
			Heads.menu(context, x + 1, top + PAD + 2, 16);
			x += 25;
		}

		if (!version.isEmpty() && x + textRenderer.getWidth(version) + 12 < searchLeft() - 8) {
			int pill = textRenderer.getWidth(version) + 12;
			Theme.colored(context, x, top + PAD + 3, x + pill, top + PAD + 17, 5, Theme.accent());
			Theme.label(context, textRenderer, version, x + 6, top + PAD + 6, Theme.onAccent(), false);
			x += pill + 6;
		}

		String place = place();
		int pill = textRenderer.getWidth(place) + 20;

		if (!place.isEmpty() && x + pill < searchLeft() - 8) {
			Ui.rounded(context, x, top + PAD + 3, x + pill, top + PAD + 17, 5, Theme.tile());
			Ui.rounded(context, x + 6, top + PAD + 8, x + 10, top + PAD + 12, 2, 0xFF3DDC84);
			Theme.write(context, textRenderer, place, x + 14, top + PAD + 6, Theme.muted());
		}

		Theme.field(context, searchLeft(), top + PAD, searchLeft() + searchWidth(), top + PAD + BAR);
		Ui.icon(context, "search", searchLeft() + 7, top + PAD + 5, 10, search.isEmpty() ? Theme.muted() : Theme.accent());

		if (search.isEmpty()) {
			Theme.write(context, textRenderer, Controls.fit(Lang.t("Suchen"), searchWidth() - 28), searchLeft() + 23, top + PAD + 6, Theme.muted());
		}

		boolean design = overDesign();
		Theme.colored(context, designLeft(), top + PAD, designLeft() + designWidth(), top + PAD + BAR, 7, design ? Theme.second() : Theme.accent());
		Ui.icon(context, "palette", designLeft() + 5, top + PAD + 5, 10, Theme.onAccent());

		if (wide()) {
			Theme.label(context, textRenderer, "Design", designLeft() + 20, top + PAD + 6, Theme.onAccent(), false);
		}

		Controls.knob(context, powerLeft(), top + PAD + 5, controls.animate("power", config.enabled ? 1 : 0));
	}

	/** Wo man gerade spielt. */
	private static String place() {
		MinecraftClient client = MinecraftClient.getInstance();

		if (client.getCurrentServerEntry() != null) {
			String address = client.getCurrentServerEntry().address;
			return Controls.fit(Msgs.key(address), 110);
		}

		return client.world == null ? "" : Lang.t("Einzelspieler");
	}

	private void side(DrawContext context) {
		Place hovered = placeAt();

		for (int i = 0; i < places.size(); i++) {
			Place place = places.get(i);
			int y = placeY(i);
			int low = y + step() - 2;
			boolean active = search.isBlank() && place.name.equals(page);
			double shade = controls.animate("place/" + place.name, active ? 1 : place == hovered ? 0.45 : 0);

			if (shade > 0.01) {
				Ui.rounded(context, left + 8, y, left + sideWidth(), low, 6, StyleConfig.argb(shade * 0.17, active ? Theme.accent() : Theme.text()));
			}

			if (active) {
				Ui.rounded(context, left + 8, y + 4, left + 10, low - 4, 1, Theme.accent());
			}

			int middle = (y + low) / 2;
			Ui.icon(context, place.icon, left + 15, middle - 5, 11, active ? Theme.accent() : Theme.muted());

			if (!wide()) {
				continue;
			}

			String count = place.count > 0 ? Integer.toString(place.count) : "";
			int end = left + sideWidth() - 7 - textRenderer.getWidth(count);
			Theme.write(context, textRenderer, count, end, middle - 4, Theme.faint());
			Theme.write(context, textRenderer, Controls.fit(Lang.t(place.name), end - left - 36), left + 32, middle - 4, Controls.mix(Theme.muted(), Theme.text(), shade));
		}

		context.fill(left + sideWidth() + 5, sideTop(), left + sideWidth() + 6, listBottom(), 0x22000000 | Theme.text() & 0xFFFFFF);
	}

	private void title(DrawContext context) {
		String title;
		String help = "";

		if (!search.isBlank()) {
			title = rows.size() + Lang.t(" Treffer");
			help = Lang.t("Deutsch und Englisch, auch mit Tippfehlern");
		} else {
			title = Lang.t(page);
			help = page.equals(START) ? Lang.t("Wähl einen Bereich oder tipp einfach los") : page.equals(ACTIVE) ? Lang.t("Alles, was gerade an ist")
					: sections.stream().filter(section -> section.name().equals(page)).map(section -> Lang.t(section.help())).findFirst().orElse("");
		}

		int y = sideTop() + 3;
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate(listLeft(), y);
		matrices.scale(1.5f);
		Theme.write(context, textRenderer, title, 0, 0, Theme.text());
		matrices.popMatrix();
		int x = listLeft() + (int) (textRenderer.getWidth(title) * 1.5) + 10;
		Theme.write(context, textRenderer, Controls.fit(help, listRight() - x), x, y + 4, Theme.muted());
	}

	private void list(DrawContext context, int view) {
		if (rows.isEmpty() && tiles.isEmpty()) {
			Theme.write(context, textRenderer, Lang.t("Dazu gibt es nichts."), listLeft(), listTop() + 6, Theme.muted());
			return;
		}

		Row hovered = rowAt();
		Tile tile = tileAt();
		context.enableScissor(listLeft() - 1, listTop(), right, listBottom());

		for (Heading heading : headings) {
			int y = screenY(heading.y);

			if (y + HEADING > listTop() && y < listBottom()) {
				Theme.write(context, textRenderer, Lang.t(heading.text), listLeft() + 1, y + 4, Theme.accent());
			}
		}

		for (Tile one : tiles) {
			tile(context, one, screenY(one.y), one == tile);
		}

		for (Row row : rows) {
			int y = screenY(row.y);

			if (y + ROW > listTop() && y < listBottom()) {
				row(context, row, y, row == hovered);
			}
		}

		context.disableScissor();

		if (contentHeight > view) {
			int size = Math.max(18, view * view / contentHeight);
			int y = listTop() + (int) (shownScroll / (contentHeight - view) * (view - size));
			Ui.rounded(context, right - 9, y, right - 6, y + size, 1, Theme.off());
		}
	}

	private void tile(DrawContext context, Tile tile, int y, boolean hovered) {
		Sections.Section section = tile.section;
		double hover = controls.animate("tile/" + section.name(), hovered ? 1 : 0);
		int end = tile.x + tile.width;
		Theme.card(context, tile.x, y, end, y + TILE, Controls.mix(Theme.card(), Theme.cardHover(), hover), hover * 0.6);
		Theme.colored(context, tile.x + 9, y + 9, tile.x + 33, y + 33, 7, hovered ? Theme.accent() : Theme.tile());
		Ui.icon(context, section.icon(), tile.x + 14, y + 14, 14, hovered ? Theme.onAccent() : Theme.accent());
		int space = tile.width - 48;
		Theme.write(context, textRenderer, Controls.fit(Lang.t(section.name()), space), tile.x + 41, y + 9, Theme.text());
		List<String> lines = Controls.wrap(Lang.t(section.help()), space);

		for (int i = 0; i < Math.min(3, lines.size()); i++) {
			Theme.write(context, textRenderer, i == 2 && lines.size() > 3 ? Controls.fit(lines.get(i) + " " + lines.get(3), space) : lines.get(i), tile.x + 41, y + 21 + i * 10, Theme.muted());
		}
	}

	private void row(DrawContext context, Row row, int y, boolean hovered) {
		MenuEntry entry = row.entry;
		int x = row.x;
		int end = x + row.width;
		boolean isToggle = entry.control() instanceof MenuEntry.Toggle;
		double on = isToggle ? controls.animate("on/" + entry.name(), active(entry) ? 1 : 0) : 0;
		double hover = controls.animate("hover/" + entry.name(), hovered ? 1 : 0);
		Theme.card(context, x, y, end, y + ROW, Controls.mix(Controls.mix(Theme.card(), Theme.cardHover(), hover), Theme.chosen(), on * 0.45), on * 0.5);

		if (on > 0.99) {
			Theme.colored(context, x + 6, y + 6, x + 26, y + 26, Theme.tileRadius(), Theme.accent());
		} else {
			Ui.rounded(context, x + 6, y + 6, x + 26, y + 26, Theme.tileRadius(), Controls.mix(Theme.tile(), Theme.accent(), on));
		}

		Ui.icon(context, entry.icon(), x + 10, y + 10, 12, isToggle ? Controls.mix(Theme.muted(), Theme.onAccent(), on) : Theme.text());
		boolean favorite = StyleConfig.get().favorites.contains(entry.name());
		int textEnd;

		if (entry.control() instanceof MenuEntry.Key key) {
			textEnd = key(context, key.binding(), end - 7, y + 8) - 5;
		} else {
			if (isToggle) {
				Controls.knob(context, end - 27, y + 11, on);
			} else {
				Ui.icon(context, "chevron", end - 15, y + 11, 9, hovered ? Theme.text() : Theme.muted());
			}

			if (gear(row)) {
				Ui.icon(context, "sliders", gearLeft(row), y + 11, 11, overGear(row) ? Theme.accent() : Theme.muted());
			}

			if (hovered || favorite) {
				Ui.icon(context, favorite ? "heartfull" : "heart", heartLeft(row), y + 11, 10, favorite || overHeart(row) ? HEART : Theme.muted());
			}

			textEnd = heartLeft(row) - 5;
		}

		int space = textEnd - x - 33;
		Theme.write(context, textRenderer, Controls.fit(entry.title(), space), x + 33, y + 7, isToggle ? Controls.mix(Theme.muted(), Theme.text(), 0.45 + 0.55 * on) : Theme.text());
		Theme.write(context, textRenderer, Controls.fit(row.note.isEmpty() ? entry.help() : row.note, space), x + 33, y + 18, row.note.isEmpty() ? Theme.faint() : Theme.accent());
	}

	private int key(DrawContext context, KeyBinding binding, int end, int y) {
		boolean waiting = rebinding != null && rebinding == binding;
		String label = Controls.fit(waiting ? "..." : binding.getBoundKeyLocalizedText().getString(), 50);
		int cap = Math.max(18, textRenderer.getWidth(label) + 10);
		Theme.colored(context, end - cap, y, end, y + 16, 5, waiting ? Theme.accent() : Theme.tile());
		Theme.label(context, textRenderer, label, end - cap + (cap - textRenderer.getWidth(label) + 1) / 2, y + 4, waiting ? Theme.onAccent() : Theme.text(), !waiting);
		return end - cap;
	}

	private void foot(DrawContext context) {
		Chip hovered = chipAt();
		int x = left + PAD;

		for (Chip chip : footer) {
			Ui.rounded(context, chip.x, chip.y, chip.x + chip.width, chip.y + 15, 6, chip == hovered ? Theme.off() : Theme.tile());
			Ui.icon(context, chip.icon, chip.x + 6, chip.y + 3, 9, Theme.muted());
			Theme.write(context, textRenderer, chip.label, chip.x + 19, chip.y + 4, Theme.text());
			x = chip.x + chip.width + 10;
		}

		Theme.write(context, textRenderer, Controls.fit(help(), right - PAD - x), x, bottom - 16, Theme.muted());
	}

	private String help() {
		Row row = rowAt();

		if (rebinding != null) {
			return Lang.t("Taste drücken. ESC entfernt die Belegung.");
		} else if (overDesign()) {
			return Lang.t("Design: Farben, Form und Vorlagen");
		} else if (overPower()) {
			return Lang.t("Schaltet die ganze Mod an und aus");
		} else if (row != null && overHeart(row)) {
			return Lang.t(StyleConfig.get().favorites.contains(row.entry.name()) ? "Aus den Favoriten nehmen" : "Zu den Favoriten, die stehen auf der Startseite");
		} else if (row != null && overGear(row)) {
			return Lang.t("Einstellungen öffnen, geht auch mit Rechtsklick");
		} else if (row != null) {
			return row.entry.help();
		} else if (!wide() && placeAt() != null) {
			return Lang.t(placeAt().name);
		}

		return Lang.t("Klick schaltet um, Rechtsklick öffnet die Einstellungen");
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (rebinding != null) {
			rebinding = null;
			return true;
		} else if (super.mouseClicked(click, doubled)) {
			return true;
		}

		StyleConfig config = StyleConfig.get();
		Row row = rowAt();
		Tile tile = tileAt();
		Place place = placeAt();
		Chip chip = chipAt();

		if (row != null && click.button() == 0 && overHeart(row)) {
			if (!config.favorites.remove(row.entry.name())) {
				config.favorites.add(row.entry.name());
			}
		} else if (row != null) {
			used(row.entry);
			click(row.entry, overGear(row) ? 1 : click.button());
		} else if (click.button() != 0) {
			return false;
		} else if (tile != null) {
			show(tile.section.name());
		} else if (place != null) {
			show(place.name);
		} else if (overDesign()) {
			MinecraftClient.getInstance().setScreen(new DesignScreen());
		} else if (overPower()) {
			config.enabled = !config.enabled;
		} else if (overTitle()) {
			MinecraftClient.getInstance().setScreen(new CodeScreen(this, this::unlock));
		} else if (chip != null && chip.id.equals("hud")) {
			MinecraftClient.getInstance().setScreen(new HudEditor());
		} else if (chip != null) {
			config.language = 1 - config.language;
		} else {
			return false;
		}

		config.save();

		// Unter der Maus darf nichts wegrutschen, darum bleiben diese beiden Listen stehen, bis man die Seite wechselt.
		if (row == null || overHeart(row) || !(page.equals(START) || page.equals(ACTIVE)) || !search.isBlank()) {
			arrange();
		}

		return true;
	}

	private static void used(MenuEntry entry) {
		if (entry.category().equals(MenuEntry.SECRET)) {
			return;
		}

		List<String> recent = StyleConfig.get().recent;
		recent.remove(entry.name());
		recent.add(0, entry.name());

		while (recent.size() > RECENT) {
			recent.remove(recent.size() - 1);
		}
	}

	private void click(MenuEntry entry, int button) {
		// Links schaltet immer, rechts öffnet immer die Einstellungen.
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
		scroll -= vertical * 46;
		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (rebinding == null) {
			return super.keyPressed(input);
		}

		StyleMenu.bind(rebinding, input);
		rebinding = null;
		return true;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
