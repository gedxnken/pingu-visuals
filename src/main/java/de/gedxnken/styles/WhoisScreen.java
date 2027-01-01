package de.gedxnken.styles;

import java.io.ByteArrayInputStream;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/** Frühere Namen, Skins und Capes eines Spielers. */
public final class WhoisScreen extends Fine {
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
	private static final int RED = 0xFFFF6B5E;
	private static final int PAD = 10;
	private static final int HEADER = 26;
	private static final int BUTTON = 18;
	private static final int NAME_ROW = 23;
	private static final int CARD_W = 62;
	private static final int CARD_H = 100;
	private static final int GAP = 4;
	private static final int IMAGE_W = 54;
	private static final int IMAGE_H = 76;
	private static final int ENTER = 257;
	private static final int NUMPAD_ENTER = 335;

	private static int nextId;

	private final Map<String, Preview> previews = new HashMap<>();
	private String query;
	/** Zählt die Suchen, damit eine späte Antwort keine neuere überschreibt. */
	private int request;
	private boolean loading;
	private PlayerData data;
	private String error;
	private volatile boolean closed;
	private boolean showCapes;
	private double nameScroll;
	private double gridScroll;
	private TextFieldWidget field;
	private int mouseX;
	private int mouseY;
	private int left;
	private int top;
	private int right;
	private int bottom;

	/** Vorschaubild einer Karte. Wird erst geladen, wenn die Karte sichtbar ist. */
	private static final class Preview {
		boolean back;
		boolean failed;
		Identifier texture;
		int width;
		int height;
	}

	/** Ohne Namen öffnet sich nur das Suchfeld. */
	public WhoisScreen(String query) {
		super(Text.literal("Whois"));
		this.query = query;

		if (!query.isEmpty()) {
			search();
		}
	}

	private void search() {
		int number = ++request;
		String name = query;
		loading = true;
		data = null;
		error = null;
		nameScroll = 0;
		gridScroll = 0;
		clearPreviews();
		WhoisApi.EXECUTOR.execute(() -> {
			PlayerData loaded = null;
			String message = null;

			try {
				loaded = WhoisApi.lookup(name);
			} catch (WhoisApi.WhoisException e) {
				message = e.getMessage();
			}

			PlayerData result = loaded;
			String failure = message;
			GedxnkenStyles.onClientThread(() -> {
				if (number == request) {
					data = result;
					error = failure;
					loading = false;
				}
			});
		});
	}

	@Override
	protected void build() {
		closed = false;
		double size = StyleConfig.get().tune("style.size");
		int panelWidth = Math.min((int) (StyleMenu.WIDTH * size), width - 12);
		int panelHeight = Math.min((int) (StyleMenu.HEIGHT * size), height - 12);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		right = left + panelWidth;
		bottom = top + panelHeight;
		String typed = field == null ? query : field.getText();
		field = new TextFieldWidget(textRenderer, gridX() + 21, top + PAD + 6, right - PAD - gridX() - 28, 10, Text.literal("Name"));
		Theme.input(field);
		field.setMaxLength(25);
		field.setText(typed);
		addDrawableChild(field);
		setInitialFocus(field);
	}

	private int nameWidth() {
		return Math.max(96, Math.min(140, (right - left) / 3));
	}

	private int gridX() {
		return left + PAD + nameWidth() + PAD;
	}

	private int listTop() {
		return top + PAD + HEADER;
	}

	private int gridTop() {
		return listTop() + BUTTON + 5;
	}

	private int listBottom() {
		return bottom - PAD - BUTTON - 6;
	}

	private int buttonY() {
		return bottom - PAD - BUTTON;
	}

	private int half() {
		return (right - PAD - gridX() - GAP) / 2;
	}

	private boolean over(int x1, int y1, int x2, int y2) {
		return mouseX >= x1 && mouseX < x2 && mouseY >= y1 && mouseY < y2;
	}

	private List<PlayerData.TextureEntry> entries() {
		return showCapes ? data.capes() : data.skins();
	}

	private int columns() {
		return Math.max(1, (right - PAD - 5 - gridX() + GAP) / (CARD_W + GAP));
	}

	@Override
	protected void draw(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		Theme.window(context, left, top, right, bottom);
		Theme.write(context, textRenderer, Controls.fit(data == null ? "Whois" : data.name(), nameWidth()), left + PAD + 2, top + PAD + 6, Theme.text());
		Theme.field(context, gridX(), top + PAD, right - PAD, top + PAD + 20);
		Ui.icon(context, "search", gridX() + 6, top + PAD + 5, 10, field.getText().isEmpty() ? Theme.muted() : Theme.accent());

		if (field.getText().isEmpty()) {
			Theme.write(context, textRenderer, Controls.fit(Lang.t("Spielername, dann Enter"), right - PAD - gridX() - 30), gridX() + 23, top + PAD + 6, Theme.muted());
		}

		if (data == null) {
			String text = error != null ? error : loading ? Lang.t("Suche") + " " + query + " ..." : Lang.t("Zeigt frühere Namen, Skins und Capes.");
			text = Controls.fit(text, right - left - 2 * PAD);
			context.drawCenteredTextWithShadow(textRenderer, text, (left + right) / 2, (top + bottom) / 2, error != null ? RED : Theme.muted());
		} else {
			names(context);
			button(context, Lang.t("Skins") + " " + data.skins().size(), gridX(), listTop(), gridX() + half(), !showCapes);
			button(context, "Capes " + data.capes().size(), gridX() + half() + GAP, listTop(), right - PAD, showCapes);
			button(context, Lang.t("UUID kopieren"), left + PAD, buttonY(), left + PAD + nameWidth(), false);
			button(context, Lang.t("laby.net öffnen"), gridX(), buttonY(), gridX() + half(), false);
			Theme.write(context, textRenderer, Controls.fit(Lang.t("Klick dreht das Bild um"), half()), gridX() + half() + GAP + 6, buttonY() + 5, Theme.muted());
			cards(context);
		}

		super.draw(context, mouseX, mouseY, delta);
	}

	private void button(DrawContext context, String label, int x1, int y, int x2, boolean active) {
		boolean hovered = over(x1, y, x2, y + BUTTON);
		Theme.colored(context, x1, y, x2, y + BUTTON, Theme.glass() ? 8 : 5, active ? Theme.accent() : hovered ? Theme.off() : Theme.tile());
		String text = Controls.fit(label, x2 - x1 - 8);
		Theme.label(context, textRenderer, text, (x1 + x2 - textRenderer.getWidth(text) + 1) / 2, y + 5, active ? Theme.onAccent() : Theme.text(), !active);
	}

	private void names(DrawContext context) {
		int x = left + PAD;
		int end = x + nameWidth();
		int space = nameWidth() - 12;

		if (data.names().isEmpty()) {
			wrapped(context, data.namesError() == null ? Lang.t("Keine Namen bekannt") : data.namesError(), x + 2, listTop() + 4, space, data.namesError() == null ? Theme.muted() : RED);
			return;
		}

		int view = listBottom() - listTop();
		nameScroll = Math.max(0, Math.min(nameScroll, data.names().size() * NAME_ROW - view));
		context.enableScissor(x, listTop(), end, listBottom());

		for (int i = 0; i < data.names().size(); i++) {
			int y = listTop() + i * NAME_ROW - (int) nameScroll;

			if (y > listBottom() || y + NAME_ROW < listTop()) {
				continue;
			}

			PlayerData.NameEntry entry = data.names().get(i);
			String since;

			if (entry.changedAt() != null) {
				since = Lang.t(entry.accurate() ? "seit" : "seit etwa") + " " + date(entry.changedAt());
			} else {
				since = Lang.t(i == data.names().size() - 1 ? "erster bekannter Name" : "Datum unbekannt");
			}

			Theme.card(context, x, y, end, y + NAME_ROW - 2, Theme.card());
			Theme.write(context, textRenderer, Controls.fit(entry.name(), space), x + 6, y + 2, i == 0 ? Theme.accent() : Theme.text());
			Theme.write(context, textRenderer, Controls.fit(since, space), x + 6, y + 11, Theme.muted());
		}

		context.disableScissor();
	}

	private void cards(DrawContext context) {
		List<PlayerData.TextureEntry> entries = entries();

		if (entries.isEmpty()) {
			String reason = data.texturesError() != null ? data.texturesError() : Lang.t(showCapes ? "Keine Capes bekannt" : "Keine Skins bekannt");
			wrapped(context, reason, gridX() + 2, gridTop() + 4, right - PAD - gridX() - 4, data.texturesError() != null ? RED : Theme.muted());
			return;
		}

		int columns = columns();
		int rows = (entries.size() + columns - 1) / columns;
		int view = listBottom() - gridTop();
		int content = rows * (CARD_H + GAP) - GAP;
		gridScroll = Math.max(0, Math.min(gridScroll, content - view));
		int hovered = cardAt();
		context.enableScissor(gridX(), gridTop(), right - PAD, listBottom());

		for (int i = 0; i < entries.size(); i++) {
			int x = gridX() + i % columns * (CARD_W + GAP);
			int y = gridTop() + i / columns * (CARD_H + GAP) - (int) gridScroll;

			if (y <= listBottom() && y + CARD_H >= gridTop()) {
				card(context, entries.get(i), x, y, i == hovered);
			}
		}

		context.disableScissor();

		if (content > view) {
			int size = Math.max(16, view * view / content);
			int y = gridTop() + (int) (gridScroll / (content - view) * (view - size));
			Ui.rounded(context, right - PAD - 2, y, right - PAD, y + size, 1, Theme.off());
		}
	}

	private void card(DrawContext context, PlayerData.TextureEntry entry, int x, int y, boolean hovered) {
		if (entry.active()) {
			Ui.rounded(context, x, y, x + CARD_W, y + CARD_H, Theme.cardRadius(), Theme.accent());
			Ui.rounded(context, x + 1, y + 1, x + CARD_W - 1, y + CARD_H - 1, Theme.cardRadius() - 1, Theme.picked());
		} else {
			Theme.card(context, x, y, x + CARD_W, y + CARD_H, hovered ? Theme.cardHover() : Theme.card());
		}

		Preview preview = preview(entry);

		if (preview.texture != null) {
			context.drawTexture(RenderPipelines.GUI_TEXTURED, preview.texture, x + (CARD_W - IMAGE_W) / 2, y + 5, 0, 0,
					IMAGE_W, IMAGE_H, preview.width, preview.height, preview.width, preview.height);
		} else {
			context.drawCenteredTextWithShadow(textRenderer, preview.failed ? Lang.t("Fehler") : "...", x + CARD_W / 2, y + 38, preview.failed ? RED : Theme.muted());
		}

		String label = entry.active() ? Lang.t("Aktuell") : entry.lastSeen() == null ? "?" : date(entry.lastSeen());
		context.drawCenteredTextWithShadow(textRenderer, Controls.fit(label, CARD_W - 4), x + CARD_W / 2, y + CARD_H - 13, entry.active() ? Theme.accent() : Theme.muted());
	}

	/** Index der Karte unter der Maus oder -1. */
	private int cardAt() {
		if (data == null || !over(gridX(), gridTop(), right - PAD - 4, listBottom())) {
			return -1;
		}

		int column = (mouseX - gridX()) / (CARD_W + GAP);
		int contentY = mouseY - gridTop() + (int) gridScroll;

		if (column >= columns() || (mouseX - gridX()) % (CARD_W + GAP) >= CARD_W || contentY % (CARD_H + GAP) >= CARD_H) {
			return -1;
		}

		int index = contentY / (CARD_H + GAP) * columns() + column;
		return index < entries().size() ? index : -1;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (input.comp_4795() == ENTER || input.comp_4795() == NUMPAD_ENTER) {
			if (!field.getText().isBlank()) {
				query = field.getText().trim();
				search();
			}

			return true;
		}

		return super.keyPressed(input);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (super.mouseClicked(click, doubled)) {
			return true;
		} else if (data == null) {
			return false;
		}

		int index = cardAt();

		if (over(gridX(), listTop(), gridX() + half(), listTop() + BUTTON)) {
			show(false);
		} else if (over(gridX() + half() + GAP, listTop(), right - PAD, listTop() + BUTTON)) {
			show(true);
		} else if (over(left + PAD, buttonY(), left + PAD + nameWidth(), buttonY() + BUTTON)) {
			MinecraftClient.getInstance().keyboard.setClipboard(data.uuid());
		} else if (over(gridX(), buttonY(), gridX() + half(), buttonY() + BUTTON)) {
			Util.getOperatingSystem().open("https://laby.net/@" + data.name());
		} else if (index >= 0) {
			// Umdrehen; nach einem Ladefehler ist der Klick zugleich ein neuer Versuch.
			PlayerData.TextureEntry entry = entries().get(index);
			Preview old = preview(entry);

			if (old.texture != null || old.failed) {
				release(old);
				previews.put(key(entry), load(entry, old.failed ? old.back : !old.back));
			}
		} else {
			return false;
		}

		return true;
	}

	private void show(boolean capes) {
		showCapes = capes;
		gridScroll = 0;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		// Die Grenzen setzen names() und cards(), dort ist die Inhaltshöhe bekannt.
		if (x < gridX()) {
			nameScroll -= vertical * NAME_ROW;
		} else {
			gridScroll -= vertical * 36;
		}

		return true;
	}

	private static String key(PlayerData.TextureEntry entry) {
		return entry.kind() + "/" + entry.hash();
	}

	private Preview preview(PlayerData.TextureEntry entry) {
		// Capes sieht man von hinten, Skins von vorne.
		return previews.computeIfAbsent(key(entry), id -> load(entry, !entry.isSkin()));
	}

	private Preview load(PlayerData.TextureEntry entry, boolean back) {
		Preview preview = new Preview();
		preview.back = back;
		int scale = Math.max(1, Math.min(8, MinecraftClient.getInstance().getWindow().getScaleFactor()));

		WhoisApi.EXECUTOR.execute(() -> {
			if (closed) {
				return;
			}

			try {
				byte[] png = WhoisApi.renderImage(entry, back, IMAGE_W * scale, IMAGE_H * scale);
				NativeImage image = NativeImage.read(new ByteArrayInputStream(png));
				GedxnkenStyles.onClientThread(() -> upload(entry, preview, image));
			} catch (Exception e) {
				GedxnkenStyles.onClientThread(() -> preview.failed = true);
			}
		});

		return preview;
	}

	private void upload(PlayerData.TextureEntry entry, Preview preview, NativeImage image) {
		if (closed || previews.get(key(entry)) != preview) {
			image.close();
			return;
		}

		preview.width = image.getWidth();
		preview.height = image.getHeight();
		Identifier id = Identifier.of("gedxnkenstyles", "whois/" + nextId++);
		MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "whois", image));
		preview.texture = id;
	}

	private static void release(Preview preview) {
		if (preview.texture != null) {
			MinecraftClient.getInstance().getTextureManager().destroyTexture(preview.texture);
			preview.texture = null;
		}
	}

	private void clearPreviews() {
		previews.values().forEach(WhoisScreen::release);
		previews.clear();
	}

	@Override
	public void removed() {
		closed = true;
		clearPreviews();
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	private void wrapped(DrawContext context, String text, int x, int y, int maxWidth, int color) {
		String line = "";

		for (String word : text.split(" ")) {
			String longer = line.isEmpty() ? word : line + " " + word;

			if (!line.isEmpty() && textRenderer.getWidth(longer) > maxWidth) {
				Theme.write(context, textRenderer, line, x, y, color);
				y += 11;
				longer = word;
			}

			line = longer;
		}

		Theme.write(context, textRenderer, line, x, y, color);
	}

	private static String date(OffsetDateTime time) {
		return DATE.format(time.atZoneSameInstant(ZoneId.systemDefault()));
	}
}
