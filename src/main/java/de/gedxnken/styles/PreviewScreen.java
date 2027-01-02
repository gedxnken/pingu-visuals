package de.gedxnken.styles;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/** Seite eines Moduls: oben die bewegte Vorschau mit allen Möglichkeiten, rechts die Farbe, unten die Regler. */
public final class PreviewScreen extends Fine {
	private static final int PAD = 8;
	private static final int HEADER = 38;
	private static final int LABEL = 13;
	private static final int GAP = 5;
	private static final int PICKER = 112;
	private static final int SQUARE = 82;
	private static final int HUE = 9;
	private static final int DOT = 10;
	private static final int DOT_STEP = 14;
	private static final int BUTTON = 16;
	private static final int SETTING_STEP = Controls.SETTING_HEIGHT + 4;
	private static final long FRAME_MS = 45;
	private static final String RESET = "Menüfarbe";
	/** Hier gibt es keine einzelne Farbe zu wählen. */
	private static final Set<String> COLORLESS = Set.of(Minis.MODULE, CleanFont.MODULE, "sky", "filter", "fire", "hud/clock", "hud/day", "reflections", "jumpBlocks", "hud/fps", "hud/ping", "hud/tps", "hud/coords",
			"hud/armor", "hud/totems", "hud/lag");

	private enum Drag {
		NONE, SQUARE, HUE
	}

	private record Variant(String label, String file, BooleanSupplier selected, Runnable choose) {
	}

	private final Screen parent;
	private final MenuEntry entry;
	private final String module;
	private final MenuEntry.Toggle toggle;
	private final Controls controls = new Controls();
	/** Fehlt bei Modulen, zu denen es nichts zu zeigen gibt. */
	private final boolean preview;
	private double settingScroll;
	private final boolean colorful;
	private final long opened = System.currentTimeMillis();
	private final List<Variant> variants;
	private final List<Canvas> canvases = new ArrayList<>();
	private final List<Raster> rasters = new ArrayList<>();
	private Canvas square;
	private Canvas hueBar;
	private float paintedHue = -1;
	private long lastFrame;
	private TextFieldWidget hexField;
	private boolean syncing;
	private float hue;
	private float saturation;
	private float value;
	private Drag drag = Drag.NONE;
	private double scroll;
	private int mouseX;
	private int mouseY;
	private int left;
	private int top;
	private int right;
	private int bottom;
	private int columns;
	private int tileWidth;
	private int tileHeight;

	PreviewScreen(Screen parent, MenuEntry entry) {
		super(Text.literal(entry.name()));
		this.parent = parent;
		this.entry = entry;
		module = entry.module() == null ? "" : entry.module();
		preview = !module.isEmpty() && !module.equals("fire");
		colorful = preview && !COLORLESS.contains(module);
		toggle = entry.control() instanceof MenuEntry.Toggle own ? own : null;
		variants = variants();
		readColor();
	}

	private List<Variant> variants() {
		StyleConfig config = StyleConfig.get();
		List<Variant> list = new ArrayList<>();

		switch (module) {
			case "aura" -> {
				for (int i = 0; i < Aura.NAMES.length; i++) {
					int model = i;
					list.add(new Variant(Aura.NAMES[i], "", () -> config.auraModel == model, () -> config.auraModel = model));
				}
			}
			case Minis.MODULE -> {
				List<String> names = Minis.names();

				for (int i = 0; i < names.size(); i++) {
					int model = i;
					list.add(new Variant(names.get(i), "", () -> config.miniModel == model, () -> config.miniModel = model));
				}
			}
			case "backbling" -> {
				for (int i = 0; i < Backbling.NAMES.length; i++) {
					int model = i;
					list.add(new Variant(Backbling.NAMES[i], "", () -> config.backblingModel == model,
							() -> config.backblingModel = model));
				}
			}
			case Morphs.MODULE -> {
				for (int i = 0; i < Morphs.FIGURES.size(); i++) {
					int model = i;
					list.add(new Variant(Morphs.FIGURES.get(i).name(), "", () -> config.morphModel == model, () -> config.morphModel = model));
				}
			}
			case TotemPop.GHOST -> {
				for (int i = 0; i < TotemPop.STYLES.length; i++) {
					int style = i;
					list.add(new Variant(TotemPop.STYLES[i], "", () -> config.totemStyle == style, () -> config.totemStyle = style));
				}
			}
			case TotemPop.PARTICLES -> {
				for (int i = 0; i < TotemPop.SHAPES.length; i++) {
					int shape = i;
					list.add(new Variant(TotemPop.SHAPES[i], "", () -> config.totemShape == shape, () -> config.totemShape = shape));
				}
			}
			case Wings.PLAIN -> {
				for (int i = 0; i < WingModels.WINGS.size(); i++) {
					int model = i;
					list.add(new Variant(WingModels.WINGS.get(i).name(), "", () -> config.wingModel == model, () -> config.wingModel = model));
				}
			}
			case Wings.SPECIAL -> {
				for (int i = 0; i < WingModels.ELYTRA.size(); i++) {
					int model = i;
					list.add(new Variant(WingModels.ELYTRA.get(i).name(), "", () -> config.elytraModel == model,
							() -> config.elytraModel = model));
				}
			}
			case "filter" -> {
				for (int i = 0; i < PostEffects.FILTERS.length; i++) {
					int filter = i;
					list.add(new Variant(PostEffects.FILTERS[i], "", () -> config.filter == filter, () -> config.filter = filter));
				}
			}
			case "butterfly" -> {
				for (int i = 0; i < ButterflyKnife.STYLES.length; i++) {
					int style = i;
					list.add(new Variant(ButterflyKnife.STYLES[i], "", () -> config.butterflyStyle == style, () -> config.butterflyStyle = style));
				}
			}
			case Crosshair.MODULE -> {
				for (int i = 0; i < Crosshair.SHAPES.length; i++) {
					int shape = i;
					list.add(new Variant(Crosshair.SHAPES[i], "", () -> config.crosshairShape == shape, () -> config.crosshairShape = shape));
				}
			}
			case Names.MODULE -> {
				for (int i = 0; i < Names.PALETTES.length; i++) {
					int palette = i;
					list.add(new Variant(Names.PALETTES[i], "", () -> config.namePalette == palette, () -> config.namePalette = palette));
				}
			}
			case CleanFont.MODULE -> {
				List<String> files = new ArrayList<>(List.of(CleanFont.FILES));
				files.addAll(CleanFont.own());

				for (int i = 0; i < files.size(); i++) {
					String file = files.get(i);
					list.add(new Variant(i < CleanFont.NAMES.length ? CleanFont.NAMES[i] : file, file, () -> config.fontFile.equals(file), () -> {
						config.fontFile = file;
						config.cleanFont = true;
					}));
				}
			}
			case "outline" -> {
				for (int i = 0; i < PostEffects.OUTLINES.length; i++) {
					int style = i;
					list.add(new Variant(PostEffects.OUTLINES[i], "", () -> config.outlineStyle == style,
							() -> config.outlineStyle = style));
				}
			}
			case "sky" -> {
				for (String file : SkyRenderer.files()) {
					list.add(new Variant(file, file, () -> SkySides.chosen(file), () -> {
						SkySides.toggle(file);
						SkyRenderer.reload();
					}));
				}
			}
			case "hitboxPlayer", "hitboxMob", "hitboxCrystal", "hitboxItem", "hitboxOther" -> {
				Hitboxes.Settings settings = Hitboxes.settings(Hitboxes.group(module));

				for (int i = 0; i < Hitboxes.STYLES.length; i++) {
					int style = i;
					list.add(new Variant(Hitboxes.STYLES[i], "", () -> settings.style == style, () -> settings.style = style));
				}
			}
			default -> list.add(new Variant(null, "", () -> false, () -> {
			}));
		}

		return list;
	}

	/** Viele Bilder: Die Regler bekommen nur zwei Reihen, der Rest gehört der Auswahl. */
	private boolean compact() {
		return wings() || module.startsWith("totem");
	}

	/** Hier stehen viele Schalter, dafür reicht eine flache Vorschau. */
	private boolean wanted() {
		return module.equals(ElytraFirst.MODULE) || module.startsWith(ElytraFirst.ITEM) || module.equals(Aim.MODULE);
	}

	private boolean wings() {
		return Wings.owns(module);
	}

	/** Diese Vorschauen zeichnet das Spiel selbst statt der Software-Renderer. */
	private boolean direct() {
		return module.startsWith("hud/") && !wanted();
	}

	@Override
	protected void build() {
		release();
		double size = StyleConfig.get().tune("style.size");
		int panelWidth = Math.min((int) (StyleMenu.WIDTH * size), width - 12);
		int panelHeight = Math.min((int) (StyleMenu.HEIGHT * size), height - 12);
		left = (width - panelWidth) / 2;
		right = left + panelWidth;

		if (!preview) {
			// Nur Regler: Das Fenster wird so klein, wie es geht.
			panelHeight = Math.min(panelHeight, HEADER + settingsHeight() + PAD);
		}

		top = (height - panelHeight) / 2;
		bottom = top + panelHeight;
		layoutTiles();

		if (colorful) {
			square = new Canvas(PICKER * 2, SQUARE * 2, 8);
			hueBar = new Canvas(PICKER * 2, HUE * 2, 8);
			hueBar.paint((x, y) -> Color.HSBtoRGB((float) x / hueBar.width, 1, 1));
			paintedHue = -1;
			hexField = new TextFieldWidget(textRenderer, pickerX() + 23, hexY() + 5, PICKER - 28, 10, Text.literal("Hex-Farbe"));
			Theme.input(hexField);
			hexField.setMaxLength(7);
			writeHex();
			hexField.setChangedListener(this::readHex);
			addDrawableChild(hexField);
		}
	}

	private void layoutTiles() {
		if (!preview) {
			return;
		}

		int space = areaRight() - areaLeft();
		int free = areaBottom() - areaTop();
		int count = variants.size();
		boolean row = module.startsWith("hitbox");
		columns = row ? count : count == 1 ? 1 : count == 2 || space < 210 ? 2 : 3;
		int rows = (count + columns - 1) / columns;
		tileWidth = (space - (columns - 1) * GAP) / columns;

		if (count == 1) {
			tileHeight = free;
		} else if (row) {
			tileHeight = Math.min(tileWidth * 3 / 2, free - LABEL);
		} else if (module.equals("sky") || module.equals(CleanFont.MODULE) || module.equals(Names.MODULE)) {
			tileHeight = tileWidth / 2;
		} else if (compact()) {
			tileHeight = tileWidth * 4 / 5;
		} else {
			// Alles auf eine Seite, solange die Bilder dabei groß genug bleiben.
			tileHeight = Math.max(64, Math.min(tileWidth * 3 / 2, (free - (rows - 1) * GAP) / rows - LABEL));
		}

		if (!direct()) {
			int scale = Math.max(1, Math.min(2, MinecraftClient.getInstance().getWindow().getScaleFactor()));

			// Große Vorschauen in einfacher Auflösung, sonst ruckelt das Menü.
			if (tileWidth * tileHeight > 60_000) {
				scale = 1;
			}

			for (int i = 0; i < count; i++) {
				canvases.add(new Canvas(tileWidth * scale, tileHeight * scale, 6 * scale));
				rasters.add(new Raster(tileWidth * scale, tileHeight * scale));
			}
		}

		lastFrame = 0;
	}

	private void release() {
		canvases.forEach(Canvas::close);
		canvases.clear();
		rasters.clear();

		if (square != null) {
			square.close();
			hueBar.close();
			square = null;
			hueBar = null;
		}
	}

	@Override
	public void removed() {
		release();
		Scenes.clear();
	}

	@Override
	public void close() {
		StyleConfig.get().save();
		MinecraftClient.getInstance().setScreen(parent);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	private int areaLeft() {
		return left + PAD;
	}

	private int areaRight() {
		return colorful ? pickerX() - PAD : right - PAD;
	}

	private int areaTop() {
		return top + HEADER;
	}

	private int areaBottom() {
		return preview ? settingsTop() - (entry.settings().isEmpty() ? 0 : PAD) : top + HEADER;
	}

	private int settingColumns() {
		return areaRight() - areaLeft() >= 250 ? 2 : 1;
	}

	private int settingWidth() {
		return (areaRight() - areaLeft() - (settingColumns() - 1) * GAP) / settingColumns();
	}

	/** Ganze Höhe aller Regler, auch wenn nicht alle auf die Seite passen. */
	private int settingsHeight() {
		int count = entry.settings().size();
		return count == 0 ? 0 : (count + settingColumns() - 1) / settingColumns() * SETTING_STEP - 4;
	}

	/** Die Vorschau behält mindestens die Hälfte. */
	private int settingsTop() {
		int space = bottom - PAD - top - HEADER;
		return preview ? bottom - PAD - Math.min(settingsHeight(), Math.max(SETTING_STEP * 2 - 4, wanted() ? space - 84 : compact() ? 0 : space / 2)) : top + HEADER;
	}

	private int settingX(int index) {
		return areaLeft() + index % settingColumns() * (settingWidth() + GAP);
	}

	private int settingY(int index) {
		return settingsTop() + index / settingColumns() * SETTING_STEP - (int) settingScroll;
	}

	private int settingAt() {
		if (mouseY >= settingsTop() && mouseY < bottom - PAD + 1) {
			for (int i = 0; i < entry.settings().size(); i++) {
				if (over(settingX(i), settingY(i), settingWidth(), Controls.SETTING_HEIGHT)) {
					return i;
				}
			}
		}

		return -1;
	}

	private void settings(DrawContext context) {
		int view = bottom - PAD - settingsTop();
		settingScroll = Math.max(0, Math.min(settingScroll, settingsHeight() - view));
		int hovered = settingAt();
		context.enableScissor(areaLeft(), settingsTop(), areaRight() + 1, bottom - PAD + 1);

		for (int i = 0; i < entry.settings().size(); i++) {
			controls.setting(context, entry.settings().get(i), settingX(i), settingY(i), settingWidth(), i == hovered);
		}

		context.disableScissor();

		if (settingsHeight() > view) {
			int size = Math.max(12, view * view / settingsHeight());
			int y = settingsTop() + (int) (settingScroll / (settingsHeight() - view) * (view - size));
			Ui.rounded(context, areaRight() + 3, y, areaRight() + 5, y + size, 1, Theme.off());
		}
	}

	private int pickerX() {
		return right - PAD - PICKER;
	}

	private int hueY() {
		return areaTop() + SQUARE + 5;
	}

	private int hexY() {
		return hueY() + HUE + 6;
	}

	private int dotsY() {
		return hexY() + 24;
	}

	private int resetY() {
		return dotsY() + DOT + 8;
	}

	private int switchLeft() {
		return right - PAD - 22;
	}

	private int tileX(int index) {
		return areaLeft() + index % columns * (tileWidth + GAP);
	}

	private int tileY(int index) {
		return areaTop() + index / columns * (tileHeight + LABEL + GAP) - (int) scroll;
	}

	private boolean over(int x, int y, int boxWidth, int boxHeight) {
		return mouseX >= x && mouseX < x + boxWidth && mouseY >= y && mouseY < y + boxHeight;
	}

	private int tileAt() {
		if (preview && variants.size() > 1 && over(areaLeft(), areaTop(), areaRight() - areaLeft(), areaBottom() - areaTop())) {
			for (int i = 0; i < variants.size(); i++) {
				if (over(tileX(i), tileY(i), tileWidth, tileHeight + LABEL)) {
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

		controls.frame(mouseX);

		if (drag != Drag.NONE) {
			pick();
		}

		Theme.window(context, left, top, right, bottom);
		header(context);

		if (preview) {
			tiles(context);
		}

		settings(context);

		if (colorful) {
			picker(context);
		}

		// Zeichnet das Hex-Feld über dem Fenster.
		super.draw(context, mouseX, mouseY, delta);
	}

	private void header(DrawContext context) {
		boolean back = over(left + PAD - 2, top + PAD, 22, 22);
		Ui.rounded(context, left + PAD - 1, top + PAD + 1, left + PAD + 19, top + PAD + 21, 5, back ? Theme.off() : Theme.tile());
		Ui.icon(context, "back", left + PAD + 4, top + PAD + 6, 10, Theme.text());
		int textX = left + PAD + 28;
		int space = (toggle == null ? right - PAD : switchLeft() - 8) - textX;
		int hovered = settingAt();
		String help = module.equals("sky") ? Lang.t("Klick mehrere Bilder an, dann bekommt jedes seine eigene Seite") : entry.help();

		if (hovered >= 0) {
			MenuEntry setting = entry.settings().get(hovered);
			help = setting.help() + (setting.control() instanceof MenuEntry.Slider ? Lang.t(". Rechtsklick setzt zurück") : "");
		}

		Theme.write(context, textRenderer, Controls.fit(entry.title(), space), textX, top + PAD + 2, Theme.text());
		Theme.write(context, textRenderer, Controls.fit(help, space), textX, top + PAD + 13, Theme.muted());

		if (toggle != null) {
			Controls.knob(context, switchLeft(), top + PAD + 6, controls.animate("module", toggle.value().getAsBoolean() ? 1 : 0));
		}
	}

	private void button(DrawContext context, String label, int x1, int y, int x2, boolean active) {
		boolean hovered = active && over(x1, y, x2 - x1, BUTTON);
		Theme.colored(context, x1, y, x2, y + BUTTON, Theme.glass() ? 8 : 5, hovered ? Theme.off() : Theme.tile());
		Theme.write(context, textRenderer, label, (x1 + x2 - textRenderer.getWidth(label) + 1) / 2, y + 4,
				active ? Theme.text() : Theme.muted());
	}

	private void tiles(DrawContext context) {
		int free = areaBottom() - areaTop();
		int rows = (variants.size() + columns - 1) / columns;
		int content = variants.size() == 1 ? free : rows * (tileHeight + LABEL + GAP) - GAP;
		scroll = Math.max(0, Math.min(scroll, content - free));
		long now = System.currentTimeMillis();
		boolean repaint = now - lastFrame >= FRAME_MS;
		int hovered = tileAt();
		context.enableScissor(areaLeft() - 2, areaTop() - 2, areaRight() + 2, areaBottom() + 2);

		for (int i = 0; i < variants.size(); i++) {
			int x = tileX(i);
			int y = tileY(i);

			if (y + tileHeight + LABEL < areaTop() || y > areaBottom()) {
				continue;
			}

			Variant variant = variants.get(i);
			boolean selected = variant.selected().getAsBoolean();

			if (selected || i == hovered) {
				Ui.rounded(context, x - 2, y - 2, x + tileWidth + 2, y + tileHeight + 2, 8,
						selected ? Theme.accent() : Theme.off());
			}

			if (direct()) {
				drawDirect(context, i, x, y);
			} else {
				if (repaint) {
					Raster raster = rasters.get(i);
					Scenes.draw(raster, module, i, variant.file(), (now - opened) / 1000.0);
					canvases.get(i).paint(raster::argb);
				}

				canvases.get(i).draw(context, x, y, tileWidth, tileHeight);

				if (module.equals(ElytraFirst.MODULE) && StyleConfig.get().wantedHud && MinecraftClient.getInstance().player != null) {
					Hud.WIDGETS.stream().filter(widget -> widget.id().equals("elytra")).forEach(widget -> widget.draw(context, x + 8, y + 8, true));
				}
			}

			if (variant.label() != null) {
				String label = Controls.fit(module.equals("sky") && SkySides.active() && selected ? SkySides.where(variant.file()) : Lang.t(variant.label()), tileWidth);
				Theme.write(context, textRenderer, label, x + (tileWidth - textRenderer.getWidth(label)) / 2,
						y + tileHeight + 4, selected ? Theme.text() : Theme.muted());
			}
		}

		context.disableScissor();

		if (repaint) {
			lastFrame = now;
		}
	}

	private void drawDirect(DrawContext context, int index, int x, int y) {
		int x2 = x + tileWidth;
		int y2 = y + tileHeight;
		// Angedeutete Landschaft, damit man sieht, wie durchsichtig die Flächen sind.
		Ui.rounded(context, x, y, x2, y2, 6, 0xFF5D83B5);
		Ui.rounded(context, x, y + tileHeight * 11 / 20, x2, y2, 6, 0xFF56763F);
		context.fill(x, y + tileHeight * 11 / 20, x2, y + tileHeight * 13 / 20, 0xFF6A8E4C);

		Hud.Widget widget = Hud.WIDGETS.stream().filter(other -> module.equals("hud/" + other.id())).findFirst().orElseThrow();

		if (MinecraftClient.getInstance().player != null) {
			widget.draw(context, (x + x2 - widget.scaledWidth()) / 2, (y + y2 - widget.scaledHeight()) / 2, true);
		}
	}

	private void picker(DrawContext context) {
		int x = pickerX();

		if (paintedHue != hue) {
			paintedHue = hue;
			square.paint((px, py) -> Color.HSBtoRGB(hue, (float) px / (square.width - 1), 1 - (float) py / (square.height - 1)));
		}

		square.draw(context, x, areaTop(), PICKER, SQUARE);
		int knobX = x + Math.round(saturation * (PICKER - 1));
		int knobY = areaTop() + Math.round((1 - value) * (SQUARE - 1));
		int picked = Color.HSBtoRGB(hue, saturation, value);
		knob(context, knobX, knobY, picked);

		hueBar.draw(context, x, hueY(), PICKER, HUE);
		knob(context, x + Math.round(hue * (PICKER - 1)), hueY() + HUE / 2, Color.HSBtoRGB(hue, 1, 1));

		Theme.field(context, x, hexY(), x + PICKER, hexY() + 18);
		int current = 0xFF000000 | current();
		Ui.rounded(context, x + 4, hexY() + 4, x + 18, hexY() + 14, 3, current);

		for (int i = 0; i <= StyleConfig.RAINBOW; i++) {
			int dotX = x + i * DOT_STEP;

			if (isPreset(i)) {
				Ui.rounded(context, dotX - 1, dotsY() - 1, dotX + DOT + 1, dotsY() + DOT + 1, 6, Theme.text());
			}

			if (i == StyleConfig.RAINBOW) {
				Ui.rainbow(context, dotX, dotsY(), DOT);
			} else {
				Ui.rounded(context, dotX, dotsY(), dotX + DOT, dotsY() + DOT, 5, 0xFF000000 | StyleConfig.COLORS[i]);
			}
		}

		button(context, Lang.t(wings() ? "Originalfarbe" : StyleConfig.general(module) != null ? "Wie alle" : RESET), x, resetY(), x + PICKER, StyleConfig.get().hasOwn(module));
	}

	private static void knob(DrawContext context, int x, int y, int color) {
		Ui.rounded(context, x - 5, y - 5, x + 5, y + 5, 5, 0xFF141416);
		Ui.rounded(context, x - 4, y - 4, x + 4, y + 4, 4, 0xFFFFFFFF);
		Ui.rounded(context, x - 3, y - 3, x + 3, y + 3, 3, color | 0xFF000000);
	}

	private int current() {
		return module.startsWith("hud/") && !StyleConfig.get().hasOwn(module) ? Theme.accent() & 0xFFFFFF : StyleConfig.get().rgb(module, 0);
	}

	private boolean isPreset(int index) {
		StyleConfig config = StyleConfig.get();

		Integer own = config.colors.get(module);
		return own != null && own == (index == StyleConfig.RAINBOW ? StyleConfig.OWN_RAINBOW : StyleConfig.COLORS[index]);
	}

	private void setColor(int rgb) {
		StyleConfig config = StyleConfig.get();

		config.colors.put(module, rgb);
		ownColor(config);
	}

	/** Wer beim Namen eine Farbe wählt, will sie auch sehen und nicht mehr die fertige Mischung. */
	private void ownColor(StyleConfig config) {
		if (module.equals(Names.MODULE)) {
			config.namePalette = 0;
		}
	}

	private void usePreset(int index) {
		StyleConfig config = StyleConfig.get();

		config.colors.put(module, index == StyleConfig.RAINBOW ? StyleConfig.OWN_RAINBOW : StyleConfig.COLORS[index]);
		ownColor(config);

		readColor();
		writeHex();
	}

	/** Stellt Farbfeld und Regler auf die geltende Farbe. */
	private void readColor() {
		int rgb = current();
		float[] hsb = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);

		// Grau hat keinen Farbton, dann bleibt der alte stehen.
		if (hsb[1] > 0.001f && hsb[2] > 0.001f) {
			hue = hsb[0];
		}

		saturation = hsb[1];
		value = hsb[2];
	}

	private void writeHex() {
		syncing = true;
		boolean rainbow = StyleConfig.get().rainbow(module);
		hexField.setText(rainbow ? "" : String.format(Locale.ROOT, "#%06X", current()));
		syncing = false;
	}

	private void readHex(String text) {
		String hex = text.startsWith("#") ? text.substring(1) : text;

		if (!syncing && hex.matches("[0-9a-fA-F]{6}")) {
			setColor(Integer.parseInt(hex, 16));
			readColor();
		}
	}

	private void pick() {
		float x = Math.max(0, Math.min(1, (float) (mouseX - pickerX()) / (PICKER - 1)));

		if (drag == Drag.HUE) {
			hue = Math.min(0.9999f, x);
		} else {
			saturation = x;
			value = 1 - Math.max(0, Math.min(1, (float) (mouseY - areaTop()) / (SQUARE - 1)));
		}

		setColor(Color.HSBtoRGB(hue, saturation, value) & 0xFFFFFF);
		writeHex();
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (over(left + PAD - 2, top + PAD, 22, 22)) {
			close();
			return true;
		}

		int setting = settingAt();
		int tile = tileAt();

		if (setting >= 0) {
			controls.click(entry.settings().get(setting), settingX(setting), settingWidth(), mouseX, click.button());
		} else if (toggle != null && over(switchLeft() - 4, top + PAD + 2, 28, 18)) {
			toggle.change().accept(!toggle.value().getAsBoolean());
		} else if (tile >= 0) {
			variants.get(tile).choose().run();

			if (wings()) {
				// Die Farbwahl zeigt die Originalfarbe des neuen Flügels.
				readColor();
				writeHex();
			}
		} else if (colorful && over(pickerX(), areaTop(), PICKER, SQUARE)) {
			drag = Drag.SQUARE;
		} else if (colorful && over(pickerX(), hueY() - 2, PICKER, HUE + 4)) {
			drag = Drag.HUE;
		} else if (colorful && over(pickerX(), dotsY() - 2, DOT_STEP * 8, DOT + 4)) {
			usePreset((mouseX - pickerX()) / DOT_STEP);
		} else if (colorful && over(pickerX(), resetY(), PICKER, BUTTON)) {
			StyleConfig.get().colors.remove(module);
			readColor();
			writeHex();
		} else {
			return super.mouseClicked(click, doubled);
		}

		StyleConfig.get().save();
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (controls.release() || drag != Drag.NONE) {
			drag = Drag.NONE;
			StyleConfig.get().save();
			return true;
		}

		return super.mouseReleased(click);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		// Die Grenzen setzt tiles(), dort ist die Inhaltshöhe bekannt.
		if (mouseY >= settingsTop()) {
			settingScroll -= vertical * 20;
		} else {
			scroll -= vertical * 20;
		}

		return true;
	}
}
