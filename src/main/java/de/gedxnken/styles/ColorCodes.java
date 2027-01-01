package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;

import de.gedxnken.styles.mixin.TextFieldAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

/** Editor für /rename und /sign: Text tippen, Farben, Formate und Verläufe anklicken, Befehl in den Chat übernehmen. */
final class ColorCodes extends Fine {
	private static final int PAD = 12;
	private static final int GAP = 5;
	private static final int BAR = 20;
	private static final int TILE = 18;
	private static final int LABEL = 14;
	private static final int SAVED = 190;
	private static final int SAVED_ROW = 24;
	private static final int MOST = 30;
	private static final long COPIED_MS = 1400;
	static final String CODES = "0123456789abcdef";
	static final int[] COLORS = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
	private static final String[] NAMES = {"Schwarz", "Dunkelblau", "Dunkelgrün", "Türkis", "Dunkelrot", "Lila", "Gold", "Grau", "Dunkelgrau", "Blau", "Grün", "Hellblau", "Rot", "Pink", "Gelb", "Weiß"};
	private static final String[] FORMAT_NAMES = {"Fett", "Kursiv", "Unterstrichen", "Durchgestrichen", "Zufällig", "Zurücksetzen"};

	/** repeat: Die Farben wechseln von Buchstabe zu Buchstabe, sonst verteilen sie sich über den Text. */
	private record Blend(String name, boolean repeat, boolean soft, int... colors) {
	}

	/** Alle aus den 16 Farben, die jeder Server mit & versteht. */
	private static final Blend[] PRESETS = {preset("Feuer", "4c6e"), preset("Lava", "4c6ec4"), preset("Sonne", "6ef"), preset("Abendrot", "5dc6e"), preset("Ozean", "193b"), preset("Himmel", "9bf"),
			preset("Eis", "3bfb3"), preset("Frost", "fb9"), preset("Wald", "2a"), preset("Minze", "2abf"), preset("Gift", "2aea2"), preset("Dschungel", "2a6e"), preset("Galaxie", "195d"), preset("Nacht", "1959"),
			preset("Amethyst", "5dfd5"), preset("Ender", "5d5"), preset("Kirsche", "4cd"), preset("Rose", "cdf"), preset("Bonbon", "dfb"), preset("Herz", "cfc"), preset("Gold", "6ef6"), preset("Silber", "8f7"),
			preset("Diamant", "3bf"), preset("Smaragd", "2afa"), preset("Redstone", "4c4"), preset("Lapis", "191"), preset("Netherite", "878"), preset("Kupfer", "6c3"), preset("Regenbogen", "c6eab9d"), preset("Pingu", "b9f6"),
			preset("Deutschland", "8c6"), preset("Neon", "abd"), preset("Türkis", "3b"), preset("Lila", "5d"), preset("Blut", "4c"), preset("Zitrone", "ef"),
			mix("Disco", "c6eabd"), mix("Zuckerstange", "cf"), mix("Biene", "e8"), mix("Schach", "f8"), mix("Blitz", "ef"), mix("Feuer und Eis", "cb"), mix("Kaugummi", "db"), mix("Matrix", "a2")};
	/** Weiche Verläufe mit genauen Farben, nur für die Schreibweise &x. */
	private static final Blend[] SOFT = {soft("Glut", 0xFF2A00, 0xFF8A00, 0xFFE25A), soft("Ozean", 0x1446FF, 0x14B4FF, 0x5CFFE6), soft("Gold", 0xFF9A00, 0xFFD000, 0xFFF3A8),
			soft("Galaxie", 0x6A11FF, 0xC04DFF, 0xFF7AD9), soft("Regenbogen", 0xFF4D4D, 0xFFB52E, 0xF6FF4D, 0x4DFF7A, 0x4DD2FF, 0x8A5CFF, 0xFF5CC8), soft("Wald", 0x0E8A2E, 0x4FD84A, 0xC6FF7A),
			soft("Eis", 0xFFFFFF, 0xA8ECFF, 0x4FB8FF), soft("Abendrot", 0xFF3D7F, 0xFF7A45, 0xFFC94D), soft("Bonbon", 0xFF8AD8, 0xFFFFFF, 0x8AD8FF), soft("Gift", 0xB6FF00, 0x2BFF6E, 0x00B894),
			soft("Silber", 0x7C8794, 0xFFFFFF, 0x9AA5B1), soft("Pingu", 0x21E6FF, 0x7C6BFF, 0xFFB23E)};

	private static Blend preset(String name, String codes) {
		return new Blend(name, false, false, colors(codes));
	}

	private static Blend mix(String name, String codes) {
		return new Blend(name, true, false, colors(codes));
	}

	private static Blend soft(String name, int... colors) {
		return new Blend(name, false, true, colors);
	}

	private static int[] colors(String codes) {
		return codes.chars().map(code -> COLORS[CODES.indexOf(code)]).toArray();
	}

	private static boolean exact() {
		return StyleConfig.get().exactCodes;
	}

	/** Mit genauen Farben laufen auch die einfachen Übergänge weich; was es schon fein abgestimmt gibt, steht nicht doppelt da. */
	private static final Blend[] SMOOTH = smooth();

	private static Blend[] smooth() {
		List<Blend> all = new ArrayList<>(List.of(SOFT));

		for (Blend one : PRESETS) {
			if (all.stream().noneMatch(other -> other.name.equals(one.name))) {
				all.add(new Blend(one.name, one.repeat, !one.repeat, one.colors));
			}
		}

		return all.toArray(Blend[]::new);
	}

	private static Blend blend(int i) {
		return exact() ? SMOOTH[i] : PRESETS[i];
	}

	private static int blends() {
		return exact() ? SMOOTH.length : PRESETS.length;
	}

	/** So kommt eine Farbe auf dem Server an. */
	private static int seen(int rgb) {
		return exact() ? rgb : Colored.nearest(rgb);
	}

	/** Ein Stück Text in einer Farbe und mit seinen Zeichen wie §l davor. */
	record Run(String text, int rgb, String formats) {
	}

	/** Was die beiden Befehle voneinander unterscheidet. */
	private enum Mode {
		RENAME("Rename", "rename", 35, "Name für das Item in deiner Hand"), SIGN("Sign", "sign", 30, "Nachricht für die Signatur");

		final String label;
		final String command;
		final int limit;
		final String hint;

		Mode(String label, String command, int limit, String hint) {
			this.label = label;
			this.command = command;
			this.limit = limit;
			this.hint = hint;
		}
	}

	/** Bleiben beim erneuten Öffnen erhalten, jeder Befehl hat seinen eigenen Text. */
	private static Mode mode = Mode.RENAME;
	private static final Colored[] TEXTS = {new Colored(), new Colored()};
	private static int first = 0xFF3DAF;
	private static int second = 0x55FFFF;
	private static int single = 0xFF8A3D;

	/** Was Farbfeld und Hex-Feld gerade ändern: einzelne Farbe, Anfang oder Ende des eigenen Verlaufs. */
	private int target;
	private TextFieldWidget field;
	private TextFieldWidget hex;
	private ColorPicker picker;
	private boolean syncing;
	private double scroll;
	private double savedScroll;
	private int content;
	private long copied;
	private int from;
	private int to;
	private int mouseX;
	private int mouseY;
	private int left;
	private int top;
	private int right;
	private int bottom;

	ColorCodes() {
		super(Text.literal("Rename und Sign"));
	}

	private static Colored text() {
		return TEXTS[mode.ordinal()];
	}

	@Override
	protected void build() {
		if (picker != null) {
			picker.close();
		}

		double size = StyleConfig.get().tune("style.size");
		int panelWidth = Math.min((int) (760 * size), width - 12);
		int panelHeight = Math.min((int) (494 * size), height - 12);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		right = left + panelWidth;
		bottom = top + panelHeight;
		field = new TextFieldWidget(textRenderer, left + PAD + 7, fieldY() + 6, bodyWidth() - 60, 10, Text.literal("Text"));
		Theme.input(field);
		field.setMaxLength(mode.limit);
		field.setText(text().text());
		field.setChangedListener(typed -> text().type(typed));
		addDrawableChild(field);
		setInitialFocus(field);

		int pick = Math.min(210, (bodyWidth() - 10) / 2);
		picker = new ColorPicker(pick, 62, rgb -> {
			set(rgb);
			writeHex(true);
		});
		hex = new TextFieldWidget(textRenderer, left + PAD + pick + 10 + 23, 0, 52, 10, Text.literal("Hex-Farbe"));
		Theme.input(hex);
		hex.setMaxLength(7);
		hex.setChangedListener(typed -> {
			String digits = typed.replace("#", "");

			if (!syncing && digits.matches("[0-9A-Fa-f]{6}")) {
				set(Integer.parseInt(digits, 16));
				picker.set(chosen());
			}
		});
		addDrawableChild(hex);
		aim(target);
	}

	private boolean wide() {
		return right - left >= 600;
	}

	private int bodyRight() {
		return right - PAD - (wide() ? SAVED + 14 : 8);
	}

	private int bodyWidth() {
		return bodyRight() - left - PAD;
	}

	private int fieldY() {
		return top + PAD + BAR + 9;
	}

	private int previewY() {
		return fieldY() + 26;
	}

	private int bodyTop() {
		return previewY() + 34;
	}

	private int bodyBottom() {
		return bottom - PAD - BAR - 8;
	}

	private int buttonY() {
		return bottom - PAD - BAR;
	}

	private boolean over(int x, int y, int w, int h) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	/** Liegt die Maus auf etwas in dem Teil, den man scrollen kann? */
	private boolean overBody(int x, int y, int w, int h) {
		return mouseY >= bodyTop() && mouseY < bodyBottom() && over(x, y, w, h);
	}

	// Plätze im Teil zum Scrollen, von oben nach unten

	private int colorsY() {
		return bodyTop() - (int) scroll + LABEL;
	}

	private int cell(int across) {
		return (bodyWidth() - (across - 1) * GAP) / across;
	}

	private int colorX(int i) {
		return left + PAD + i % 8 * (cell(8) + GAP);
	}

	private int colorY(int i) {
		return colorsY() + i / 8 * (TILE + GAP);
	}

	private int formatsY() {
		return colorsY() + 2 * (TILE + GAP) + 4 + LABEL;
	}

	private int formatColumns() {
		return bodyWidth() >= 600 ? 6 : 3;
	}

	private int formatX(int i) {
		return left + PAD + i % formatColumns() * (cell(formatColumns()) + GAP);
	}

	private int formatY(int i) {
		return formatsY() + i / formatColumns() * (TILE + GAP);
	}

	private int blendsY() {
		return formatsY() + 6 / formatColumns() * (TILE + GAP) + 4 + LABEL;
	}

	private int blendX(int i) {
		return left + PAD + i % 4 * (cell(4) + GAP);
	}

	private int blendY(int i) {
		return blendsY() + i / 4 * (TILE + GAP);
	}

	private int ownY() {
		return blendsY() + (blends() + 3) / 4 * (TILE + GAP);
	}

	private int applyWidth() {
		return textRenderer.getWidth(Lang.t("Anwenden")) + 18;
	}

	private int swapX() {
		return bodyRight() - applyWidth() - GAP - TILE;
	}

	private int pickerY() {
		return ownY() + TILE + GAP + 4 + LABEL;
	}

	private int pickerRight() {
		return left + PAD + Math.min(210, (bodyWidth() - 10) / 2) + 10;
	}

	// Auswahl

	/** Ohne Markierung gilt alles für den ganzen Text. */
	private void selection() {
		TextFieldAccessor marks = (TextFieldAccessor) field;
		int length = text().cells.size();
		from = Math.min(length, Math.min(marks.gedxnken$start(), marks.gedxnken$end()));
		to = Math.min(length, Math.max(marks.gedxnken$start(), marks.gedxnken$end()));

		if (from == to) {
			from = 0;
			to = length;
		}
	}

	private boolean marked() {
		return !field.getSelectedText().isEmpty();
	}

	private int chosen() {
		return target == 0 ? single : target == 1 ? first : second;
	}

	private void aim(int next) {
		target = next;
		picker.set(chosen());
		writeHex(true);
	}

	private void set(int rgb) {
		switch (target) {
			case 0 -> single = rgb;
			case 1 -> first = rgb;
			default -> second = rgb;
		}

		writeHex();
	}

	private void writeHex() {
		writeHex(false);
	}

	/** Wer gerade selbst tippt, dem wird nichts überschrieben, außer er zieht am Farbfeld. */
	private void writeHex(boolean always) {
		if (!syncing && (always || !hex.isFocused())) {
			syncing = true;
			hex.setText(hex(chosen()));
			syncing = false;
		}
	}

	/** Bei /rename zählen die Farbcodes mit, bei /sign ist nur der Chat die Grenze. */
	private int space() {
		return mode == Mode.RENAME ? mode.limit : Colored.COMMAND - mode.command.length() - 2;
	}

	private String fittedFor;
	private String fitted;

	/** Der Text mit Codes, so nah am Gewünschten wie der Platz es zulässt, oder null. */
	private String code() {
		String wanted = mode + " " + exact() + " " + text().cells;

		if (!wanted.equals(fittedFor)) {
			fittedFor = wanted;
			fitted = text().fit(exact(), space());
		}

		return fitted;
	}

	/** Der fertige Befehl ohne Schrägstrich. */
	private String command() {
		return mode.command + " " + code();
	}

	@Override
	protected void draw(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		Theme.window(context, left, top, right, bottom);
		header(context);
		Theme.field(context, left + PAD, fieldY(), bodyRight(), fieldY() + BAR);

		if (text().cells.isEmpty()) {
			Theme.write(context, textRenderer, Controls.fit(Lang.t(mode.hint), bodyWidth() - 70), left + PAD + 9, fieldY() + 6, Theme.muted());
		}

		int used = mode == Mode.RENAME && code() != null ? code().length() : text().cells.size();
		String count = used + " / " + mode.limit;
		Theme.write(context, textRenderer, count, bodyRight() - 7 - textRenderer.getWidth(count), fieldY() + 6, code() == null || text().cells.size() >= mode.limit ? 0xFFFFB04D : Theme.muted());
		preview(context);
		content = pickerY() + picker.total() + 6 - (bodyTop() - (int) scroll);
		scroll = Math.max(0, Math.min(scroll, content - (bodyBottom() - bodyTop())));
		context.enableScissor(left + PAD - 3, bodyTop(), bodyRight() + 9, bodyBottom());
		body(context);
		context.disableScissor();
		int view = bodyBottom() - bodyTop();

		if (content > view) {
			int size = Math.max(16, view * view / content);
			int y = bodyTop() + (int) (scroll / (content - view) * (view - size));
			Ui.rounded(context, bodyRight() + 4, y, bodyRight() + 7, y + size, 1, Theme.off());
		}

		if (wide()) {
			saved(context);
		}

		buttons(context);
		// Das Hex-Feld wandert beim Scrollen mit und verschwindet, wenn es nicht ganz zu sehen ist.
		hex.setY(pickerY() + 5);
		hex.visible = pickerY() >= bodyTop() && pickerY() + BAR <= bodyBottom();
		super.draw(context, mouseX, mouseY, delta);
	}

	private void header(DrawContext context) {
		boolean back = over(left + PAD, top + PAD, BAR, BAR);
		Theme.colored(context, left + PAD, top + PAD, left + PAD + BAR, top + PAD + BAR, 6, back ? Theme.accent() : Theme.tile());
		Ui.icon(context, "back", left + PAD + 5, top + PAD + 5, 10, back ? Theme.onAccent() : Theme.text());

		for (Mode one : Mode.values()) {
			int x = modeX(one);
			boolean active = one == mode;
			Theme.colored(context, x, top + PAD, x + 74, top + PAD + BAR, 6, active ? Theme.accent() : over(x, top + PAD, 74, BAR) ? Theme.off() : Theme.tile());
			Theme.label(context, textRenderer, one.label, x + (74 - textRenderer.getWidth(one.label)) / 2, top + PAD + 6, active ? Theme.onAccent() : Theme.text(), !active);
		}

		int x = modeX(Mode.SIGN) + 84;
		Theme.write(context, textRenderer, Controls.fit(Lang.t(marked() ? "Gilt für den markierten Teil" : "Ohne Markierung gilt alles für den ganzen Text"), right - PAD - x), x, top + PAD + 6, marked() ? Theme.accent() : Theme.muted());
	}

	private int modeX(Mode one) {
		return left + PAD + BAR + 8 + one.ordinal() * 79;
	}

	/** Dunkler Grund wie in der Item-Beschreibung, damit man die Lesbarkeit sieht. */
	private void preview(DrawContext context) {
		int x = left + PAD;
		int y = previewY();
		MinecraftClient client = MinecraftClient.getInstance();
		ItemStack held = client.player == null ? null : client.player.getMainHandStack();
		int start = x;

		if (held != null && !held.isEmpty()) {
			Ui.rounded(context, x, y, x + 26, y + 26, 6, Theme.tile());
			context.drawItem(held, x + 5, y + 5);
			start += 31;
		}

		Ui.rounded(context, start, y, bodyRight(), y + 26, 5, 0xFF5A2DB8);
		Ui.rounded(context, start + 1, y + 1, bodyRight() - 1, y + 25, 4, 0xFF120616);
		letters(context, code() == null ? text() : Colored.read(code()), start + 9, y + 9, bodyRight() - 8);
	}

	private void letters(DrawContext context, Colored text, int x, int y, int end) {
		for (Colored.Cell cell : text.cells) {
			StringBuilder letter = new StringBuilder();

			for (int k = 0; k < Colored.FORMATS.length(); k++) {
				if ((cell.formats() & 1 << k) != 0) {
					letter.append('§').append(Colored.FORMATS.charAt(k));
				}
			}

			letter.append(cell.letter());
			int wide = textRenderer.getWidth(letter.toString());

			if (x + wide > end) {
				return;
			}

			context.drawTextWithShadow(textRenderer, letter.toString(), x, y, 0xFF000000 | (cell.rgb() == Colored.NONE ? 0xFFFFFF : seen(cell.rgb())));
			x += wide;
		}
	}

	private void label(DrawContext context, String text, int y) {
		Theme.write(context, textRenderer, Lang.t(text), left + PAD + 1, y - LABEL + 2, Theme.accent());
	}

	private void body(DrawContext context) {
		label(context, "Farben", colorsY());

		for (int i = 0; i < 16; i++) {
			swatch(context, colorX(i), colorY(i), cell(8), COLORS[i], overBody(colorX(i), colorY(i), cell(8), TILE));
		}

		label(context, "Formatierung", formatsY());
		selection();

		for (int i = 0; i < FORMAT_NAMES.length; i++) {
			int x = formatX(i);
			int w = cell(formatColumns());
			int bit = 1 << i;
			boolean active = i < 5 && to > from && text().cells.subList(from, to).stream().allMatch(cell -> (cell.formats() & bit) != 0);
			boolean hovered = overBody(x, formatY(i), w, TILE);
			Theme.colored(context, x, formatY(i), x + w, formatY(i) + TILE, 6, active ? Theme.accent() : hovered ? Theme.off() : Theme.tile());
			String name = Controls.fit(Lang.t(FORMAT_NAMES[i]), w - 8);
			String look = i < 4 ? "§" + Colored.FORMATS.charAt(i) + name : name;
			Theme.label(context, textRenderer, look, x + (w - textRenderer.getWidth(look)) / 2, formatY(i) + 5, active ? Theme.onAccent() : Theme.text(), !active);
		}

		label(context, "Übergänge", blendsY());

		for (int i = 0; i < blends(); i++) {
			int x = blendX(i);
			int w = cell(4);
			bar(context, x, blendY(i), w, blend(i), overBody(x, blendY(i), w, TILE));
			String name = Controls.fit(Lang.t(blend(i).name), w - 8);
			int half = textRenderer.getWidth(name) / 2 + 5;
			// Dunkler Grund, sonst verschwindet die Schrift auf Weiß und Gelb.
			Ui.rounded(context, x + w / 2 - half, blendY(i) + 3, x + w / 2 + half, blendY(i) + TILE - 3, 4, 0xB0101014);
			Theme.label(context, textRenderer, name, x + (w - textRenderer.getWidth(name)) / 2, blendY(i) + 5, 0xFFFFFFFF, true);
		}

		own(context);
		label(context, target == 0 ? "Eigene Farbe" : target == 1 ? "Anfang des Übergangs" : "Ende des Übergangs", pickerY());
		picker.draw(context, left + PAD, pickerY(), mouseX, mouseY);
		int x = pickerRight();
		Theme.field(context, x, pickerY(), x + 80, pickerY() + BAR);
		Ui.rounded(context, x + 5, pickerY() + 5, x + 17, pickerY() + 15, 3, 0xFF000000 | chosen());
		String[] targets = {"Einzelne Farbe", "Anfang", "Ende"};

		for (int i = 0; i < targets.length; i++) {
			small(context, Lang.t(targets[i]), targetX(i), pickerY() + BAR + GAP, targetWidth(i), i == target);
		}

		if (target == 0) {
			small(context, Lang.t("Farbe anwenden"), x, pickerY() + 2 * (BAR + GAP), bodyRight() - x, false);
		}
	}

	private int targetWidth(int i) {
		int space = bodyRight() - pickerRight() - 2 * GAP;
		return i == 0 ? space * 2 / 4 : space / 4;
	}

	private int targetX(int i) {
		int x = pickerRight();

		for (int k = 0; k < i; k++) {
			x += targetWidth(k) + GAP;
		}

		return x;
	}

	private void small(DrawContext context, String label, int x, int y, int w, boolean active) {
		Theme.colored(context, x, y, x + w, y + BAR, 6, active ? Theme.accent() : overBody(x, y, w, BAR) ? Theme.off() : Theme.tile());
		String text = Controls.fit(label, w - 6);
		Theme.label(context, textRenderer, text, x + (w - textRenderer.getWidth(text)) / 2, y + 6, active ? Theme.onAccent() : Theme.text(), !active);
	}

	/** Der eigene Übergang aus zwei Farben. */
	private void own(DrawContext context) {
		int y = ownY();
		int x = left + PAD;
		swatch(context, x, y, TILE, first, overBody(x, y, TILE, TILE) || target == 1);
		bar(context, x + TILE + GAP, y, swapX() - GAP - TILE - GAP - x - TILE - GAP, new Blend("", false, true, first, second), false);
		swatch(context, swapX() - GAP - TILE, y, TILE, second, overBody(swapX() - GAP - TILE, y, TILE, TILE) || target == 2);
		boolean swap = overBody(swapX(), y, TILE, TILE);
		Theme.colored(context, swapX(), y, swapX() + TILE, y + TILE, 6, swap ? Theme.off() : Theme.tile());
		Ui.icon(context, "swap", swapX() + 4, y + 4, 10, Theme.text());
		int apply = bodyRight() - applyWidth();
		Theme.colored(context, apply, y, bodyRight(), y + TILE, 6, Theme.accent());
		String label = Lang.t("Anwenden");
		Theme.label(context, textRenderer, label, apply + 9, y + 5, Theme.onAccent(), false);
	}

	private static void swatch(DrawContext context, int x, int y, int w, int rgb, boolean hovered) {
		Ui.rounded(context, x - 1, y - 1, x + w + 1, y + TILE + 1, 6, hovered ? 0xFFFFFFFF : 0x40FFFFFF);
		Ui.rounded(context, x, y, x + w, y + TILE, 5, 0xFF000000 | rgb);
	}

	private static void bar(DrawContext context, int x, int y, int w, Blend blend, boolean hovered) {
		int[] colors = blend.colors;

		if (hovered) {
			Ui.rounded(context, x - 1, y - 1, x + w + 1, y + TILE + 1, 6, 0xFFFFFFFF);
		}

		// Die runden Enden einfarbig, dazwischen schmale Streifen.
		Ui.rounded(context, x, y, x + 12, y + TILE, 5, 0xFF000000 | seen(colors[0]));
		int parts = blend.repeat ? colors.length * Math.max(1, 12 / colors.length) : colors.length;
		Ui.rounded(context, x + w - 12, y, x + w, y + TILE, 5, 0xFF000000 | seen(colors[colors.length - 1]));
		int step = blend.soft ? Math.max(1, (w - 12) / 48) : 1;

		for (int at = 6; at < w - 6; at += step) {
			int end = Math.min(w - 6, at + step);
			int rgb;

			if (blend.soft) {
				rgb = seen(Colored.blend(colors, (at - 6) / (double) Math.max(1, w - 12)));
			} else {
				// Feste Farben nebeneinander, so wie sie auf den Buchstaben landen.
				int part = at * parts / w;
				rgb = colors[part % colors.length];

				while (end < w - 6 && end * parts / w == part) {
					end++;
				}

				step = end - at;
			}

			context.fill(x + at, y, x + end, y + TILE, 0xFF000000 | rgb);
		}
	}

	private void apply(Blend blend) {
		if (blend.soft) {
			text().gradient(from, to, blend.colors);
		} else {
			text().spread(from, to, blend.colors, blend.repeat);
		}
	}

	// Gespeicherte Texte rechts

	private int savedX() {
		return right - PAD - SAVED;
	}

	private int savedTop() {
		return fieldY() + BAR + 6;
	}

	private int savedY(int i) {
		return savedTop() + i * (SAVED_ROW + 4) - (int) savedScroll;
	}

	private boolean overSaved(int i) {
		return wide() && mouseY >= savedTop() && mouseY < bodyBottom() && over(savedX(), savedY(i), SAVED, SAVED_ROW);
	}

	private void saved(DrawContext context) {
		List<String> list = StyleConfig.get().renames;
		int x = savedX();
		boolean hovered = over(x, fieldY(), SAVED, BAR);
		Theme.colored(context, x, fieldY(), x + SAVED, fieldY() + BAR, 6, hovered ? Theme.off() : Theme.tile());
		Ui.icon(context, "heart", x + 8, fieldY() + 5, 10, Theme.accent());
		Theme.write(context, textRenderer, Controls.fit(Lang.t("Diesen Text merken"), SAVED - 30), x + 24, fieldY() + 6, Theme.text());
		int view = bodyBottom() - savedTop();
		savedScroll = Math.max(0, Math.min(savedScroll, list.size() * (SAVED_ROW + 4) - view));

		if (list.isEmpty()) {
			int y = savedTop() + 4;

			for (String line : Controls.wrap(Lang.t("Hier stehen deine gemerkten Texte. Ein Klick holt sie zurück."), SAVED - 8)) {
				Theme.write(context, textRenderer, line, x + 4, y, Theme.muted());
				y += 11;
			}

			return;
		}

		context.enableScissor(x - 1, savedTop(), right, bodyBottom());

		for (int i = 0; i < list.size(); i++) {
			int y = savedY(i);

			if (y + SAVED_ROW > savedTop() && y < bodyBottom()) {
				boolean lit = overSaved(i);
				Ui.rounded(context, x, y, x + SAVED, y + SAVED_ROW, 6, lit ? 0xFF241A30 : 0xFF17101F);
				letters(context, Colored.read(list.get(i)), x + 8, y + 8, x + SAVED - (lit ? 22 : 6));

				if (lit) {
					Ui.icon(context, "trash", x + SAVED - 17, y + 7, 10, over(x + SAVED - 21, y, 21, SAVED_ROW) ? 0xFFFF6B5E : 0xFFB9B4C4);
				}
			}
		}

		context.disableScissor();
	}

	// Unten: Länge, Schreibweise und was mit dem Befehl passiert

	private int chatWidth() {
		return textRenderer.getWidth(Lang.t("In den Chat")) + 22;
	}

	private int copyWidth() {
		return Math.max(textRenderer.getWidth(Lang.t("Kopieren")), textRenderer.getWidth(Lang.t("Kopiert"))) + 20;
	}

	private int chatX() {
		return right - PAD - chatWidth();
	}

	private int copyX() {
		return chatX() - GAP - copyWidth();
	}

	private static String way(boolean exact) {
		return Lang.t(exact ? "Genaue Farben mit &x" : "Farben &0 bis &f");
	}

	/** Breit genug für beide Schreibweisen, damit der Knopf beim Durchklicken nicht springt. */
	private int styleWidth() {
		int most = Math.max(textRenderer.getWidth(way(false)), textRenderer.getWidth(way(true)));
		return Math.min(most + 16, copyX() - GAP - left - PAD);
	}

	private boolean ready() {
		return !text().text().isBlank() && code() != null;
	}

	private void buttons(DrawContext context) {
		int y = buttonY();
		boolean fresh = System.currentTimeMillis() - copied < COPIED_MS;
		boolean ready = ready();
		plain(context, way(exact()), left + PAD, y, styleWidth(), false, true);
		plain(context, Lang.t(fresh ? "Kopiert" : "Kopieren"), copyX(), y, copyWidth(), false, ready);
		plain(context, Lang.t("In den Chat"), chatX(), y, chatWidth(), ready(), ready());
		int x = left + PAD + styleWidth() + 9;
		boolean close = code() != null && !text().same(Colored.read(code()), exact());
		String note = over(left + PAD, y, styleWidth(), BAR) ? Lang.t(exact() ? "Klick für die einfachen Farben, die gehen überall" : "Klick für genaue Farben, falls der Server &x kennt") : text().cells.isEmpty() ? Lang.t("Tipp oben einen Text ein")
				: code() == null ? Lang.t("Zu viele Codes, der Befehl ist zu lang") : close ? Lang.t("Weniger Farben, damit es passt. Kürzerer Name, feinerer Übergang") : command().length() + 1 + " / " + Colored.COMMAND + " " + Lang.t("Zeichen im Befehl");

		if (copyX() - x - 6 < 30) {
			return;
		}

		Theme.write(context, textRenderer, Controls.fit(note, copyX() - x - 6), x, y + 6, code() == null ? 0xFFFF6B5E : Theme.muted());
	}

	private void plain(DrawContext context, String label, int x, int y, int w, boolean strong, boolean usable) {
		boolean hovered = usable && over(x, y, w, BAR);
		Theme.colored(context, x, y, x + w, y + BAR, 6, strong ? hovered ? Theme.second() : Theme.accent() : hovered ? Theme.off() : Theme.tile());
		label = Controls.fit(label, w - 6);
		Theme.label(context, textRenderer, label, x + (w - textRenderer.getWidth(label)) / 2, y + 6, strong ? Theme.onAccent() : usable ? Theme.text() : Theme.muted(), !strong);
	}

	static String hex(int rgb) {
		return String.format("#%06X", rgb);
	}

	/** Zerlegt wie ein Server: & oder § mit Code, dazu &#RRGGBB. Eine Farbe beendet vorherige Formatierungen. */
	static List<Run> runs(String text) {
		List<Run> runs = new ArrayList<>();
		StringBuilder part = new StringBuilder();
		int rgb = 0xFFFFFF;
		String formats = "";

		for (int i = 0; i < text.length(); i++) {
			char sign = text.charAt(i);
			char code = i + 1 < text.length() ? Character.toLowerCase(text.charAt(i + 1)) : ' ';
			boolean marked = sign == '&' || sign == '§';
			String unpacked = unpack(text, i);

			if (unpacked != null) {
				text = text.substring(0, i) + unpacked + text.substring(i + (text.charAt(i) == '<' ? 9 : 14));
				i--;
				continue;
			}

			boolean hex = marked && text.length() >= i + 8 && code == '#' && text.substring(i + 2, i + 8).matches("[0-9A-Fa-f]{6}");
			int color = marked ? CODES.indexOf(code) : -1;
			boolean format = marked && "lonmkr".indexOf(code) >= 0;

			if (!hex && color < 0 && !format) {
				part.append(sign);
				continue;
			}

			if (!part.isEmpty()) {
				runs.add(new Run(part.toString(), rgb, formats));
				part.setLength(0);
			}

			if (hex) {
				rgb = Integer.parseInt(text.substring(i + 2, i + 8), 16);
				formats = "";
				i += 7;
			} else if (color >= 0) {
				rgb = COLORS[color];
				formats = "";
				i++;
			} else {
				rgb = code == 'r' ? 0xFFFFFF : rgb;
				formats = code == 'r' ? "" : formats + "§" + code;
				i++;
			}
		}

		if (!part.isEmpty()) {
			runs.add(new Run(part.toString(), rgb, formats));
		}

		return runs;
	}

	/** Andere Schreibweisen für Hex als &#RRGGBB, oder null. */
	private static String unpack(String text, int at) {
		if (text.startsWith("<#", at) && text.length() >= at + 9 && text.substring(at, at + 9).matches("<#[0-9A-Fa-f]{6}>")) {
			return "&" + text.substring(at + 1, at + 8);
		} else if (text.length() >= at + 14 && text.substring(at, at + 14).matches("([&§])[xX](\\1[0-9A-Fa-f]){6}")) {
			return "&#" + text.substring(at + 2, at + 14).replaceAll("[&§]", "");
		}

		return null;
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (click.button() != 0) {
			return super.mouseClicked(click, doubled);
		} else if (over(left + PAD, top + PAD, BAR, BAR)) {
			close();
			return true;
		}

		for (Mode one : Mode.values()) {
			if (over(modeX(one), top + PAD, 74, BAR)) {
				mode = one;
				clearChildren();
				build();
				return true;
			}
		}

		if (button() || memory() || mouseY >= bodyTop() && mouseY < bodyBottom() && mouseX < bodyRight() + 3 && tools()) {
			return true;
		}

		return super.mouseClicked(click, doubled);
	}

	private boolean button() {
		if (over(left + PAD, buttonY(), styleWidth(), BAR)) {
			StyleConfig.get().exactCodes = !exact();
			StyleConfig.get().save();
		} else if (ready() && over(copyX(), buttonY(), copyWidth(), BAR)) {
			MinecraftClient.getInstance().keyboard.setClipboard("/" + command());
			copied = System.currentTimeMillis();
		} else if (ready() && over(chatX(), buttonY(), chatWidth(), BAR)) {
			// Abschicken muss man selbst, so sieht man vorher noch einmal, was passiert.
			MinecraftClient.getInstance().setScreen(new ChatScreen("/" + command(), false));
		} else {
			return false;
		}

		return true;
	}

	private boolean memory() {
		List<String> list = StyleConfig.get().renames;

		if (wide() && over(savedX(), fieldY(), SAVED, BAR)) {
			String code = text().code(Colored.HASH, 1);

			if (!text().text().isBlank()) {
				list.remove(code);
				list.add(0, code);

				while (list.size() > MOST) {
					list.remove(list.size() - 1);
				}

				StyleConfig.get().save();
			}

			return true;
		}

		for (int i = 0; i < list.size(); i++) {
			if (overSaved(i)) {
				if (over(savedX() + SAVED - 21, savedY(i), 21, SAVED_ROW)) {
					list.remove(i);
					StyleConfig.get().save();
					return true;
				}

				Colored back = Colored.read(list.get(i));

				// Ein langer Name passt nicht in eine Signatur.
				while (back.cells.size() > mode.limit) {
					back.cells.remove(back.cells.size() - 1);
				}

				TEXTS[mode.ordinal()] = back;
				field.setText(back.text());
				return true;
			}
		}

		return false;
	}

	/** Alles zum Anklicken zwischen Vorschau und unterer Leiste. */
	private boolean tools() {
		selection();

		for (int i = 0; i < 16; i++) {
			if (over(colorX(i), colorY(i), cell(8), TILE)) {
				text().color(from, to, COLORS[i]);
				return true;
			}
		}

		for (int i = 0; i < FORMAT_NAMES.length; i++) {
			if (over(formatX(i), formatY(i), cell(formatColumns()), TILE)) {
				if (i < 5) {
					text().format(from, to, 1 << i);
				} else {
					text().clear(from, to);
				}

				return true;
			}
		}

		for (int i = 0; i < blends(); i++) {
			if (over(blendX(i), blendY(i), cell(4), TILE)) {
				apply(blend(i));
				return true;
			}
		}

		if (over(left + PAD, ownY(), TILE, TILE)) {
			aim(1);
			return true;
		} else if (over(swapX() - GAP - TILE, ownY(), TILE, TILE)) {
			aim(2);
			return true;
		} else if (over(swapX(), ownY(), TILE, TILE)) {
			int old = first;
			first = second;
			second = old;
			aim(target);
			return true;
		} else if (over(bodyRight() - applyWidth(), ownY(), applyWidth(), TILE)) {
			text().gradient(from, to, new int[] {first, second});
			return true;
		}

		for (int i = 0; i < 3; i++) {
			if (over(targetX(i), pickerY() + BAR + GAP, targetWidth(i), BAR)) {
				aim(i);
				return true;
			}
		}

		if (target == 0 && over(pickerRight(), pickerY() + 2 * (BAR + GAP), bodyRight() - pickerRight(), BAR)) {
			text().color(from, to, single);
			return true;
		}

		return picker.click(mouseX, mouseY);
	}

	@Override
	public boolean mouseReleased(Click click) {
		return picker.release() || super.mouseReleased(click);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (wide() && mouseX >= savedX() - 6) {
			savedScroll -= vertical * 28;
		} else {
			scroll -= vertical * 28;
		}

		return true;
	}

	@Override
	public void removed() {
		picker.close();
		picker = null;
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
