package de.gedxnken.styles;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/** Links alle Blöcke, Items und Sounds, rechts wie sie in jedem Texture Pack aussehen oder klingen. */
public final class PackScreen extends Fine {
	private static final int PAD = 8;
	private static final int ROW = 22;
	private static final int LIST = 124;
	private static final int TILE = 62;
	private static final int TILE_HEIGHT = 76;
	private static final int IMAGE = 48;
	private static final int GAP = 5;
	private static final int BUTTON = 18;
	private static final int NEW_PER_FRAME = 6;
	private static final int MAX_IMAGES = 500;

	private final String done = Lang.t("Fertig");
	private final String reset = Lang.t("alles zurücksetzen");

	/** Eine Kachel. id null heißt: nichts festlegen, es gilt die normale Reihenfolge der Packs. */
	private record Option(String id, String name, PackLibrary.Pack pack) {
	}

	/** Bleibt beim erneuten Öffnen erhalten. */
	private static String category = PackLibrary.CATEGORIES.get(0);
	private static String subjectKey;

	/** Stand beim letzten Laden ins Spiel; überlebt den Ausflug in den Pixel-Editor. */
	private static Map<String, String> loaded;
	/** Eine gemalte Textur hat sich geändert, auch wenn die Auswahl gleich geblieben ist. */
	static boolean painted;

	private final Map<String, String> before = loaded == null ? new TreeMap<>(StyleConfig.get().packStyles) : loaded;
	/** Löschen braucht zwei Klicks. */
	private boolean deleting;
	private final Map<String, Canvas> images = new HashMap<>();
	private final Map<String, BufferedImage> finished = new ConcurrentHashMap<>();
	private final Set<String> requested = new HashSet<>();
	private List<PackLibrary.Subject> seen;
	private List<PackLibrary.Subject> shown = List.of();
	private PackLibrary.Subject subject;
	private List<Option> options = List.of();
	private String playing;
	private String search = "";
	private double listScroll;
	private double tileScroll;
	private int uploads;
	private int mouseX;
	private int mouseY;
	private int left;
	private int top;
	private int right;
	private int bottom;

	public PackScreen(boolean sounds) {
		super(Text.literal("Texture Styles"));

		if (sounds != category.equals(PackLibrary.SOUNDS)) {
			category = sounds ? PackLibrary.SOUNDS : PackLibrary.CATEGORIES.get(0);
			subjectKey = null;
		}

		loaded = null;
		PackLibrary.load();
	}

	@Override
	protected void build() {
		// Auf großen Bildschirmen ist das Menü feiner, da passt mehr hinein.
		int panelWidth = Math.min((int) ((height > 480 ? 760 : 540) * StyleConfig.get().tune("style.size")), width - 12);
		int panelHeight = Math.min((int) ((height > 480 ? 450 : 320) * StyleConfig.get().tune("style.size")), height - 12);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		right = left + panelWidth;
		bottom = top + panelHeight;

		TextFieldWidget field = new TextFieldWidget(textRenderer, searchLeft() + 20, top + PAD + 5,
				doneLeft() - searchLeft() - 32, 10, Text.literal("Suche"));
		Theme.input(field);
		field.setMaxLength(40);
		field.setText(search);
		field.setChangedListener(text -> {
			search = text;
			listScroll = 0;
			filter();
		});
		addDrawableChild(field);
		setInitialFocus(field);
	}

	private int searchLeft() {
		return left + PAD + Math.max(LIST, 96) + PAD;
	}

	private int doneLeft() {
		return right - PAD - textRenderer.getWidth(done) - 18;
	}

	private int tabsY() {
		return top + PAD + 24;
	}

	private int contentTop() {
		return tabsY() + 20;
	}

	private int contentBottom() {
		return bottom - 20;
	}

	private int tilesLeft() {
		return left + PAD + LIST + PAD;
	}

	private int columns() {
		return Math.max(1, (right - PAD - 6 - tilesLeft() + GAP) / (TILE + GAP));
	}

	private int tileX(int index) {
		return tilesLeft() + index % columns() * (TILE + GAP);
	}

	private int tileY(int index) {
		return contentTop() + 14 + index / columns() * (TILE_HEIGHT + GAP) - (int) tileScroll;
	}

	private boolean over(int x, int y, int boxWidth, int boxHeight) {
		return mouseX >= x && mouseX < x + boxWidth && mouseY >= y && mouseY < y + boxHeight;
	}

	private boolean changed() {
		return painted || !before.equals(chosen());
	}

	private static Map<String, String> chosen() {
		return StyleConfig.get().packStyles;
	}

	private void filter() {
		if (seen == null) {
			return;
		}

		String[] words = search.toLowerCase(Locale.ROOT).trim().split("\\s+");
		List<PackLibrary.Subject> result = new ArrayList<>();

		for (PackLibrary.Subject entry : seen) {
			String text = (entry.name() + " " + entry.key().replace('_', ' ').replace('/', ' ')).toLowerCase(Locale.ROOT);
			// Texturen und Sounds bleiben getrennt, sonst sucht man über alle Reiter.
			boolean matches = search.isBlank() ? entry.category().equals(category)
					: entry.sound() == category.equals(PackLibrary.SOUNDS);

			for (String word : words) {
				matches &= text.contains(word);
			}

			if (matches) {
				result.add(entry);
			}
		}

		shown = result;
		PackLibrary.Subject keep = result.stream().filter(entry -> entry.key().equals(subjectKey)).findFirst()
				.orElse(result.isEmpty() ? null : result.get(0));
		select(keep);
	}

	private void select(PackLibrary.Subject entry) {
		if (subject != entry) {
			tileScroll = 0;
		}

		subject = entry;
		List<Option> list = new ArrayList<>();

		if (entry != null) {
			subjectKey = entry.key();
			list.add(new Option(null, Lang.t("Standard"), PackLibrary.active(entry)));
			list.add(new Option(PackLibrary.VANILLA, "Minecraft", null));

			if (!entry.sound() && entry.packs().stream().noneMatch(pack -> pack.id().equals(PixelFiles.ID))) {
				list.add(new Option(PixelFiles.ID, Lang.t("Pixeln"), null));
			}

			for (PackLibrary.Pack pack : entry.packs()) {
				list.add(new Option(pack.id(), pack.name(), pack));
			}
		}

		options = list;
	}

	@Override
	protected void draw(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		uploads = 0;

		if (seen != PackLibrary.subjects()) {
			seen = PackLibrary.subjects();
			filter();
		}

		Theme.window(context, left, top, right, bottom);
		header(context);
		tabs(context);

		if (seen == null) {
			Theme.write(context, textRenderer, Lang.t("Lese deine Packs ..."), left + PAD + 2, contentTop() + 6, Theme.text());
		} else if (seen.isEmpty()) {
			Theme.write(context, textRenderer, Lang.t("Im Ordner resourcepacks liegt noch kein Pack."), left + PAD + 2,
					contentTop() + 6, Theme.text());
		} else {
			list(context);
			tiles(context);
		}

		footer(context);
		super.draw(context, mouseX, mouseY, delta);
	}

	private void header(DrawContext context) {
		Theme.colored(context, left + PAD, top + PAD, left + PAD + 20, top + PAD + 20, Theme.tileRadius(), Theme.accent());
		boolean sounds = category.equals(PackLibrary.SOUNDS);
		Ui.icon(context, sounds ? "music" : "layers", left + PAD + 4, top + PAD + 4, 12, Theme.onAccent());
		Theme.write(context, textRenderer, sounds ? "Sound Styles" : "Texture Styles", left + PAD + 26, top + PAD + 6,
				Theme.text());
		Theme.field(context, searchLeft(), top + PAD, doneLeft() - 6, top + PAD + 19);
		Ui.icon(context, "search", searchLeft() + 5, top + PAD + 4, 10, search.isEmpty() ? Theme.muted() : Theme.accent());

		if (search.isEmpty()) {
			Theme.write(context, textRenderer, Lang.t("Suchen"), searchLeft() + 22, top + PAD + 5, Theme.muted());
		}

		boolean changed = changed();
		boolean hovered = over(doneLeft(), top + PAD, right - PAD - doneLeft(), BUTTON + 1);
		Theme.colored(context, doneLeft(), top + PAD, right - PAD, top + PAD + BUTTON + 1, Theme.glass() ? 9 : 6,
				changed ? Theme.accent() : hovered ? Theme.off() : Theme.tile());
		Theme.label(context, textRenderer, done, doneLeft() + 9, top + PAD + 6, changed ? Theme.onAccent() : Theme.text(), !changed);
	}

	/** Abstand rechts und links vom Text eines Reiters; auf schmalen Fenstern rückt alles zusammen. */
	private int tabPad() {
		int text = PackLibrary.CATEGORIES.stream().map(Lang::t).mapToInt(textRenderer::getWidth).sum();
		int count = PackLibrary.CATEGORIES.size();
		return Math.max(2, Math.min(8, (right - left - 2 * PAD - text - 2 * count) / (2 * count)));
	}

	private void tabs(DrawContext context) {
		int x = left + PAD;

		for (String name : PackLibrary.CATEGORIES) {
			int end = x + textRenderer.getWidth(Lang.t(name)) + 2 * tabPad();
			boolean active = name.equals(category);

			if (active || over(x, tabsY(), end - x, 16)) {
				Theme.colored(context, x, tabsY(), end, tabsY() + 16, Theme.glass() ? 8 : 5, active ? Theme.accent() : Theme.tile());
			}

			Theme.label(context, textRenderer, Lang.t(name), x + tabPad(), tabsY() + 4, active ? Theme.onAccent() : Theme.muted(), !active);
			x = end + 2;
		}
	}

	private String tabAt() {
		int x = left + PAD;

		for (String name : PackLibrary.CATEGORIES) {
			int tabWidth = textRenderer.getWidth(Lang.t(name)) + 2 * tabPad();

			if (over(x, tabsY(), tabWidth, 16)) {
				return name;
			}

			x += tabWidth + 2;
		}

		return null;
	}

	private void list(DrawContext context) {
		int view = contentBottom() - contentTop();
		listScroll = Math.max(0, Math.min(listScroll, shown.size() * ROW - view));

		if (shown.isEmpty()) {
			Theme.write(context, textRenderer, Lang.t("Nichts gefunden."), left + PAD + 2, contentTop() + 6, Theme.muted());
			return;
		}

		context.enableScissor(left, contentTop(), left + PAD + LIST + 1, contentBottom());
		int hovered = rowAt();

		for (int i = (int) listScroll / ROW; i < shown.size(); i++) {
			int y = contentTop() + i * ROW - (int) listScroll;

			if (y >= contentBottom()) {
				break;
			}

			PackLibrary.Subject entry = shown.get(i);
			boolean active = entry == subject;
			boolean own = chosen().containsKey(entry.key());

			if (active || i == hovered) {
				Ui.rounded(context, left + PAD, y, left + PAD + LIST - 6, y + ROW - 1, 5, active ? Theme.cardHover() : Theme.card());
			}

			if (entry.sound()) {
				Ui.icon(context, "music", left + PAD + 6, y + 4, 12, own ? Theme.accent() : Theme.muted());
			} else {
				image(context, entry, current(entry), left + PAD + 3, y + 1, 18);
			}

			Theme.write(context, textRenderer, fit(entry.name(), LIST - 40), left + PAD + 25, y + 7,
					active ? Theme.text() : Theme.muted());

			if (own) {
				Ui.rounded(context, left + PAD + LIST - 13, y + 8, left + PAD + LIST - 9, y + 12, 2, Theme.accent());
			}
		}

		context.disableScissor();
		bar(context, left + PAD + LIST - 3, shown.size() * ROW, view, listScroll);
	}

	private void bar(DrawContext context, int x, int content, int view, double scroll) {
		if (content > view) {
			int size = Math.max(16, view * view / content);
			int y = contentTop() + (int) (scroll / (content - view) * (view - size));
			Ui.rounded(context, x, y, x + 3, y + size, 1, Theme.off());
		}
	}

	private int rowAt() {
		if (!over(left + PAD, contentTop(), LIST - 5, contentBottom() - contentTop())) {
			return -1;
		}

		int index = (mouseY - contentTop() + (int) listScroll) / ROW;
		return index < shown.size() ? index : -1;
	}

	/** Das Pack, aus dem der Eintrag gerade kommt. */
	private static PackLibrary.Pack current(PackLibrary.Subject entry) {
		String id = chosen().get(entry.key());

		if (id == null) {
			return PackLibrary.active(entry);
		}

		return entry.packs().stream().filter(pack -> pack.id().equals(id)).findFirst().orElse(null);
	}

	private void tiles(DrawContext context) {
		if (subject == null) {
			return;
		}

		int view = contentBottom() - contentTop();
		int content = 14 + (options.size() + columns() - 1) / columns() * (TILE_HEIGHT + GAP);
		tileScroll = Math.max(0, Math.min(tileScroll, content - view));
		context.enableScissor(tilesLeft() - 2, contentTop(), right, contentBottom());
		Theme.write(context, textRenderer, fit(subject.name(), right - PAD - tilesLeft() - 10), tilesLeft() + 1,
				contentTop() + 2 - (int) tileScroll, Theme.text());
		String id = chosen().get(subject.key());
		int hovered = tileAt();

		for (int i = 0; i < options.size(); i++) {
			int x = tileX(i);
			int y = tileY(i);

			if (y + TILE_HEIGHT < contentTop() || y >= contentBottom()) {
				continue;
			}

			Option option = options.get(i);
			boolean active = option.id == null ? id == null : option.id.equals(id);

			if (active) {
				Ui.rounded(context, x - 1, y - 1, x + TILE + 1, y + TILE_HEIGHT + 1, Theme.cardRadius() + 1, Theme.accent());
				Ui.rounded(context, x, y, x + TILE, y + TILE_HEIGHT, Theme.cardRadius(), Theme.picked());
			} else {
				Theme.card(context, x, y, x + TILE, y + TILE_HEIGHT, i == hovered ? Theme.cardHover() : Theme.card());
			}

			if (subject.sound()) {
				boolean loud = option.name.equals(playing);
				Theme.colored(context, x + 17, y + 14, x + 45, y + 42, 14, loud || i == hovered ? Theme.accent() : Theme.tile());
				Ui.icon(context, "play", x + 24, y + 21, 14, loud || i == hovered ? Theme.onAccent() : Theme.text());
			} else if (empty(option)) {
				Theme.colored(context, x + 17, y + 16, x + 45, y + 44, 14, i == hovered ? Theme.accent() : Theme.tile());
				Ui.icon(context, "pen", x + 24, y + 23, 14, i == hovered ? Theme.onAccent() : Theme.text());
			} else {
				image(context, subject, option.pack, x + (TILE - IMAGE) / 2, y + 6, IMAGE);

				if (i == hovered) {
					badge(context, "pen", x + TILE - 19, y + 3, false);

					if (own(option)) {
						badge(context, "trash", x + 3, y + 3, deleting);
					}
				}
			}

			String label = fit(option.name, TILE - 6);
			Theme.write(context, textRenderer, label, x + (TILE - textRenderer.getWidth(label) + 1) / 2, y + TILE_HEIGHT - 14,
					active ? Theme.text() : Theme.muted());
		}

		context.disableScissor();
		bar(context, right - 7, content, view, tileScroll);
	}

	private void badge(DrawContext context, String icon, int x, int y, boolean warn) {
		boolean hovered = over(x, y, 16, 16);
		Theme.colored(context, x, y, x + 16, y + 16, 5, warn ? 0xFFE5484D : hovered ? Theme.accent() : 0xF0303038);
		Ui.icon(context, icon, x + 3, y + 3, 10, hovered && !warn ? Theme.onAccent() : Theme.text());
	}

	private static boolean own(Option option) {
		return option.pack != null && option.pack.id().equals(PixelFiles.ID);
	}

	/** Die Kachel, mit der man eine eigene Textur anfängt. */
	private static boolean empty(Option option) {
		return PixelFiles.ID.equals(option.id) && option.pack == null;
	}

	private boolean overPen(int tile) {
		return tile >= 0 && !subject.sound() && !empty(options.get(tile)) && over(tileX(tile) + TILE - 19, tileY(tile) + 3, 16, 16);
	}

	private boolean overTrash(int tile) {
		return tile >= 0 && own(options.get(tile)) && over(tileX(tile) + 3, tileY(tile) + 3, 16, 16);
	}

	private boolean hasOwn() {
		return options.stream().anyMatch(PackScreen::own);
	}

	/** Der Editor geht wirklich auf; danach kommt ein neuer Bildschirm, der hier weitermacht. */
	void keep() {
		loaded = before;
	}

	private int tileAt() {
		if (subject != null && over(tilesLeft(), contentTop(), right - tilesLeft(), contentBottom() - contentTop())) {
			for (int i = 0; i < options.size(); i++) {
				if (over(tileX(i), tileY(i), TILE, TILE_HEIGHT)) {
					return i;
				}
			}
		}

		return -1;
	}

	/** Zeichnet das Bild oder fordert es an; bis es da ist, bleibt der Platz leer. */
	private void image(DrawContext context, PackLibrary.Subject entry, PackLibrary.Pack pack, int x, int y, int size) {
		String key = (pack == null ? PackLibrary.VANILLA : pack.id()) + "|" + entry.key();
		Canvas canvas = images.get(key);

		if (canvas == null) {
			BufferedImage image = finished.get(key);

			if (image != null && uploads < NEW_PER_FRAME) {
				uploads++;
				finished.remove(key);
				canvas = new Canvas(PackImages.SIZE, PackImages.SIZE, 0);
				canvas.paint(image::getRGB);
				images.put(key, canvas);
			} else if (image == null && requested.add(key)) {
				if (images.size() > MAX_IMAGES) {
					forget();
					requested.add(key);
				}

				PackLibrary.IO.execute(() -> {
					try {
						finished.put(key, PackImages.render(entry, pack));
					} catch (IOException | RuntimeException e) {
						GedxnkenStyles.LOGGER.warn("Bild nicht lesbar: " + key, e);
					}
				});
			}
		}

		if (canvas != null) {
			canvas.draw(context, x, y, size, size);
		}
	}

	private void forget() {
		images.values().forEach(Canvas::close);
		images.clear();
		requested.clear();
	}

	private void footer(DrawContext context) {
		int hovered = tileAt();
		String text;

		if (hovered >= 0) {
			Option option = options.get(hovered);
			text = overTrash(hovered) ? Lang.t(deleting ? "Noch ein Klick löscht deine Version" : "Deine Version löschen")
					: overPen(hovered) ? Lang.t(own(option) ? "Weiter pixeln" : hasOwn() ? "Als Vorlage nehmen, ersetzt deine eigene Version" : "Als Vorlage nehmen und selbst pixeln")
					: empty(option) ? Lang.t("Pixel-Editor öffnen")
					: option.id == null ? Lang.t("So wie deine Packs gerade sortiert sind") : option.name;
		} else if (seen == null) {
			text = "";
		} else {
			text = PackLibrary.packCount() + " Packs, " + chosen().size() + " " + Lang.t("eigene Styles")
					+ (!changed() ? "" : ". \"" + done + "\" " + Lang.t("lädt sie ins Spiel"));
		}

		Theme.write(context, textRenderer, fit(text, resetLeft() - left - PAD - 12), left + PAD + 2, bottom - 14,
				Theme.muted());

		if (!chosen().isEmpty()) {
			Theme.write(context, textRenderer, reset, resetLeft(), bottom - 14, overReset() ? Theme.text() : Theme.muted());
		}
	}

	private int resetLeft() {
		return right - PAD - 2 - textRenderer.getWidth(reset);
	}

	private boolean overReset() {
		return !chosen().isEmpty() && over(resetLeft() - 3, bottom - 18, right - resetLeft(), 16);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (super.mouseClicked(click, doubled)) {
			return true;
		}

		String tab = tabAt();
		int row = rowAt();
		int tile = tileAt();
		boolean sure = deleting && overTrash(tile);
		deleting = !sure && overTrash(tile);

		if (sure) {
			chosen().remove(subject.key(), PixelFiles.ID);
			painted = true;
			PixelFiles.delete(subject);
			forget();
			finished.clear();
			PackLibrary.load();
		} else if (deleting) {
			return true;
		} else if (overPen(tile)) {
			PixelFiles.edit(subject, options.get(tile).pack);
		} else if (tile >= 0 && empty(options.get(tile))) {
			PixelFiles.edit(subject, current(subject));
		} else if (tile >= 0 && !subject.sound() && click.button() == 1) {
			PixelFiles.edit(subject, options.get(tile).pack);
		} else if (over(doneLeft(), top + PAD, right - PAD - doneLeft(), BUTTON + 1)) {
			close();
		} else if (tab != null) {
			category = tab;
			listScroll = 0;
			filter();
		} else if (row >= 0) {
			select(shown.get(row));
		} else if (tile >= 0) {
			choose(options.get(tile), click.button() == 1);
		} else if (overReset()) {
			chosen().clear();
		} else {
			return false;
		}

		return true;
	}

	/** Bei Sounds hört man die Auswahl gleich; mit der rechten Taste nur zum Probehören. */
	private void choose(Option option, boolean listenOnly) {
		if (subject.sound()) {
			playing = option.name;
			SoundPreview.play(subject, option.pack);
		}

		if (listenOnly) {
			return;
		} else if (option.id == null) {
			chosen().remove(subject.key());
		} else {
			chosen().put(subject.key(), option.id);
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		// Die Grenzen setzen list() und tiles().
		if (mouseX < tilesLeft() - 3) {
			listScroll -= vertical * ROW * 2;
		} else {
			tileScroll -= vertical * 30;
		}

		return true;
	}

	@Override
	public void removed() {
		forget();
		SoundPreview.stop();
		PackLibrary.close();
	}

	@Override
	public void close() {
		StyleConfig.get().save();

		if (seen == null) {
			// Noch nicht eingelesen: Die Änderung bleibt für das nächste Öffnen stehen.
			loaded = before;
		} else if (changed()) {
			painted = false;
			PackBuilder.apply(seen);
		}

		MinecraftClient.getInstance().setScreen(Board.menu());
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	private String fit(String text, int maxWidth) {
		return textRenderer.getWidth(text) <= maxWidth ? text
				: textRenderer.trimToWidth(text, maxWidth - textRenderer.getWidth("...")) + "...";
	}
}
