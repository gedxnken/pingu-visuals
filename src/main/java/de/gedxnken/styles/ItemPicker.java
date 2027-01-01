package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

/** Alle Items zum Anklicken, für die Drop-Sperre und für die Markierung am Boden. */
public final class ItemPicker extends Screen {
	private static final int CELL = 22;
	private static final int PAD = 10;

	/** Texte der jeweiligen Auswahl. */
	private record Words(String clear, String only, String count, String help, String chosen, String none) {
	}

	private static final Words LOCK = new Words("alle entsperren", "nur gesperrte", "gesperrt", "Klick sperrt oder entsperrt ein Item. ESC geht zurück.", " ist gesperrt", "Noch nichts gesperrt.");
	private static final Words WANT = new Words("alle abwählen", "nur gewählte", "gewählt", "Klick wählt ein Item aus oder ab. ESC geht zurück.", " wird markiert", "Noch nichts gewählt.");

	private final Words words;
	private final Set<String> chosen;
	/** Null führt zurück ins Menü. */
	private final Screen parent;
	private final String clear;
	private final String onlyLockedLabel;

	private record Entry(ItemStack stack, String id, String name, String search) {
	}

	private final List<Entry> all = new ArrayList<>();
	private List<Entry> shown = List.of();
	private String search = "";
	private boolean onlyLocked;
	private double scroll;
	private int mouseX;
	private int mouseY;
	private int left;
	private int top;
	private int right;
	private int bottom;
	private int columns;

	static ItemPicker locked() {
		return new ItemPicker(LOCK, StyleConfig.get().lockedItems, null);
	}

	static ItemPicker wanted(Screen parent) {
		return new ItemPicker(WANT, StyleConfig.get().wantedItems, parent);
	}

	private ItemPicker(Words words, Set<String> chosen, Screen parent) {
		super(Text.literal("Items"));
		this.words = words;
		this.chosen = chosen;
		this.parent = parent;
		clear = Lang.t(words.clear);
		onlyLockedLabel = Lang.t(words.only);

		for (Item item : Registries.ITEM) {
			ItemStack stack = item.getDefaultStack();

			// Luft hat kein Bild und lässt sich nicht droppen.
			if (!stack.isEmpty()) {
				String id = DropLock.id(stack);
				String name = stack.getName().getString();
				all.add(new Entry(stack, id, name, (name + " " + id.replace('_', ' ')).toLowerCase(Locale.ROOT)));
			}
		}
	}

	@Override
	protected void init() {
		int panelWidth = Math.min(400, width - 12);
		int panelHeight = Math.min(250, height - 12);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		right = left + panelWidth;
		bottom = top + panelHeight;
		columns = Math.max(1, (panelWidth - 2 * PAD - 4) / CELL);

		TextFieldWidget field = new TextFieldWidget(textRenderer, left + PAD + 21, top + PAD + 6, panelWidth - 2 * PAD - 30,
				10, Text.literal("Suche"));
		Theme.input(field);
		field.setMaxLength(40);
		field.setText(search);
		field.setChangedListener(text -> {
			search = text;
			scroll = 0;
			filter();
		});
		addDrawableChild(field);
		setInitialFocus(field);
		filter();
	}

	private void filter() {
		String[] parts = search.toLowerCase(Locale.ROOT).trim().split("\\s+");
		List<Entry> result = new ArrayList<>();

		for (Entry entry : all) {
			boolean matches = !onlyLocked || locked(entry);

			for (String word : parts) {
				matches &= entry.search.contains(word);
			}

			if (matches) {
				result.add(entry);
			}
		}

		shown = result;
	}

	private boolean locked(Entry entry) {
		return chosen.contains(entry.id);
	}

	private int gridLeft() {
		return left + PAD + (right - left - 2 * PAD - 4 - columns * CELL) / 2;
	}

	private int gridTop() {
		return top + PAD + 40;
	}

	private int gridBottom() {
		return bottom - 22;
	}

	private int titleY() {
		return top + PAD + 27;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		Theme.window(context, left, top, right, bottom);
		Theme.field(context, left + PAD, top + PAD, right - PAD, top + PAD + 20);
		Ui.icon(context, "search", left + PAD + 6, top + PAD + 5, 10, search.isEmpty() ? Theme.muted() : Theme.accent());

		if (search.isEmpty()) {
			Theme.write(context, textRenderer, Lang.t("Item suchen"), left + PAD + 25, top + PAD + 6, Theme.muted());
		}

		Theme.write(context, textRenderer, chosen.size() + " " + Lang.t(words.count), left + PAD + 2, titleY(),
				Theme.muted());
		link(context, onlyLockedLabel, onlyLeft(), onlyLocked);
		link(context, clear, clearLeft(), false);
		grid(context);

		Entry hovered = entryAt();
		String help = hovered == null ? Lang.t(words.help)
				: hovered.name + (locked(hovered) ? Lang.t(words.chosen) : "");
		Theme.write(context, textRenderer, help, left + PAD + 2, bottom - 15, hovered == null ? Theme.muted() : Theme.text());
		super.render(context, mouseX, mouseY, delta);
	}

	private void link(DrawContext context, String label, int x, boolean active) {
		Theme.write(context, textRenderer, label, x, titleY(),
				active ? Theme.accent() : overLink(x, label) ? Theme.text() : Theme.muted());
	}

	private int clearLeft() {
		return right - PAD - 2 - textRenderer.getWidth(clear);
	}

	private int onlyLeft() {
		return clearLeft() - 12 - textRenderer.getWidth(onlyLockedLabel);
	}

	private boolean overLink(int x, String label) {
		return mouseY >= titleY() - 3 && mouseY < titleY() + 11 && mouseX >= x - 3
				&& mouseX < x + textRenderer.getWidth(label) + 3;
	}

	private void grid(DrawContext context) {
		int view = gridBottom() - gridTop();
		int content = (shown.size() + columns - 1) / columns * CELL;
		scroll = Math.max(0, Math.min(scroll, content - view));

		if (shown.isEmpty()) {
			Theme.write(context, textRenderer, onlyLocked ? Lang.t(words.none) : Lang.t("Kein Item gefunden."),
					left + PAD + 2, gridTop() + 6, Theme.text());
			return;
		}

		Entry hovered = entryAt();
		context.enableScissor(left, gridTop(), right, gridBottom());
		// Nur die sichtbaren Reihen, es gibt weit über tausend Items.
		int first = (int) scroll / CELL * columns;

		for (int i = first; i < shown.size(); i++) {
			int x = gridLeft() + i % columns * CELL;
			int y = gridTop() + i / columns * CELL - (int) scroll;

			if (y >= gridBottom()) {
				break;
			}

			Entry entry = shown.get(i);
			boolean locked = locked(entry);

			if (locked) {
				Ui.rounded(context, x, y, x + CELL - 2, y + CELL - 2, Theme.tileRadius(), Theme.accent());
				Ui.rounded(context, x + 1, y + 1, x + CELL - 3, y + CELL - 3, Theme.tileRadius() - 1, Theme.picked());
			} else {
				Ui.rounded(context, x, y, x + CELL - 2, y + CELL - 2, Theme.tileRadius(),
						entry == hovered ? Theme.cardHover() : Theme.card());
			}

			context.drawItem(entry.stack, x + 2, y + 2);
		}

		context.disableScissor();

		if (content > view) {
			int bar = Math.max(16, view * view / content);
			int y = gridTop() + (int) (scroll / (content - view) * (view - bar));
			Ui.rounded(context, right - 8, y, right - 4, y + bar, 2, Theme.off());
		}
	}

	private Entry entryAt() {
		int x = mouseX - gridLeft();
		int y = mouseY - gridTop();

		if (x < 0 || x >= columns * CELL || y < 0 || mouseY >= gridBottom()) {
			return null;
		}

		int index = (y + (int) scroll) / CELL * columns + x / CELL;
		return index < shown.size() ? shown.get(index) : null;
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (super.mouseClicked(click, doubled)) {
			return true;
		}

		Entry entry = entryAt();

		if (overLink(onlyLeft(), onlyLockedLabel)) {
			onlyLocked = !onlyLocked;
			scroll = 0;
			filter();
			return true;
		} else if (overLink(clearLeft(), clear)) {
			chosen.clear();
			filter();
		} else if (entry != null) {
			// Die Liste bleibt stehen, damit man einen Fehlklick gleich zurücknehmen kann.
			if (!chosen.remove(entry.id)) {
				chosen.add(entry.id);
			}
		} else {
			return false;
		}

		StyleConfig.get().save();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		// Die Grenzen setzt grid(), dort ist die Inhaltshöhe bekannt.
		scroll -= vertical * CELL;
		return true;
	}

	@Override
	public void close() {
		MinecraftClient.getInstance().setScreen(parent == null ? Board.menu() : parent);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
