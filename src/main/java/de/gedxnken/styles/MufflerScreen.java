package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;

/** Liste aller Sounds, jeder mit eigenem Lautstärkeregler. */
public final class MufflerScreen extends Fine {
	private static final int PAD = 10;
	private static final int ROW = 24;
	private static final int SIDEBAR = 92;
	private static final int TAB = 17;
	private static final int BAR = 96;
	private static final String RECENT = "Zuletzt";
	private static final String ALL = "Alle";
	private static final String CHANGED = "Geändert";

	/** Bleibt beim erneuten Öffnen erhalten. */
	private static String tab = RECENT;

	private final List<String> tabs = new ArrayList<>();
	private List<Muffler.Sound> shown = List.of();
	private String search = "";
	private double scroll;
	/** Was gerade gezogen wird: Kennung oder Gruppe. */
	private String dragged;
	private int mouseX;
	private int mouseY;
	private int left;
	private int top;
	private int right;
	private int bottom;

	public MufflerScreen() {
		super(Text.literal("Sound Muffler"));
		tabs.addAll(List.of(RECENT, CHANGED, ALL));
		tabs.addAll(Muffler.GROUPS);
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
		TextFieldWidget field = new TextFieldWidget(textRenderer, listLeft() + 21, top + PAD + 6, right - PAD - listLeft() - 28, 10, Text.literal("Suche"));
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
		List<Muffler.Sound> source;

		if (!search.isBlank() || tab.equals(ALL)) {
			source = Muffler.all();
		} else if (tab.equals(RECENT)) {
			source = Muffler.recent().stream().map(Muffler::sound).toList();
		} else if (tab.equals(CHANGED)) {
			source = StyleConfig.get().soundVolumes.keySet().stream().filter(key -> !key.startsWith("#")).map(Muffler::sound).toList();
		} else {
			source = Muffler.all().stream().filter(sound -> sound.group().equals(tab)).toList();
		}

		String[] words = search.toLowerCase(Locale.ROOT).trim().split("\\s+");
		List<Muffler.Sound> result = new ArrayList<>();

		for (Muffler.Sound sound : source) {
			String text = (sound.name() + " " + sound.id().replace('_', ' ').replace('.', ' ')).toLowerCase(Locale.ROOT);
			boolean matches = true;

			for (String word : words) {
				matches &= text.contains(word);
			}

			if (matches) {
				result.add(sound);
			}
		}

		shown = result;
	}

	private int listLeft() {
		return left + PAD + SIDEBAR + PAD;
	}

	/** Gruppen haben oben einen Regler für alles darin. */
	private boolean grouped() {
		return search.isBlank() && Muffler.GROUPS.contains(tab);
	}

	private int listTop() {
		return top + PAD + 26 + (grouped() ? ROW + 6 : 0);
	}

	private int listBottom() {
		return bottom - 22;
	}

	private int rowY(int index) {
		return listTop() + index * ROW - (int) scroll;
	}

	private int barLeft() {
		return right - PAD - 16 - BAR;
	}

	private boolean over(int x1, int y1, int x2, int y2) {
		return mouseX >= x1 && mouseX < x2 && mouseY >= y1 && mouseY < y2;
	}

	private int tabY(int index) {
		return top + PAD + 26 + index * TAB;
	}

	private int rowAt() {
		if (!over(listLeft(), listTop(), right - PAD - 6, listBottom())) {
			return -1;
		}

		int index = (mouseY - listTop() + (int) scroll) / ROW;
		return index < shown.size() ? index : -1;
	}

	@Override
	protected void draw(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;

		if (dragged != null) {
			// Rastet alle fünf Prozent ein.
			double part = Math.max(0, Math.min(1, (double) (mouseX - barLeft()) / BAR));
			Muffler.set(dragged, (int) Math.round(part * 20) * 5);
		}

		Theme.window(context, left, top, right, bottom);
		Theme.write(context, textRenderer, "Muffler", left + PAD + 2, top + PAD + 6, Theme.text());
		Theme.field(context, listLeft(), top + PAD, right - PAD, top + PAD + 20);
		Ui.icon(context, "search", listLeft() + 6, top + PAD + 5, 10, search.isEmpty() ? Theme.muted() : Theme.accent());

		if (search.isEmpty()) {
			Theme.write(context, textRenderer, Lang.t("Suchen"), listLeft() + 23, top + PAD + 6, Theme.muted());
		}

		for (int i = 0; i < tabs.size(); i++) {
			boolean active = search.isBlank() && tabs.get(i).equals(tab);

			if (active || over(left + PAD, tabY(i), left + PAD + SIDEBAR, tabY(i) + TAB - 1)) {
				Ui.rounded(context, left + PAD, tabY(i), left + PAD + SIDEBAR, tabY(i) + TAB - 1, 5, active ? Theme.cardHover() : Theme.card());
			}

			Theme.write(context, textRenderer, Controls.fit(Lang.t(tabs.get(i)), SIDEBAR - 12), left + PAD + 7, tabY(i) + 4, active ? Theme.text() : Theme.muted());
		}

		if (grouped()) {
			int y = top + PAD + 26;
			Theme.card(context, listLeft(), y, right - PAD - 6, y + ROW - 2, Theme.cardHover());
			Theme.write(context, textRenderer, Controls.fit(Lang.t("Alle in dieser Gruppe"), barLeft() - listLeft() - 44), listLeft() + 8, y + 7, Theme.text());
			bar(context, "#" + tab, y);
		}

		list(context);
		int row = rowAt();
		String help = row >= 0 ? shown.get(row).id() : Lang.t("Klick auf den Namen spielt den Sound ab, Rechtsklick setzt zurück");
		Theme.write(context, textRenderer, Controls.fit(help, right - left - 2 * PAD), left + PAD + 2, bottom - 15, Theme.muted());
		super.draw(context, mouseX, mouseY, delta);
	}

	private void list(DrawContext context) {
		int view = listBottom() - listTop();
		scroll = Math.max(0, Math.min(scroll, shown.size() * ROW - view));

		if (shown.isEmpty()) {
			String text = !search.isBlank() ? "Nichts gefunden." : tab.equals(CHANGED) ? "Noch nichts geändert." : "Noch nichts gehört.";
			Theme.write(context, textRenderer, Lang.t(text), listLeft() + 4, listTop() + 6, Theme.muted());
			return;
		}

		context.enableScissor(listLeft() - 1, listTop(), right, listBottom());
		int hovered = rowAt();

		for (int i = (int) scroll / ROW; i < shown.size() && rowY(i) < listBottom(); i++) {
			Muffler.Sound sound = shown.get(i);
			int y = rowY(i);
			Theme.card(context, listLeft(), y, right - PAD - 6, y + ROW - 2, i == hovered ? Theme.cardHover() : Theme.card());
			Ui.icon(context, "play", listLeft() + 6, y + 6, 10, i == hovered && mouseX < barLeft() - 36 ? Theme.accent() : Theme.muted());
			Theme.write(context, textRenderer, Controls.fit(sound.name(), barLeft() - listLeft() - 60), listLeft() + 21, y + 7, Theme.text());
			bar(context, sound.id(), y);
		}

		context.disableScissor();
		int content = shown.size() * ROW;

		if (content > view) {
			int size = Math.max(16, view * view / content);
			int y = listTop() + (int) (scroll / (content - view) * (view - size));
			Ui.rounded(context, right - PAD - 3, y, right - PAD, y + size, 1, Theme.off());
		}
	}

	private void bar(DrawContext context, String key, int y) {
		int volume = Muffler.volume(key);
		String label = volume == 0 ? Lang.t("aus") : volume + "%";
		int color = volume == 100 ? Theme.muted() : volume == 0 ? 0xFFFF6B5E : Theme.accent();
		Theme.write(context, textRenderer, label, barLeft() - 8 - textRenderer.getWidth(label), y + 7, color);
		int knob = barLeft() + Math.round(BAR * volume / 100f);
		Ui.rounded(context, barLeft(), y + 10, barLeft() + BAR, y + 12, 1, Theme.off());
		context.fill(barLeft(), y + 10, knob, y + 12, volume == 100 ? Theme.muted() : Theme.accent());
		Ui.rounded(context, knob - 3, y + 8, knob + 3, y + 14, 3, 0xFFFFFFFF);
	}

	/** Regler unter der Maus oder null. */
	private String barAt() {
		if (!over(barLeft() - 5, top, barLeft() + BAR + 5, bottom)) {
			return null;
		}

		if (grouped() && mouseY >= top + PAD + 26 && mouseY < top + PAD + 26 + ROW - 2) {
			return "#" + tab;
		}

		int row = rowAt();
		return row < 0 ? null : shown.get(row).id();
	}

	private void play(String id) {
		for (SoundEvent event : Registries.SOUND_EVENT) {
			if (id.equals(String.valueOf(Registries.SOUND_EVENT.getId(event)))) {
				MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(event, 1, 1));
				return;
			}
		}
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (super.mouseClicked(click, doubled)) {
			return true;
		}

		for (int i = 0; i < tabs.size(); i++) {
			if (over(left + PAD, tabY(i), left + PAD + SIDEBAR, tabY(i) + TAB)) {
				tab = tabs.get(i);
				search = "";
				scroll = 0;
				MinecraftClient.getInstance().setScreen(this);
				return true;
			}
		}

		String key = barAt();
		int row = rowAt();

		if (key != null) {
			if (click.button() == 1) {
				Muffler.set(key, 100);
			} else {
				dragged = key;
			}
		} else if (row >= 0) {
			if (click.button() == 1) {
				Muffler.set(shown.get(row).id(), 100);
			} else {
				play(shown.get(row).id());
			}
		} else {
			return false;
		}

		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragged != null) {
			dragged = null;
			StyleConfig.get().save();
		}

		return super.mouseReleased(click);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		scroll -= vertical * ROW;
		return true;
	}

	@Override
	public void close() {
		StyleConfig.get().save();
		MinecraftClient.getInstance().setScreen(Board.menu());
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
