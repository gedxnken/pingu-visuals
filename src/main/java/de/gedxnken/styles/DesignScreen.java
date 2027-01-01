package de.gedxnken.styles;

import java.awt.Color;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/** Hier stellt man das Aussehen ein: fertige Vorlagen, jede Farbe einzeln und die Form. Alles gilt sofort. */
final class DesignScreen extends Fine {
	private static final int PAD = 10;
	private static final int HEAD = 38;
	private static final int TABS = 18;
	private static final int GAP = 6;
	private static final int BUTTON = 20;
	private static final int STEP = Controls.SETTING_HEIGHT + 4;
	private static final int ROW = 24;
	private static final int HUE = 10;
	private static final int DOT = 11;
	private static final String[] NAMES = {"Vorlagen", "Farben", "Form"};
	private static final String[] TAB_ICONS = {"grid", "palette", "sliders"};
	private static final int[] DOTS = {0x5BC8FF, 0x3B6CFF, 0xB07CFF, 0xFF7AD9, 0xFF4F5E, 0xFF8A3D, 0xFFC53A, 0x3DDC97};

	/** Eine der fünf Farben, die man einzeln ändern kann. */
	private record Part(String name, String help, ToIntFunction<Look> read, java.util.function.ObjIntConsumer<Look> write) {
	}

	private static final List<Part> PARTS = List.of(
			new Part("Akzent", "Schalter, Knöpfe und alles, was aktiv ist", look -> look.accent, (look, rgb) -> look.accent = rgb),
			new Part("Zweite Farbe", "Das andere Ende der Verläufe", look -> look.second, (look, rgb) -> look.second = rgb),
			new Part("Hintergrund", "Die Fläche hinter allem", look -> look.back, (look, rgb) -> look.back = rgb),
			new Part("Karten", "Felder und Einträge auf dem Hintergrund", look -> look.card, (look, rgb) -> look.card = rgb),
			new Part("Schrift", "Grauer Text richtet sich danach", look -> look.text, (look, rgb) -> look.text = rgb));

	private enum Drag {
		NONE, SQUARE, HUE
	}

	private static int tab;

	private final Controls controls = new Controls();
	private final Random random = new Random();
	private final Look look = Theme.look();
	private final Look before = look.copy();
	private final List<MenuEntry> form = form();
	private final List<MenuEntry> options;
	private int part;
	private float hue;
	private float saturation;
	private float value;
	private Drag drag = Drag.NONE;
	private Canvas square;
	private Canvas hues;
	private float painted = -1;
	private TextFieldWidget hex;
	private boolean syncing;
	private double scroll;
	private int mouseX;
	private int mouseY;
	private int left;
	private int top;
	private int right;
	private int bottom;

	DesignScreen() {
		super(Text.literal("Design"));
		options = List.of(MenuEntry.option("Verlauf", "Zwei Farben gehen ineinander über", () -> look.gradient, on -> look.gradient = on),
				MenuEntry.option("Effekte mitfärben", "Der Akzent gilt auch für alle Effekte ohne eigene Farbe", () -> look.effects, on -> {
					look.effects = on;
					effects();
				}));
	}

	private List<MenuEntry> form() {
		StyleConfig config = StyleConfig.get();
		return List.of(
				choice("Ecken", "Wie rund alles ist", Look.CORNERS, look::corners, i -> look.round = Look.ROUND[i]),
				choice("Oberfläche", "Wie Karten und Knöpfe aussehen", Look.SURFACES, () -> look.surface, i -> look.surface = i),
				choice("Muster", "Liegt ganz schwach auf dem Hintergrund", Look.PATTERNS, () -> look.pattern, i -> look.pattern = i),
				choice("Menü", "Wie die Module angeordnet sind", Look.LAYOUTS, () -> look.layout, i -> look.layout = i),
				MenuEntry.slider("Rundung", "Genauer als die Auswahl bei Ecken", () -> look.round, i -> look.round = i, 0, 200, 5, "%", 100),
				MenuEntry.tune("style.alpha", "Deckkraft", "Wie durchsichtig die Fenster sind", 40, 100),
				MenuEntry.tune("style.size", "Menügröße", "Wie groß die Fenster sind", 80, 140),
				MenuEntry.option("Animationen", "Weiche Übergänge im Menü", () -> config.animations, on -> config.animations = on));
	}

	private static MenuEntry choice(String name, String help, String[] names, java.util.function.IntSupplier read, java.util.function.IntConsumer write) {
		return new MenuEntry("", name, help, "", new MenuEntry.Choice(names, read, write));
	}

	@Override
	protected void build() {
		release();
		double size = StyleConfig.get().tune("style.size");
		int panelWidth = Math.min((int) (760 * size), width - 12);
		int panelHeight = Math.min((int) (380 * size), height - 12);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		right = left + panelWidth;
		bottom = top + panelHeight;
		hex = null;
		read();

		if (tab == 1) {
			square = new Canvas(pickerWidth() * 2, squareHeight() * 2, 10);
			hues = new Canvas(pickerWidth() * 2, HUE * 2, 8);
			hues.paint((x, y) -> Color.HSBtoRGB((float) x / hues.width, 1, 1));
			painted = -1;
			hex = new TextFieldWidget(textRenderer, pickerLeft() + 26, hexY() + 5, pickerWidth() - 32, 10, Text.literal("Hex-Farbe"));
			Theme.input(hex);
			hex.setMaxLength(7);
			writeHex();
			hex.setChangedListener(this::readHex);
			addDrawableChild(hex);
		}
	}

	private void rebuild() {
		clearChildren();
		build();
	}

	private void release() {
		if (square != null) {
			square.close();
			hues.close();
			square = null;
			hues = null;
		}
	}

	private int bodyTop() {
		return top + HEAD + TABS + 8;
	}

	private int bodyBottom() {
		return bottom - PAD;
	}

	private int previewWidth() {
		return right - left < 430 ? 0 : Math.min(270, (right - left) * 36 / 100);
	}

	private int bodyRight() {
		return right - PAD - (previewWidth() == 0 ? 0 : previewWidth() + 12);
	}

	private int bodyWidth() {
		return bodyRight() - left - PAD;
	}

	private boolean over(int x, int y, int w, int h) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	private boolean overBody() {
		return over(left + PAD - 2, bodyTop() - 2, bodyWidth() + 4, bodyBottom() - bodyTop() + 4);
	}

	@Override
	protected void draw(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		controls.frame(mouseX);

		if (drag != Drag.NONE) {
			pick();
		}

		Theme.window(context, left, top, right, bottom);
		header(context);
		tabs(context);

		switch (tab) {
			case 0 -> presets(context);
			case 1 -> colors(context);
			default -> form(context);
		}

		if (previewWidth() > 0) {
			preview(context);
		}

		super.draw(context, mouseX, mouseY, delta);
	}

	private void square(DrawContext context, String icon, int x, int y) {
		boolean hovered = over(x, y, BUTTON, BUTTON);
		Theme.colored(context, x, y, x + BUTTON, y + BUTTON, 6, hovered ? Theme.accent() : Theme.tile());
		Ui.icon(context, icon, x + 5, y + 5, 10, hovered ? Theme.onAccent() : Theme.text());
	}

	private int diceX() {
		return right - PAD - 2 * BUTTON - 5;
	}

	private int undoX() {
		return right - PAD - BUTTON;
	}

	private void header(DrawContext context) {
		square(context, "back", left + PAD, top + PAD);
		square(context, "dice", diceX(), top + PAD);
		square(context, "undo", undoX(), top + PAD);
		int x = left + PAD + BUTTON + 9;
		String name = look.name();
		Theme.write(context, textRenderer, "Design", x, top + PAD + 1, Theme.text());
		Theme.write(context, textRenderer, Controls.fit(help(name), diceX() - x - 8), x, top + PAD + 12, Theme.muted());
	}

	private String help(String name) {
		if (over(diceX(), top + PAD, BUTTON, BUTTON)) {
			return Lang.t("Zufall: würfelt ein neues Aussehen");
		} else if (over(undoX(), top + PAD, BUTTON, BUTTON)) {
			return Lang.t("Zurück zu dem, was beim Öffnen galt");
		} else if (tab == 1 && partAt() >= 0) {
			return Lang.t(PARTS.get(partAt()).help);
		}

		int setting = settingAt();
		return setting >= 0 ? settings().get(setting).help() : Lang.t(name == null ? "Dein eigenes Aussehen" : name);
	}

	private int tabWidth() {
		return Math.min(110, (bodyWidth() - 2 * GAP) / NAMES.length);
	}

	private void tabs(DrawContext context) {
		for (int i = 0; i < NAMES.length; i++) {
			int x = left + PAD + i * (tabWidth() + GAP);
			int y = top + HEAD;
			boolean active = i == tab;
			Theme.colored(context, x, y, x + tabWidth(), y + TABS, 6, active ? Theme.accent() : over(x, y, tabWidth(), TABS) ? Theme.off() : Theme.tile());
			String label = Controls.fit(Lang.t(NAMES[i]), tabWidth() - 24);
			int start = x + (tabWidth() - textRenderer.getWidth(label) - 14) / 2;
			Ui.icon(context, TAB_ICONS[i], start, y + 4, 10, active ? Theme.onAccent() : Theme.muted());
			Theme.label(context, textRenderer, label, start + 14, y + 5, active ? Theme.onAccent() : Theme.text(), !active);
		}
	}

	private void preview(DrawContext context) {
		int x = right - PAD - previewWidth();
		int height = Math.min(bodyBottom() - bodyTop(), previewWidth() * 3 / 4);
		Mock.draw(context, look, x, bodyTop(), previewWidth(), height);

		// Darunter, wie das HUD im Spiel aussieht.
		if (bodyBottom() - bodyTop() - height > 34) {
			int y = bodyTop() + height + 12;
			String[] samples = {"240 FPS", "31 ms", "20.0 TPS"};
			int at = x;

			for (String sample : samples) {
				int wide = textRenderer.getWidth(sample) + 14;

				if (at + wide <= right - PAD) {
					Theme.hud(context, at, y, at + wide, y + 16, 5);
					Theme.write(context, textRenderer, sample, at + 7, y + 4, Theme.text());
					at += wide + 6;
				}
			}
		}
	}

	// Vorlagen

	private int columns() {
		return Math.max(2, (bodyWidth() + GAP) / (128 + GAP));
	}

	private int tileWidth() {
		return (bodyWidth() - (columns() - 1) * GAP) / columns();
	}

	private int tileHeight() {
		return tileWidth() * 58 / 100;
	}

	private int tileX(int i) {
		return left + PAD + i % columns() * (tileWidth() + GAP);
	}

	private int tileY(int i) {
		return bodyTop() + 2 + i / columns() * (tileHeight() + 16 + GAP) - (int) scroll;
	}

	private int presetAt() {
		if (tab == 0 && overBody()) {
			for (int i = 0; i < Look.PRESETS.size(); i++) {
				if (over(tileX(i), tileY(i), tileWidth(), tileHeight() + 14)) {
					return i;
				}
			}
		}

		return -1;
	}

	private void limit(int content) {
		scroll = Math.max(0, Math.min(scroll, content - (bodyBottom() - bodyTop())));
	}

	private void presets(DrawContext context) {
		int rows = (Look.PRESETS.size() + columns() - 1) / columns();
		limit(rows * (tileHeight() + 16 + GAP));
		int hovered = presetAt();
		context.enableScissor(left + PAD - 3, bodyTop() - 1, bodyRight() + 3, bodyBottom() + 1);

		for (int i = 0; i < Look.PRESETS.size(); i++) {
			int x = tileX(i);
			int y = tileY(i);

			if (y + tileHeight() + 16 < bodyTop() || y > bodyBottom()) {
				continue;
			}

			Look.Preset preset = Look.PRESETS.get(i);
			boolean active = look.same(preset.look());

			if (active || i == hovered) {
				Ui.rounded(context, x - 2, y - 2, x + tileWidth() + 2, y + tileHeight() + 2, 4, active ? Theme.accent() : Theme.off());
			}

			Mock.draw(context, preset.look(), x, y, tileWidth(), tileHeight());
			String label = Controls.fit(Lang.t(preset.name()), tileWidth());
			Theme.write(context, textRenderer, label, x + (tileWidth() - textRenderer.getWidth(label)) / 2, y + tileHeight() + 5, active ? Theme.text() : Theme.muted());
		}

		context.disableScissor();
	}

	// Farben

	private int listWidth() {
		return Math.min(170, bodyWidth() * 46 / 100);
	}

	private int pickerLeft() {
		return left + PAD + listWidth() + 10;
	}

	private int pickerWidth() {
		return Math.min(190, bodyRight() - pickerLeft());
	}

	private int squareHeight() {
		return Math.max(36, Math.min(130, bodyBottom() - bodyTop() - STEP - HUE - 5 - 24 - DOT - 8 - 4));
	}

	private int hueY() {
		return bodyTop() + squareHeight() + 5;
	}

	private int hexY() {
		return hueY() + HUE + 5;
	}

	private int dotsY() {
		return hexY() + 24;
	}

	private int partY(int i) {
		return bodyTop() + i * (ROW + 3);
	}

	private int partAt() {
		for (int i = 0; i < PARTS.size(); i++) {
			if (over(left + PAD, partY(i), listWidth(), ROW)) {
				return i;
			}
		}

		return -1;
	}

	private boolean rainbow() {
		return part == 0 && look.accent == Look.RAINBOW;
	}

	private void colors(DrawContext context) {
		for (int i = 0; i < PARTS.size(); i++) {
			int x = left + PAD;
			int y = partY(i);
			boolean active = i == part;
			Theme.card(context, x, y, x + listWidth(), y + ROW, active ? Theme.chosen() : i == partAt() ? Theme.cardHover() : Theme.card(), active ? 1 : 0);
			int rgb = PARTS.get(i).read.applyAsInt(look);
			Ui.rounded(context, x + 5, y + 5, x + 19, y + 19, 5, Theme.text());

			if (rgb == Look.RAINBOW) {
				Ui.rounded(context, x + 6, y + 6, x + 18, y + 18, 4, Theme.accent());
			} else {
				Ui.rounded(context, x + 6, y + 6, x + 18, y + 18, 4, 0xFF000000 | rgb);
			}

			Theme.write(context, textRenderer, Controls.fit(Lang.t(PARTS.get(i).name), listWidth() - 30), x + 25, y + 8, active ? Theme.text() : Theme.muted());
		}

		if (painted != hue) {
			painted = hue;
			square.paint((px, py) -> Color.HSBtoRGB(hue, (float) px / (square.width - 1), 1 - (float) py / (square.height - 1)));
		}

		int x = pickerLeft();
		int wide = pickerWidth();
		square.draw(context, x, bodyTop(), wide, squareHeight());
		hues.draw(context, x, hueY(), wide, HUE);

		if (!rainbow()) {
			knob(context, x + Math.round(saturation * (wide - 1)), bodyTop() + Math.round((1 - value) * (squareHeight() - 1)), Color.HSBtoRGB(hue, saturation, value));
			knob(context, x + Math.round(hue * (wide - 1)), hueY() + HUE / 2, Color.HSBtoRGB(hue, 1, 1));
		}

		Theme.field(context, x, hexY(), x + wide, hexY() + 18);
		Ui.rounded(context, x + 5, hexY() + 4, x + 20, hexY() + 14, 3, rainbow() ? Theme.accent() : 0xFF000000 | PARTS.get(part).read.applyAsInt(look));

		if (rainbow()) {
			Theme.write(context, textRenderer, Lang.t("Regenbogen"), x + 26, hexY() + 5, Theme.muted());
		}

		for (int i = 0; i <= DOTS.length; i++) {
			int at = dotX(i);

			if (i < DOTS.length) {
				Ui.rounded(context, at, dotsY(), at + DOT, dotsY() + DOT, 5, 0xFF000000 | DOTS[i]);
			} else if (part == 0) {
				Ui.rainbow(context, at, dotsY(), DOT);
			}
		}

		form(context);

		if (Look.contrast(look.text, look.card) < 3 || Look.contrast(look.text, look.back) < 3) {
			int y = partY(PARTS.size()) + 2;

			if (y + 10 < settingsTop()) {
				Theme.write(context, textRenderer, Controls.fit(Lang.t("Schrift kaum lesbar"), listWidth()), left + PAD + 1, y, 0xFFFF5A4F);
			}
		}
	}

	private int dotX(int i) {
		return pickerLeft() + i * Math.max(DOT + 1, Math.min(20, (pickerWidth() - DOT) / DOTS.length));
	}

	private static void knob(DrawContext context, int x, int y, int color) {
		Ui.rounded(context, x - 5, y - 5, x + 5, y + 5, 5, 0xFF141416);
		Ui.rounded(context, x - 4, y - 4, x + 4, y + 4, 4, 0xFFFFFFFF);
		Ui.rounded(context, x - 3, y - 3, x + 3, y + 3, 3, color | 0xFF000000);
	}

	// Regler: auf der Seite Form alle, auf der Seite Farben nur zwei Schalter unter den Farben

	private List<MenuEntry> settings() {
		return tab == 0 ? List.of() : tab == 1 ? options : form;
	}

	private int settingColumns() {
		return tab == 1 || bodyWidth() >= 420 ? 2 : 1;
	}

	private int settingWidth() {
		return (bodyWidth() - (settingColumns() - 1) * GAP) / settingColumns();
	}

	private int settingsTop() {
		return tab == 1 ? Math.max(dotsY() + DOT + 8, Math.min(bodyBottom() - STEP + 4, partY(PARTS.size()) + 14)) : bodyTop();
	}

	private int settingX(int i) {
		return left + PAD + i % settingColumns() * (settingWidth() + GAP);
	}

	private int settingY(int i) {
		return settingsTop() + i / settingColumns() * STEP - (tab == 1 ? 0 : (int) scroll);
	}

	private int settingAt() {
		if (overBody()) {
			for (int i = 0; i < settings().size(); i++) {
				if (over(settingX(i), settingY(i), settingWidth(), Controls.SETTING_HEIGHT)) {
					return i;
				}
			}
		}

		return -1;
	}

	private void form(DrawContext context) {
		List<MenuEntry> list = settings();

		if (tab == 2) {
			limit((list.size() + settingColumns() - 1) / settingColumns() * STEP);
		}

		int hovered = settingAt();
		context.enableScissor(left + PAD - 2, bodyTop() - 1, bodyRight() + 2, bodyBottom() + 1);

		for (int i = 0; i < list.size(); i++) {
			controls.setting(context, list.get(i), settingX(i), settingY(i), settingWidth(), i == hovered);
		}

		context.disableScissor();
	}

	// Farbwahl

	private void set(int rgb) {
		PARTS.get(part).write.accept(look, rgb);
		effects();
	}

	/** Gibt den Akzent an die allgemeine Farbe der Effekte weiter. */
	private void effects() {
		StyleConfig config = StyleConfig.get();

		if (!look.effects) {
			return;
		} else if (look.accent == Look.RAINBOW) {
			config.color = StyleConfig.RAINBOW;
		} else {
			config.customColor = look.accent;
			config.color = StyleConfig.CUSTOM;
		}
	}

	private void read() {
		int rgb = PARTS.get(part).read.applyAsInt(look);

		if (rgb == Look.RAINBOW) {
			return;
		}

		float[] hsb = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);

		// Grau hat keinen Farbton, dann bleibt der alte stehen.
		if (hsb[1] > 0.001f && hsb[2] > 0.001f) {
			hue = hsb[0];
		}

		saturation = hsb[1];
		value = hsb[2];
	}

	private void writeHex() {
		if (hex != null) {
			syncing = true;
			hex.setText(rainbow() ? "" : String.format(Locale.ROOT, "#%06X", PARTS.get(part).read.applyAsInt(look)));
			syncing = false;
		}
	}

	private void readHex(String text) {
		String digits = text.startsWith("#") ? text.substring(1) : text;

		if (!syncing && digits.matches("[0-9a-fA-F]{6}")) {
			set(Integer.parseInt(digits, 16));
			read();
		}
	}

	private void pick() {
		float x = Math.max(0, Math.min(1, (float) (mouseX - pickerLeft()) / (pickerWidth() - 1)));

		if (drag == Drag.HUE) {
			hue = Math.min(0.9999f, x);

			// Bei Grau und Schwarz änderte der Farbton allein nichts, das wirkt sonst kaputt.
			if (saturation < 0.05f) {
				saturation = part < 2 ? 0.6f : 0.3f;
			}
		} else {
			saturation = x;
			value = 1 - Math.max(0, Math.min(1, (float) (mouseY - bodyTop()) / (squareHeight() - 1)));
		}

		set(Color.HSBtoRGB(hue, saturation, value) & 0xFFFFFF);
		writeHex();
	}

	private void wear(Look other) {
		look.wear(other);
		effects();
		read();
		writeHex();
		Consumer<TextFieldWidget> color = Theme::input;

		if (hex != null) {
			color.accept(hex);
		}
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		int setting = settingAt();
		int preset = presetAt();
		int chosen = tab == 1 ? partAt() : -1;

		if (over(left + PAD, top + PAD, BUTTON, BUTTON)) {
			close();
			return true;
		} else if (over(diceX(), top + PAD, BUTTON, BUTTON)) {
			wear(Look.random(random));
		} else if (over(undoX(), top + PAD, BUTTON, BUTTON)) {
			wear(before);
		} else if (tabAt() >= 0) {
			tab = tabAt();
			scroll = 0;
			rebuild();
		} else if (setting >= 0) {
			controls.click(settings().get(setting), settingX(setting), settingWidth(), mouseX, click.button());
		} else if (preset >= 0) {
			wear(Look.PRESETS.get(preset).look());
		} else if (chosen >= 0) {
			part = chosen;
			read();
			writeHex();
		} else if (tab == 1 && over(pickerLeft(), bodyTop(), pickerWidth(), squareHeight())) {
			drag = Drag.SQUARE;
			pick();
		} else if (tab == 1 && over(pickerLeft(), hueY() - 2, pickerWidth(), HUE + 4)) {
			drag = Drag.HUE;
			pick();
		} else if (!dot()) {
			return super.mouseClicked(click, doubled);
		}

		StyleConfig.get().save();
		return true;
	}

	private int tabAt() {
		for (int i = 0; i < NAMES.length; i++) {
			if (over(left + PAD + i * (tabWidth() + GAP), top + HEAD, tabWidth(), TABS)) {
				return i;
			}
		}

		return -1;
	}

	private boolean dot() {
		for (int i = 0; tab == 1 && i <= DOTS.length; i++) {
			if (over(dotX(i), dotsY() - 1, DOT + 1, DOT + 2) && (i < DOTS.length || part == 0)) {
				set(i < DOTS.length ? DOTS[i] : Look.RAINBOW);
				read();
				writeHex();
				return true;
			}
		}

		return false;
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (controls.release() || drag != Drag.NONE) {
			drag = Drag.NONE;
			StyleConfig.get().save();

			if (tab == 2) {
				// Die Fenstergröße ändert sich erst beim Loslassen, sonst rutscht der Regler unter der Maus weg.
				rebuild();
			}

			return true;
		}

		return super.mouseReleased(click);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		scroll -= vertical * 24;
		return true;
	}

	@Override
	public void removed() {
		release();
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
