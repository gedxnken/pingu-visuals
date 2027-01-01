package de.gedxnken.styles;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

/** Malprogramm für kleine Bilder: eigene Texturen und das eigene Fadenkreuz. */
final class PixelEditor extends Fine {
	static final int MAX_SIZE = 1024;
	private static final int PAD = 9;
	private static final int HEAD = 20;
	private static final int TOOL_GAP = 2;
	private static final int SIDE = 116;
	private static final int STRIP = 10;
	private static final int UNDO = 60;
	private static final int UNDO_PIXELS = 4_000_000;
	private static final int SWATCHES = 16;
	private static final int BUTTON = 18;
	private static final int LEFT_BUTTON = 0;
	private static final int RIGHT_BUTTON = 1;
	private static final int MIDDLE_BUTTON = 2;
	private static final String[] MIRRORS = {"Spiegeln: aus", "Spiegeln: links und rechts", "Spiegeln: alle vier Seiten"};

	enum Tool {
		PEN("pen", "Stift"), ERASER("eraser", "Radierer"), FILL("bucket", "Füllen"), PICK("pipette", "Pipette, geht auch mit Rechtsklick");

		final String icon;
		final String label;

		Tool(String icon, String label) {
			this.icon = icon;
			this.label = label;
		}
	}

	/** Ein Bild samt Rückgängig-Liste. */
	static final class Sheet {
		final String name;
		final int width;
		final int height;
		final int[] original;
		int[] pixels;
		private final Deque<int[]> undo = new ArrayDeque<>();
		private final Deque<int[]> redo = new ArrayDeque<>();

		Sheet(String name, BufferedImage image) {
			this.name = name;
			width = image.getWidth();
			height = image.getHeight();
			pixels = image.getRGB(0, 0, width, height, null, 0, width);
			original = pixels.clone();
		}

		boolean changed() {
			return !Arrays.equals(original, pixels);
		}

		BufferedImage image() {
			BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
			image.setRGB(0, 0, width, height, pixels, 0, width);
			return image;
		}

		void remember() {
			undo.push(pixels.clone());
			redo.clear();

			while (undo.size() > UNDO || (long) undo.size() * pixels.length > UNDO_PIXELS && undo.size() > 1) {
				undo.removeLast();
			}
		}

		boolean step(boolean back) {
			Deque<int[]> from = back ? undo : redo;

			if (from.isEmpty()) {
				return false;
			}

			(back ? redo : undo).push(pixels);
			pixels = from.pop();
			return true;
		}

		void dot(int x, int y, int size, int mirror, int argb) {
			int start = -(size / 2);

			for (int dy = start; dy < start + size; dy++) {
				for (int dx = start; dx < start + size; dx++) {
					put(x + dx, y + dy, argb);

					if (mirror > 0) {
						put(width - 1 - x - dx, y + dy, argb);
					}

					if (mirror > 1) {
						put(x + dx, height - 1 - y - dy, argb);
						put(width - 1 - x - dx, height - 1 - y - dy, argb);
					}
				}
			}
		}

		private void put(int x, int y, int argb) {
			if (x >= 0 && y >= 0 && x < width && y < height) {
				pixels[y * width + x] = argb;
			}
		}

		/** Verbindet zwei Stellen, damit schnelle Mausbewegungen keine Lücken lassen. */
		void line(int x1, int y1, int x2, int y2, int size, int mirror, int argb) {
			int steps = Math.max(1, Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)));

			for (int i = 0; i <= steps; i++) {
				dot((int) Math.round(x1 + (x2 - x1) * i / (double) steps), (int) Math.round(y1 + (y2 - y1) * i / (double) steps), size, mirror, argb);
			}
		}

		void fill(int x, int y, int argb) {
			int old = pixels[y * width + x];

			if (old == argb) {
				return;
			}

			Deque<Integer> open = new ArrayDeque<>();
			open.push(y * width + x);

			while (!open.isEmpty()) {
				int at = open.pop();

				if (pixels[at] != old) {
					continue;
				}

				pixels[at] = argb;
				int column = at % width;

				if (column > 0) {
					open.push(at - 1);
				}

				if (column < width - 1) {
					open.push(at + 1);
				}

				if (at >= width) {
					open.push(at - width);
				}

				if (at < pixels.length - width) {
					open.push(at + width);
				}
			}
		}
	}

	private final Runnable back;
	private final Consumer<List<Sheet>> save;
	private final List<Sheet> sheets;
	private final boolean centered;
	private final Map<Integer, Canvas> canvases = new HashMap<>();
	private int index;
	private Tool tool = Tool.PEN;
	private int brush = 1;
	private int mirror;
	private float hue;
	private float saturation;
	private float brightness = 1;
	private int alpha = 255;
	private int[] swatches = new int[0];

	private Canvas image;
	private Canvas checker;
	private Canvas square;
	private Canvas hues;
	private float squareHue = -1;
	private boolean dirty = true;
	private TextFieldWidget hex;
	private boolean typing;

	/** Bildschirmpunkte je Pixel, 0 heißt: passend machen. */
	private double zoom;
	private double panX;
	private double panY;
	private boolean fresh;
	/** Was die gedrückte Maustaste gerade zieht. */
	private Drag drag = Drag.NONE;
	private int lastX;
	private int lastY;
	private double grabX;
	private double grabY;
	private boolean discard;
	private int left;
	private int top;
	private int right;
	private int bottom;
	private int mouseX;
	private int mouseY;

	private enum Drag {
		NONE, PAINT, PAN, SQUARE, HUE, ALPHA
	}

	/** centered zeigt die Mitte an, für das Fadenkreuz. */
	PixelEditor(String title, List<Sheet> sheets, boolean centered, Runnable back, Consumer<List<Sheet>> save) {
		super(Text.literal(title));
		this.sheets = sheets;
		this.centered = centered;
		this.back = back;
		this.save = save;
		mirror = centered ? 2 : 0;
		open(0);
	}

	private Sheet sheet() {
		return sheets.get(index);
	}

	private void open(int next) {
		index = next;
		zoom = 0;
		panX = 0;
		panY = 0;
		fresh = true;
		closeImage();
		swatches = common(sheet().pixels);
		color(swatches.length > 0 ? swatches[0] : 0xFFFFFFFF);
	}

	private void closeImage() {
		if (image != null) {
			image.close();
			checker.close();
			image = null;
		}

		dirty = true;
	}

	/** Die häufigsten Farben des Bildes, damit man im Stil der Textur bleibt. */
	static int[] common(int[] pixels) {
		Map<Integer, Integer> counts = new HashMap<>();

		for (int pixel : pixels) {
			if (pixel >>> 24 > 0) {
				counts.merge(pixel, 1, Integer::sum);
			}
		}

		return counts.entrySet().stream().sorted((a, b) -> b.getValue().equals(a.getValue()) ? Integer.compare(a.getKey(), b.getKey()) : b.getValue() - a.getValue())
				.limit(SWATCHES).mapToInt(Map.Entry::getKey).toArray();
	}

	private void color(int argb) {
		float[] hsb = Color.RGBtoHSB(argb >> 16 & 255, argb >> 8 & 255, argb & 255, null);

		// Grau und Schwarz haben keinen Farbton, da bleibt der alte Regler stehen.
		if (hsb[1] > 0 && hsb[2] > 0) {
			hue = hsb[0];
		}

		saturation = hsb[1];
		brightness = hsb[2];
		alpha = Math.max(1, argb >>> 24);
		showHex();
	}

	private int color() {
		return alpha << 24 | Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF;
	}

	private void showHex() {
		if (hex != null && !typing) {
			typing = true;
			hex.setText(String.format(Locale.ROOT, "%06X", color() & 0xFFFFFF));
			typing = false;
		}
	}

	@Override
	protected void build() {
		int panelWidth = Math.min(height > 480 ? 720 : 460, width - 12);
		int panelHeight = Math.min(height > 480 ? 460 : 280, height - 12);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		right = left + panelWidth;
		bottom = top + panelHeight;
		hex = new TextFieldWidget(textRenderer, sideLeft() + 24, hexY() + 5, 50, 10, Text.literal("Hex-Farbe"));
		Theme.input(hex);
		hex.setMaxLength(7);
		hex.setChangedListener(text -> {
			String value = text.replace("#", "");

			if (!typing && value.matches("[0-9A-Fa-f]{6}")) {
				typing = true;
				color(alpha << 24 | Integer.parseInt(value, 16));
				typing = false;
			}
		});
		addDrawableChild(hex);
		showHex();
	}

	private int toolSize() {
		return Math.max(14, Math.min(21, (bottom - PAD - areaTop()) / 9 - TOOL_GAP));
	}

	private int toolY(int i) {
		return areaTop() + i * (toolSize() + TOOL_GAP);
	}

	private int areaLeft() {
		return left + PAD + toolSize() + 7;
	}

	private int areaTop() {
		return top + PAD + HEAD;
	}

	private int areaRight() {
		return sideLeft() - 8;
	}

	private int areaBottom() {
		return bottom - PAD - 12;
	}

	private int sideLeft() {
		return right - PAD - SIDE;
	}

	private int squareSize() {
		return Math.max(40, Math.min(SIDE - STRIP - 4, bottom - PAD - 2 * BUTTON - 3 - 6 - areaTop() - 5 - STRIP - 5 - 20 - 5 - 2 * 14 - 5 - 16));
	}

	private int alphaY() {
		return areaTop() + squareSize() + 5;
	}

	private int hexY() {
		return alphaY() + STRIP + 5;
	}

	private int swatchY() {
		return hexY() + 25;
	}

	private int brushY() {
		return swatchY() + 2 * 14 + 3;
	}

	private int saveY() {
		return bottom - PAD - 2 * BUTTON - 3;
	}

	private boolean over(int x, int y, int w, int h) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	private boolean overArea() {
		return over(areaLeft(), areaTop(), areaRight() - areaLeft(), areaBottom() - areaTop());
	}

	private double fit() {
		double most = Math.min((areaRight() - areaLeft()) / (double) sheet().width, (areaBottom() - areaTop()) / (double) sheet().height);
		return most >= 1 ? Math.floor(most) : most;
	}

	/** Bei Animationen liegen die Bilder untereinander; am Anfang zeigt der Editor das erste. */
	private void firstFrame() {
		if (fresh && sheet().height > 2 * sheet().width) {
			zoom = Math.max(1, Math.floor(Math.min(areaRight() - areaLeft(), areaBottom() - areaTop()) / (double) sheet().width));
			panY = (sheet().height * zoom - (areaBottom() - areaTop())) / 2;
		}

		fresh = false;
	}

	private double cell() {
		return zoom == 0 ? fit() : zoom;
	}

	private double imageLeft() {
		return (areaLeft() + areaRight()) / 2.0 - sheet().width * cell() / 2 + panX;
	}

	private double imageTop() {
		return (areaTop() + areaBottom()) / 2.0 - sheet().height * cell() / 2 + panY;
	}

	private int cellX(double x) {
		return (int) Math.floor((x - Math.round(imageLeft())) / cell());
	}

	private int cellY(double y) {
		return (int) Math.floor((y - Math.round(imageTop())) / cell());
	}

	@Override
	protected void draw(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		firstFrame();
		dragging();
		upload();
		Theme.window(context, left, top, right, bottom);
		Theme.write(context, textRenderer, Controls.fit(getTitle().getString(), sheets.size() > 1 ? 110 : 250), left + PAD + 1, top + PAD + 3, Theme.text());
		sheets(context);
		picture(context);
		tools(context);
		side(context);
		Theme.write(context, textRenderer, Controls.fit(help(), areaRight() - areaLeft()), areaLeft(), bottom - PAD - 8, discard ? 0xFFFF6B5E : Theme.muted());
		super.draw(context, mouseX, mouseY, delta);
	}

	private void upload() {
		Sheet sheet = sheet();

		if (image == null) {
			image = new Canvas(sheet.width, sheet.height, 0);
			checker = new Canvas(sheet.width, sheet.height, 0);
			checker.paint((x, y) -> (x + y) % 2 == 0 ? 0xFF3A3D46 : 0xFF2C2F37);
		}

		if (dirty) {
			dirty = false;
			image.paint((x, y) -> sheet.pixels[y * sheet.width + x]);
		}

		if (square == null) {
			square = new Canvas(64, 64, 0);
			hues = new Canvas(1, 64, 0);
			hues.paint((x, y) -> 0xFF000000 | Color.HSBtoRGB(y / 64f, 1, 1));
			squareHue = -1;
		}

		if (squareHue != hue) {
			squareHue = hue;
			square.paint((x, y) -> 0xFF000000 | Color.HSBtoRGB(hue, x / 63f, 1 - y / 63f));
		}
	}

	private int arrowLeft() {
		return left + PAD + 124;
	}

	private void sheets(DrawContext context) {
		if (sheets.size() < 2) {
			return;
		}

		int end = areaRight();
		int y = top + PAD;
		Theme.write(context, textRenderer, "<", arrowLeft() + 3, y + 3, over(arrowLeft(), y, 12, 14) ? Theme.accent() : Theme.text());
		Theme.write(context, textRenderer, ">", end - 8, y + 3, over(end - 12, y, 12, 14) ? Theme.accent() : Theme.text());
		String text = Controls.fit(index + 1 + "/" + sheets.size() + " " + sheet().name + (sheet().changed() ? " *" : ""), end - arrowLeft() - 28);
		Theme.write(context, textRenderer, text, (arrowLeft() + end - textRenderer.getWidth(text)) / 2, y + 3, Theme.muted());
	}

	private void picture(DrawContext context) {
		Sheet sheet = sheet();
		double cell = cell();
		int x = (int) Math.round(imageLeft());
		int y = (int) Math.round(imageTop());
		int w = (int) Math.round(sheet.width * cell);
		int h = (int) Math.round(sheet.height * cell);
		Ui.rounded(context, areaLeft() - 2, areaTop() - 2, areaRight() + 2, areaBottom() + 2, 4, 0xFF0C0C0E);
		context.enableScissor(areaLeft(), areaTop(), areaRight(), areaBottom());
		checker.draw(context, x, y, w, h);
		image.draw(context, x, y, w, h);

		if (cell >= 5) {
			for (int i = Math.max(0, cellX(areaLeft())); i <= Math.min(sheet.width, cellX(areaRight()) + 1); i++) {
				int at = x + (int) Math.round(i * cell);
				context.fill(at, y, at + 1, y + h, 0x28000000);
			}

			for (int i = Math.max(0, cellY(areaTop())); i <= Math.min(sheet.height, cellY(areaBottom()) + 1); i++) {
				int at = y + (int) Math.round(i * cell);
				context.fill(x, at, x + w, at + 1, 0x28000000);
			}
		}

		if (centered) {
			context.fill(x + w / 2, y, x + w / 2 + 1, y + h, 0x5021E6FF);
			context.fill(x, y + h / 2, x + w, y + h / 2 + 1, 0x5021E6FF);
		}

		if (overArea() && drag != Drag.PAN) {
			int size = tool == Tool.PEN || tool == Tool.ERASER ? brush : 1;
			int cx = x + (int) Math.round((cellX(mouseX) - size / 2) * cell);
			int cy = y + (int) Math.round((cellY(mouseY) - size / 2) * cell);
			int length = Math.max(2, (int) Math.round(size * cell));
			frame(context, cx - 1, cy - 1, length + 2, 0xFF000000);
			frame(context, cx, cy, length, 0xFFFFFFFF);
		}

		context.disableScissor();
	}

	private static void frame(DrawContext context, int x, int y, int size, int color) {
		context.fill(x, y, x + size, y + 1, color);
		context.fill(x, y + size - 1, x + size, y + size, color);
		context.fill(x, y + 1, x + 1, y + size - 1, color);
		context.fill(x + size - 1, y + 1, x + size, y + size - 1, color);
	}

	private void tools(DrawContext context) {
		for (int i = 0; i < 9; i++) {
			boolean active = i < 4 && tool == Tool.values()[i] || i == 4 && mirror > 0;
			boolean usable = i != 5 && i != 6 || !(i == 5 ? sheet().undo : sheet().redo).isEmpty();
			boolean hovered = over(left + PAD, toolY(i), toolSize(), toolSize());
			Theme.colored(context, left + PAD, toolY(i), left + PAD + toolSize(), toolY(i) + toolSize(), 5, active ? Theme.accent() : hovered ? Theme.off() : Theme.tile());
			String icon = i < 4 ? Tool.values()[i].icon : List.of(mirror > 1 ? "mirror4" : "mirror", "undo", "redo", "image", "trash").get(i - 4);
			int inset = (toolSize() - 12) / 2;
			Ui.icon(context, icon, left + PAD + inset, toolY(i) + inset, 12, active ? Theme.onAccent() : usable ? Theme.text() : Theme.muted());
		}
	}

	private void side(DrawContext context) {
		int x = sideLeft();
		int size = squareSize();
		int y = areaTop();
		square.draw(context, x, y, size, size);
		int px = x + Math.round(saturation * (size - 1));
		int py = y + Math.round((1 - brightness) * (size - 1));
		frame(context, px - 3, py - 3, 7, 0xFF000000);
		frame(context, px - 2, py - 2, 5, 0xFFFFFFFF);
		hues.draw(context, x + size + 4, y, STRIP, size);
		int hueY = y + Math.round(hue * (size - 1));
		context.fill(x + size + 2, hueY - 1, x + size + 6 + STRIP, hueY + 2, 0xFF000000);
		context.fill(x + size + 3, hueY, x + size + 5 + STRIP, hueY + 1, 0xFFFFFFFF);

		int span = SIDE;

		for (int i = 0; i < span; i += 4) {
			boolean light = i / 4 % 2 == 0;
			context.fill(x + i, alphaY(), Math.min(x + i + 4, x + span), alphaY() + STRIP / 2, light ? 0xFF8A8E98 : 0xFF5A5E68);
			context.fill(x + i, alphaY() + STRIP / 2, Math.min(x + i + 4, x + span), alphaY() + STRIP, light ? 0xFF5A5E68 : 0xFF8A8E98);
			context.fill(x + i, alphaY(), Math.min(x + i + 4, x + span), alphaY() + STRIP, i * 255 / (span - 1) << 24 | color() & 0xFFFFFF);
		}

		int alphaX = x + alpha * (span - 1) / 255;
		context.fill(alphaX - 1, alphaY() - 2, alphaX + 2, alphaY() + STRIP + 2, 0xFF000000);
		context.fill(alphaX, alphaY() - 1, alphaX + 1, alphaY() + STRIP + 1, 0xFFFFFFFF);

		Theme.field(context, x, hexY(), x + 80, hexY() + 20);
		Theme.write(context, textRenderer, "#", x + 14, hexY() + 5, Theme.muted());
		Ui.rounded(context, x + 86, hexY(), x + SIDE, hexY() + 20, 5, 0xFF000000 | color());

		for (int i = 0; i < swatches.length; i++) {
			int sx = swatchX(i);
			int sy = swatchY() + i / 8 * 14;

			if (over(sx, sy, 12, 12)) {
				Ui.rounded(context, sx - 1, sy - 1, sx + 13, sy + 13, 3, 0xFFFFFFFF);
			}

			Ui.rounded(context, sx, sy, sx + 12, sy + 12, 3, 0xFF000000 | swatches[i]);
		}

		Theme.write(context, textRenderer, Lang.t("Pinsel"), x + 1, brushY() + 4, Theme.muted());

		for (int i = 1; i <= 4; i++) {
			int bx = brushX(i);
			boolean active = brush == i;
			Theme.colored(context, bx, brushY(), bx + 16, brushY() + 16, 4, active ? Theme.accent() : over(bx, brushY(), 16, 16) ? Theme.off() : Theme.tile());
			Theme.label(context, textRenderer, String.valueOf(i), bx + 6, brushY() + 4, active ? Theme.onAccent() : Theme.text(), !active);
		}

		boolean changed = changed();
		button(context, Lang.t("Speichern"), saveY(), changed);
		button(context, Lang.t(discard ? "Wirklich verwerfen?" : changed ? "Verwerfen" : "Zurück"), saveY() + BUTTON + 3, false);
	}

	private int swatchX(int i) {
		return sideLeft() + i % 8 * (SIDE - 12) / 7;
	}

	private int brushX(int size) {
		return right - PAD - (5 - size) * 19 + 3;
	}

	private void button(DrawContext context, String label, int y, boolean strong) {
		boolean hovered = over(sideLeft(), y, SIDE, BUTTON);
		Theme.colored(context, sideLeft(), y, right - PAD, y + BUTTON, 6, strong ? Theme.accent() : hovered ? Theme.off() : Theme.tile());
		String text = Controls.fit(label, SIDE - 8);
		Theme.label(context, textRenderer, text, sideLeft() + (SIDE - textRenderer.getWidth(text)) / 2, y + 5, strong ? Theme.onAccent() : Theme.text(), !strong);
	}

	private String help() {
		if (discard) {
			return Lang.t("Nicht gespeichert! Noch einmal Esc verwirft alles");
		}

		for (int i = 0; i < 9; i++) {
			if (over(left + PAD, toolY(i), toolSize(), toolSize())) {
				return Lang.t(i < 4 ? Tool.values()[i].label : List.of(MIRRORS[mirror], "Rückgängig (Strg + Z)", "Wiederholen (Strg + Umschalt + Z)", "Zurück zum Anfang", "Alles leeren").get(i - 4));
			}
		}

		return Lang.t("Mausrad: Zoom, mittlere Taste: verschieben");
	}

	private boolean changed() {
		return sheets.stream().anyMatch(Sheet::changed);
	}

	/** Läuft jedes Bild, solange eine Maustaste unten ist. */
	private void dragging() {
		switch (drag) {
			case PAINT -> {
				int x = cellX(mouseX);
				int y = cellY(mouseY);

				if (x != lastX || y != lastY) {
					sheet().line(lastX, lastY, x, y, brush, mirror, tool == Tool.ERASER ? 0 : color());
					lastX = x;
					lastY = y;
					dirty = true;
				}
			}
			case PAN -> {
				panX += mouseX - grabX;
				panY += mouseY - grabY;
				grabX = mouseX;
				grabY = mouseY;
			}
			case SQUARE -> {
				saturation = part(mouseX - sideLeft(), squareSize());
				brightness = 1 - part(mouseY - areaTop(), squareSize());
				showHex();
			}
			case HUE -> {
				hue = Math.min(0.999f, part(mouseY - areaTop(), squareSize()));
				showHex();
			}
			case ALPHA -> alpha = Math.max(1, Math.round(part(mouseX - sideLeft(), SIDE) * 255));
			default -> {
			}
		}
	}

	private static float part(int at, int size) {
		return Math.max(0, Math.min(1, at / (float) (size - 1)));
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		int button = click.button();

		if (overArea()) {
			discard = false;
			setFocused(null);
			paint(button);
			return true;
		} else if (button != LEFT_BUTTON) {
			return super.mouseClicked(click, doubled);
		}

		int size = squareSize();

		if (over(sideLeft(), saveY() + BUTTON + 3, SIDE, BUTTON)) {
			close();
			return true;
		}

		discard = false;

		if (over(sideLeft(), saveY(), SIDE, BUTTON)) {
			if (changed()) {
				save.accept(sheets.stream().filter(Sheet::changed).toList());
			}

			back.run();
		} else if (over(sideLeft(), areaTop(), size, size)) {
			drag = Drag.SQUARE;
		} else if (over(sideLeft() + size + 2, areaTop(), STRIP + 4, size)) {
			drag = Drag.HUE;
		} else if (over(sideLeft(), alphaY() - 1, SIDE, STRIP + 2)) {
			drag = Drag.ALPHA;
		} else if (sheets.size() > 1 && over(arrowLeft(), top + PAD, 12, 14)) {
			open((index + sheets.size() - 1) % sheets.size());
		} else if (sheets.size() > 1 && over(areaRight() - 12, top + PAD, 12, 14)) {
			open((index + 1) % sheets.size());
		} else if (!tool() && !swatch()) {
			return super.mouseClicked(click, doubled);
		}

		return true;
	}

	private void paint(int button) {
		int x = cellX(mouseX);
		int y = cellY(mouseY);
		boolean inside = x >= 0 && y >= 0 && x < sheet().width && y < sheet().height;

		if (button == MIDDLE_BUTTON) {
			drag = Drag.PAN;
			grabX = mouseX;
			grabY = mouseY;
		} else if (button == RIGHT_BUTTON || tool == Tool.PICK) {
			int found = inside ? sheet().pixels[y * sheet().width + x] : 0;

			if (found >>> 24 > 0) {
				color(found);
				tool = button == RIGHT_BUTTON && tool != Tool.PICK ? tool : Tool.PEN;
			}
		} else if (tool == Tool.FILL) {
			if (inside) {
				sheet().remember();
				sheet().fill(x, y, color());
				keepColor();
				dirty = true;
			}
		} else {
			sheet().remember();
			sheet().dot(x, y, brush, mirror, tool == Tool.ERASER ? 0 : color());

			if (tool == Tool.PEN) {
				keepColor();
			}

			lastX = x;
			lastY = y;
			dirty = true;
			drag = Drag.PAINT;
		}
	}

	/** Gemalte Farben bleiben zum Wiederverwenden in der Palette. */
	private void keepColor() {
		int used = color();

		if (swatches.length < SWATCHES && Arrays.stream(swatches).noneMatch(other -> other == used)) {
			swatches = Arrays.copyOf(swatches, swatches.length + 1);
			swatches[swatches.length - 1] = used;
		}
	}

	private boolean tool() {
		for (int i = 0; i < 9; i++) {
			if (!over(left + PAD, toolY(i), toolSize(), toolSize())) {
				continue;
			}

			if (i < 4) {
				tool = Tool.values()[i];
			} else if (i == 4) {
				mirror = (mirror + 1) % 3;
			} else if (i < 7) {
				dirty |= sheet().step(i == 5);
			} else {
				sheet().remember();
				sheet().pixels = i == 7 ? sheet().original.clone() : new int[sheet().pixels.length];
				dirty = true;
			}

			return true;
		}

		return false;
	}

	private boolean swatch() {
		for (int i = 0; i < swatches.length; i++) {
			if (over(swatchX(i), swatchY() + i / 8 * 14, 12, 12)) {
				color(swatches[i]);
				return true;
			}
		}

		for (int i = 1; i <= 4; i++) {
			if (over(brushX(i), brushY(), 16, 16)) {
				brush = i;
				return true;
			}
		}

		return false;
	}

	@Override
	public boolean mouseReleased(Click click) {
		drag = Drag.NONE;
		return super.mouseReleased(click);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (!overArea() || vertical == 0) {
			return false;
		}

		double old = cell();
		double next = vertical > 0 ? Math.max(Math.floor(old) + 1, Math.floor(old * 1.25)) : Math.min(Math.ceil(old) - 1, Math.ceil(old / 1.25));
		next = Math.max(Math.min(1, fit()), Math.min(40, next));
		// Die Stelle unter der Maus bleibt beim Zoomen liegen.
		double atX = (mouseX - imageLeft()) / old;
		double atY = (mouseY - imageTop()) / old;
		zoom = next;
		panX += mouseX - (imageLeft() + atX * next);
		panY += mouseY - (imageTop() + atY * next);

		if (next <= fit()) {
			zoom = 0;
			panX = 0;
			panY = 0;
		}

		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		InputUtil.Key key = InputUtil.fromKeyCode(input);

		// Auf deutschen Tastaturen meldet das Spiel für Z die Taste Y, darum zählen beide.
		if (input.hasCtrl() && (key.equals(InputUtil.fromTranslationKey("key.keyboard.z")) || key.equals(InputUtil.fromTranslationKey("key.keyboard.y")))) {
			dirty |= sheet().step(!input.hasShift());
			return true;
		}

		return super.keyPressed(input);
	}

	@Override
	public void close() {
		if (changed() && !discard) {
			discard = true;
			return;
		}

		back.run();
	}

	@Override
	public void removed() {
		closeImage();

		if (square != null) {
			square.close();
			hues.close();
			square = null;
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
