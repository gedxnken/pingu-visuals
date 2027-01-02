package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

/** Alle privaten Nachrichten auf diesem Server: links die Leute, rechts das Gespräch mit Antwortfeld. */
final class MsgScreen extends Screen {
	private static final int PAD = 10;
	private static final int ROW = 26;
	private static final int LINE = 10;
	private static final int FIELD = 20;
	private static final int MAX_MESSAGE = 200;

	/** Eine Sprechblase mit fertig umgebrochenem Text. */
	private record Bubble(List<String> lines, String time, boolean out, int width) {
		int height() {
			return lines.size() * LINE + 18;
		}
	}

	private TextFieldWidget field;
	private String typed = "";
	private String partner;
	private List<Bubble> bubbles = List.of();
	private int shownCount = -1;
	private double listScroll;
	/** Abstand vom Ende, damit neue Nachrichten unten sichtbar bleiben. */
	private double chatScroll;
	private boolean sure;
	private int left;
	private int top;
	private int right;
	private int bottom;
	private int mouseX;
	private int mouseY;

	MsgScreen() {
		super(Text.literal("MSG-Verlauf"));
		List<String> partners = Msgs.partners();
		partner = partners.isEmpty() ? null : partners.get(0);
	}

	@Override
	protected void init() {
		int panelWidth = Math.min(440, width - 12);
		int panelHeight = Math.min(270, height - 12);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		right = left + panelWidth;
		bottom = top + panelHeight;
		shownCount = -1;
		field = new TextFieldWidget(textRenderer, chatLeft() + 8, bottom - PAD - FIELD + 6, right - PAD - chatLeft() - 16, 10, Text.literal("Antwort"));
		Theme.input(field);
		field.setMaxLength(MAX_MESSAGE);
		field.setText(typed);
		field.setChangedListener(text -> typed = text);
		addDrawableChild(field);
		setInitialFocus(field);
	}

	private int listWidth() {
		return Math.max(90, Math.min(130, (right - left) / 3));
	}

	private int chatLeft() {
		return left + PAD + listWidth() + PAD;
	}

	private int listTop() {
		return top + PAD + 18;
	}

	private int listBottom() {
		return bottom - PAD - 16;
	}

	private String keepLabel() {
		return Lang.t(StyleConfig.get().msgHistory ? "Merken: an" : "Merken: aus");
	}

	private boolean overKeep() {
		return over(left + PAD, listBottom() + 2, left + PAD + listWidth(), bottom - PAD + 2);
	}

	private int chatTop() {
		return listTop();
	}

	private int chatBottom() {
		return bottom - PAD - FIELD - 6;
	}

	private boolean over(int x1, int y1, int x2, int y2) {
		return mouseX >= x1 && mouseX < x2 && mouseY >= y1 && mouseY < y2;
	}

	private void refresh() {
		List<Msgs.Message> messages = partner == null ? List.of() : Msgs.messages(partner);
		int count = messages.size() + (messages.isEmpty() ? 0 : (int) (messages.get(messages.size() - 1).time & 0xFFFFF) * 1000);

		if (count == shownCount) {
			return;
		}

		shownCount = count;
		int space = (right - PAD - chatLeft()) * 3 / 4 - 12;
		List<Bubble> result = new ArrayList<>();

		for (Msgs.Message message : messages) {
			List<String> lines = wrap(message.text, space);
			String time = Msgs.time(message.time);
			int widest = textRenderer.getWidth(time);

			for (String line : lines) {
				widest = Math.max(widest, textRenderer.getWidth(line));
			}

			result.add(new Bubble(lines, time, message.out, widest + 12));
		}

		bubbles = result;
	}

	private List<String> wrap(String text, int space) {
		List<String> lines = new ArrayList<>();
		String line = "";

		for (String word : text.split(" ")) {
			// Ein einzelnes zu langes Wort, zum Beispiel ein Link, wird mittendrin getrennt.
			while (textRenderer.getWidth(word) > space && word.length() > 1) {
				if (!line.isEmpty()) {
					lines.add(line);
					line = "";
				}

				int end = word.length() - 1;

				while (end > 1 && textRenderer.getWidth(word.substring(0, end)) > space) {
					end--;
				}

				lines.add(word.substring(0, end));
				word = word.substring(end);
			}

			String longer = line.isEmpty() ? word : line + " " + word;

			if (!line.isEmpty() && textRenderer.getWidth(longer) > space) {
				lines.add(line);
				longer = word;
			}

			line = longer;
		}

		if (!line.isEmpty() || lines.isEmpty()) {
			lines.add(line);
		}

		return lines;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		refresh();
		Theme.window(context, left, top, right, bottom);
		Theme.write(context, textRenderer, Lang.t("Nachrichten"), left + PAD + 2, top + PAD + 2, Theme.text());
		partners(context);
		Theme.write(context, textRenderer, Controls.fit(keepLabel(), listWidth() - 4), left + PAD + 2, bottom - PAD - 9, overKeep() ? Theme.text() : StyleConfig.get().msgHistory ? Theme.muted() : 0xFFFFB04D);

		if (partner == null) {
			String text = Controls.fit(Lang.t("Noch keine MSGs auf diesem Server."), right - PAD - chatLeft());
			Theme.write(context, textRenderer, text, chatLeft(), chatTop() + 6, Theme.muted());
		} else {
			Theme.write(context, textRenderer, partner, chatLeft() + 2, top + PAD + 2, Theme.accent());
			String delete = deleteLabel();
			Theme.write(context, textRenderer, delete, right - PAD - textRenderer.getWidth(delete), top + PAD + 2, sure ? 0xFFFF6B5E : overDelete() ? Theme.text() : Theme.muted());
			chat(context);
		}

		Theme.field(context, chatLeft(), bottom - PAD - FIELD, right - PAD, bottom - PAD);

		if (typed.isEmpty()) {
			String hint = partner == null ? Lang.t("Niemand ausgewählt") : Lang.t("Antwort, dann Enter");
			Theme.write(context, textRenderer, hint, chatLeft() + 11, bottom - PAD - FIELD + 6, Theme.muted());
		}

		super.render(context, mouseX, mouseY, delta);
	}

	private String deleteLabel() {
		return Lang.t(sure ? "Wirklich löschen?" : "Löschen");
	}

	private boolean overDelete() {
		return partner != null && over(right - PAD - textRenderer.getWidth(deleteLabel()) - 3, top + PAD - 2, right - PAD + 3, top + PAD + 13);
	}

	private void partners(DrawContext context) {
		List<String> partners = Msgs.partners();
		int x = left + PAD;
		int end = x + listWidth();
		int view = listBottom() - listTop();
		listScroll = Math.max(0, Math.min(listScroll, partners.size() * ROW - view));
		context.enableScissor(x, listTop(), end, listBottom());

		for (int i = 0; i < partners.size(); i++) {
			int y = listTop() + i * ROW - (int) listScroll;

			if (y > listBottom() || y + ROW < listTop()) {
				continue;
			}

			String name = partners.get(i);
			List<Msgs.Message> messages = Msgs.messages(name);
			boolean active = name.equals(partner);
			boolean hovered = over(x, Math.max(y, listTop()), end, Math.min(y + ROW - 2, listBottom()));
			Theme.card(context, x, y, end, y + ROW - 2, active ? Theme.tile() : hovered ? Theme.cardHover() : Theme.card());
			Theme.write(context, textRenderer, Controls.fit(name, listWidth() - 12), x + 6, y + 3, active ? Theme.accent() : Theme.text());

			if (!messages.isEmpty()) {
				Msgs.Message last = messages.get(messages.size() - 1);
				Theme.write(context, textRenderer, Controls.fit((last.out ? Lang.t("Du") + ": " : "") + last.text, listWidth() - 12), x + 6, y + 13, Theme.muted());
			}
		}

		context.disableScissor();
	}

	private void chat(DrawContext context) {
		int content = bubbles.stream().mapToInt(bubble -> bubble.height() + 4).sum();
		int view = chatBottom() - chatTop();
		chatScroll = Math.max(0, Math.min(chatScroll, content - view));
		// Wenige Nachrichten stehen oben, viele hängen am unteren Rand.
		int y = content <= view ? chatTop() : chatBottom() - content + (int) chatScroll;
		context.enableScissor(chatLeft(), chatTop(), right - PAD, chatBottom());

		for (Bubble bubble : bubbles) {
			if (y < chatBottom() && y + bubble.height() > chatTop()) {
				int x = bubble.out ? right - PAD - bubble.width : chatLeft();
				Ui.rounded(context, x, y, x + bubble.width, y + bubble.height(), 6, bubble.out ? 0xFF000000 | Controls.mix(Theme.look().back, Theme.accent(), 0.35) : Theme.tile());

				for (int i = 0; i < bubble.lines.size(); i++) {
					Theme.write(context, textRenderer, bubble.lines.get(i), x + 6, y + 4 + i * LINE, Theme.text());
				}

				Theme.write(context, textRenderer, bubble.time, x + 6, y + 5 + bubble.lines.size() * LINE, bubble.out ? 0xFFC9D3DA : Theme.muted());
			}

			y += bubble.height() + 4;
		}

		context.disableScissor();
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (overDelete()) {
			if (sure) {
				Msgs.delete(partner);
				List<String> partners = Msgs.partners();
				select(partners.isEmpty() ? null : partners.get(0));
			} else {
				sure = true;
			}

			return true;
		}

		if (overKeep()) {
			StyleConfig.get().msgHistory = !StyleConfig.get().msgHistory;
			StyleConfig.get().save();
			return true;
		}

		sure = false;
		List<String> partners = Msgs.partners();
		int index = (int) Math.floor((mouseY - listTop() + listScroll) / ROW);

		if (over(left + PAD, listTop(), left + PAD + listWidth(), listBottom()) && index >= 0 && index < partners.size()) {
			select(partners.get(index));
			return true;
		}

		return super.mouseClicked(click, doubled);
	}

	private void select(String name) {
		partner = name;
		shownCount = -1;
		chatScroll = 0;
		sure = false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (x < chatLeft()) {
			listScroll -= vertical * ROW;
		} else {
			chatScroll += vertical * 24;
		}

		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		InputUtil.Key key = InputUtil.fromKeyCode(input);

		if (key.equals(InputUtil.fromTranslationKey("key.keyboard.enter")) || key.equals(InputUtil.fromTranslationKey("key.keyboard.keypad.enter"))) {
			String text = typed.replace('\n', ' ').trim();
			MinecraftClient client = MinecraftClient.getInstance();

			if (partner != null && !text.isEmpty() && client.getNetworkHandler() != null) {
				// In den Verlauf kommt sie erst, wenn der Server sie bestätigt.
				client.getNetworkHandler().sendChatCommand(String.format(Locale.ROOT, "msg %s %s", partner, text));
				field.setText("");
				typed = "";
				chatScroll = 0;
			}

			return true;
		}

		return super.keyPressed(input);
	}

	@Override
	public void close() {
		MinecraftClient.getInstance().setScreen(Board.menu());
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
