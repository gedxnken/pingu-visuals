package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

/** Alle ausgewählten Items; ein Klick öffnet Farbe und Strahl von genau diesem Item. */
final class WantedScreen extends Fine {
	private static final int PAD = 10;
	private static final int HEADER = 36;
	private static final int CARD = 34;
	private static final int GAP = 5;
	private static final int COLUMN = 150;
	private static final int BUTTON = 104;

	private record Entry(ItemStack stack, String id, String name) {
	}

	private final Screen parent;
	private List<Entry> entries = List.of();
	private double scroll;
	private int mouseX;
	private int mouseY;
	private int left;
	private int top;
	private int right;
	private int bottom;

	WantedScreen(Screen parent) {
		super(Text.literal("Items"));
		this.parent = parent;
	}

	@Override
	protected void build() {
		double size = StyleConfig.get().tune("style.size");
		int panelWidth = Math.min((int) (StyleMenu.WIDTH * size), width - 12);
		int panelHeight = Math.min((int) (StyleMenu.HEIGHT * size), height - 12);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		right = left + panelWidth;
		bottom = top + panelHeight;
		List<Entry> found = new ArrayList<>();

		for (Item item : Registries.ITEM) {
			ItemStack stack = item.getDefaultStack();

			if (!stack.isEmpty() && StyleConfig.get().wantedItems.contains(DropLock.id(stack))) {
				found.add(new Entry(stack, DropLock.id(stack), stack.getName().getString()));
			}
		}

		entries = found;
	}

	private int columns() {
		return Math.max(1, (right - left - 2 * PAD - 6 + GAP) / (COLUMN + GAP));
	}

	private int cardWidth() {
		return (right - left - 2 * PAD - 6 - (columns() - 1) * GAP) / columns();
	}

	private int listTop() {
		return top + HEADER;
	}

	private int listBottom() {
		return bottom - 20;
	}

	private int cardX(int index) {
		return left + PAD + index % columns() * (cardWidth() + GAP);
	}

	private int cardY(int index) {
		return listTop() + index / columns() * (CARD + GAP) - (int) scroll;
	}

	private boolean over(int x, int y, int boxWidth, int boxHeight) {
		return mouseX >= x && mouseX < x + boxWidth && mouseY >= y && mouseY < y + boxHeight;
	}

	private boolean overBack() {
		return over(left + PAD - 2, top + PAD - 1, 22, 22);
	}

	private boolean overChoose() {
		return over(right - PAD - BUTTON, top + PAD, BUTTON, 20);
	}

	private int cardAt() {
		if (mouseY >= listTop() && mouseY < listBottom()) {
			for (int i = 0; i < entries.size(); i++) {
				if (over(cardX(i), cardY(i), cardWidth(), CARD)) {
					return i;
				}
			}
		}

		return -1;
	}

	@Override
	protected void draw(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		Theme.window(context, left, top, right, bottom);
		Ui.rounded(context, left + PAD - 1, top + PAD, left + PAD + 19, top + PAD + 20, 5, overBack() ? Theme.off() : Theme.tile());
		Ui.icon(context, "back", left + PAD + 4, top + PAD + 5, 10, Theme.text());
		Theme.write(context, textRenderer, Controls.fit(Lang.t("Aussehen je Item"), right - left - BUTTON - 60), left + PAD + 28, top + PAD + 6, Theme.text());
		Theme.colored(context, right - PAD - BUTTON, top + PAD, right - PAD, top + PAD + 20, 6, overChoose() ? Theme.off() : Theme.tile());
		String choose = Controls.fit(Lang.t("Items auswählen"), BUTTON - 8);
		Theme.write(context, textRenderer, choose, right - PAD - BUTTON / 2 - textRenderer.getWidth(choose) / 2, top + PAD + 6, Theme.text());
		int view = listBottom() - listTop();
		int content = (entries.size() + columns() - 1) / columns() * (CARD + GAP) - GAP;
		scroll = Math.max(0, Math.min(scroll, content - view));

		if (entries.isEmpty()) {
			Theme.write(context, textRenderer, Lang.t("Noch nichts gewählt."), left + PAD + 2, listTop() + 6, Theme.muted());
		}

		int hovered = cardAt();
		context.enableScissor(left, listTop(), right, listBottom());

		for (int i = 0; i < entries.size(); i++) {
			if (cardY(i) < listBottom() && cardY(i) + CARD > listTop()) {
				card(context, entries.get(i), cardX(i), cardY(i), i == hovered);
			}
		}

		context.disableScissor();

		if (content > view) {
			int size = Math.max(16, view * view / content);
			int y = listTop() + (int) (scroll / (content - view) * (view - size));
			Ui.rounded(context, right - PAD - 2, y, right - PAD, y + size, 1, Theme.off());
		}

		Theme.write(context, textRenderer, Controls.fit(Lang.t("Klick öffnet Farbe und Strahl von diesem Item"), right - left - 2 * PAD), left + PAD + 2, bottom - 14, Theme.muted());
		super.draw(context, mouseX, mouseY, delta);
	}

	private void card(DrawContext context, Entry entry, int x, int y, boolean hovered) {
		int end = x + cardWidth();
		int color = 0xFF000000 | ElytraFirst.color(entry.id);
		boolean own = ElytraFirst.hasOwnLook(entry.id);
		Theme.card(context, x, y, end, y + CARD, hovered ? Theme.cardHover() : Theme.card());
		Ui.rounded(context, x + 6, y + 6, x + 28, y + 28, 5, Theme.tile());
		context.drawItem(entry.stack, x + 9, y + 9);
		Theme.write(context, textRenderer, Controls.fit(entry.name, end - x - 58), x + 34, y + 8, Theme.text());
		String detail = !own ? Lang.t("wie alle") : ElytraFirst.beam(entry.id) ? ElytraFirst.height(entry.id) + " m, " + ElytraFirst.width(entry.id) + "%" : Lang.t("ohne Strahl");
		Theme.write(context, textRenderer, Controls.fit(detail, end - x - 58), x + 34, y + 19, Theme.muted());
		Ui.rounded(context, end - 20, y + 11, end - 8, y + 23, 6, color);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		int card = cardAt();

		if (overBack()) {
			close();
		} else if (overChoose()) {
			MinecraftClient.getInstance().setScreen(ItemPicker.wanted(this));
		} else if (card >= 0) {
			MinecraftClient.getInstance().setScreen(new PreviewScreen(this, MenuEntry.wanted(entries.get(card).id, entries.get(card).name)));
		} else {
			return super.mouseClicked(click, doubled);
		}

		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		scroll -= vertical * 30;
		return true;
	}

	@Override
	public void close() {
		MinecraftClient.getInstance().setScreen(parent);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
