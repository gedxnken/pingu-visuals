package de.gedxnken.styles;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

import javax.imageio.ImageIO;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Stellt das Motiv eines Himmelsbildes frei: erst ausschneiden, dann aussuchen, wie es am Himmel steht. */
final class CutScreen extends Fine {
	private static final int PAD = 9;
	private static final int HEAD = 24;
	private static final int BUTTON = 18;
	private static final int STEP = Controls.SETTING_HEIGHT + 2;
	private static final int MAX_SIZE = 512;
	private static final int UNDO = 30;
	private static final int LEFT_CONTROL = 341;
	private static final int RIGHT_BUTTON = 1;
	private static final int MIDDLE_BUTTON = 2;
	private static final String[] TABS = {"1. Ausschneiden", "2. Am Himmel"};
	private static final String[] TOOLS = {"eraser", "pen", "wand"};
	private static final String[] TOOL_HELP = {"Hintergrund wegmalen", "Motiv zurückholen", "Zauberstab: Klick entfernt die ganze Farbfläche"};
	private static final String[] BACK_ICONS = {"star", "palette", "aurora", "sun", "image"};
	private static final String[] ACTIONS = {"undo", "redo", "swap", "eye", "trash"};
	private static final String[] ACTION_HELP = {"Rückgängig (Strg + Z)", "Wiederholen (Strg + Umschalt + Z)", "Umkehren", "Nur das Ergebnis zeigen", "Alles zurücksetzen"};

	private enum Drag {
		NONE, PAINT, PAN, LOOK
	}

	private record State(byte[] mask, byte[] marks) {
	}

	private final Screen parent;
	private final String file;
	private final BufferedImage source;
	private final int w;
	private final int h;
	private final int[] pixels;
	private byte[] mask;
	private byte[] marks;
	private final Deque<State> undo = new ArrayDeque<>();
	private final Deque<State> redo = new ArrayDeque<>();
	private final boolean first;
	private boolean changed;
	private boolean working;
	/** Zählt jede Änderung an der Maske, damit die Vorschau weiß, wann sie neu rechnen muss. */
	private int version;
	private boolean discard;
	private boolean closed;

	private final Controls controls = new Controls();
	private final List<MenuEntry> cutting = new ArrayList<>();
	private final List<MenuEntry> placing = new ArrayList<>();
	private int page;
	private int tool;
	private int size = 24;
	private int exact = 30;
	private boolean edges = true;
	private boolean result;

	private Canvas image;
	private boolean dirty = true;
	private double zoom;
	private double panX;
	private double panY;

	private Canvas preview;
	private Raster raster;
	private BufferedImage backdrop;
	private CutOut.Motif motif;
	private String built = "";
	private String shown = "";
	private double lookYaw;
	private double lookPitch = -24;

	private Drag drag = Drag.NONE;
	private boolean keep;
	private int lastX;
	private int lastY;
	private double grabX;
	private double grabY;
	private int left;
	private int top;
	private int right;
	private int bottom;
	private int mouseX;
	private int mouseY;

	/** Öffnet das gerade gewählte Himmelsbild. */
	static void open() {
		open(StyleConfig.get().skyFile);
	}

	static void open(String file) {
		MinecraftClient client = MinecraftClient.getInstance();
		Screen parent = client.currentScreen;

		if (file.equals(SkyRenderer.BUILT_IN)) {
			GedxnkenStyles.message(Lang.t("Such zuerst ein eigenes Bild aus. Der Nachthimmel hat kein Motiv."));
			return;
		}

		GedxnkenStyles.WORKER.execute(() -> {
			try {
				BufferedImage source = SkyRenderer.read(file);
				Path saved = SkyRenderer.mask(file);
				BufferedImage mask = Files.exists(saved) ? ImageIO.read(saved.toFile()) : null;
				GedxnkenStyles.onClientThread(() -> {
					// Wer inzwischen woanders ist, soll nicht herausgerissen werden.
					if (client.currentScreen == parent) {
						client.setScreen(new CutScreen(parent, file, source, mask));
					}
				});
			} catch (Exception | OutOfMemoryError e) {
				GedxnkenStyles.LOGGER.warn("Himmel {} nicht zum Ausschneiden geöffnet", file, e);
				GedxnkenStyles.onClientThread(() -> GedxnkenStyles.message(Lang.t("Himmel") + " \"" + file + "\" " + Lang.t("konnte nicht geladen werden.")));
			}
		});
	}

	CutScreen(Screen parent, String file, BufferedImage source, BufferedImage saved) {
		super(Text.literal("Motiv freistellen"));
		this.parent = parent;
		this.file = file;
		this.source = source;
		BufferedImage small = CutOut.limited(source, MAX_SIZE);
		w = small.getWidth();
		h = small.getHeight();
		pixels = small.getRGB(0, 0, w, h, null, 0, w);
		mask = new byte[w * h];
		marks = new byte[w * h];
		first = saved == null;
		Arrays.fill(mask, (byte) 255);

		if (saved != null) {
			BufferedImage same = CutOut.argb(saved, w, h);

			for (int i = 0; i < mask.length; i++) {
				mask[i] = (byte) (same.getRGB(i % w, i / w) & 255);
			}
		}

		StyleConfig config = StyleConfig.get();

		if (first) {
			// Das Motiv soll gleich da stehen, wo man hinschaut.
			turn();
			automatic();
		}

		cutting.add(new MenuEntry("", "Automatik", "Sucht das Motiv selbst und beachtet, was du gemalt hast", "", new MenuEntry.Action(() -> working ? "Rechnet" : "Start", this::automatic)));
		cutting.add(MenuEntry.slider("Pinsel", "Wie groß der Pinsel ist, geht auch mit Strg + Mausrad", () -> size, v -> size = v, 2, 100, 2, "", 24));
		cutting.add(MenuEntry.slider("Farbtoleranz", "Wie ähnlich Farben sein müssen, für Zauberstab und Kanten-Hilfe", () -> exact, v -> exact = v, 5, 100, 5, "", 30));
		cutting.add(MenuEntry.option("Kanten-Hilfe", "Der Pinsel malt nicht über Farbkanten hinaus", () -> edges, v -> edges = v));
		placing.add(new MenuEntry("", "Bild dahinter", "Ein zweites Bild aus deinem Ordner, Klick wechselt", "", new MenuEntry.Action(() -> Controls.fit(config.skyOther.isEmpty() ? SkyRenderer.BUILT_IN : config.skyOther, 62), this::nextOther)));
		placing.add(MenuEntry.tune("sky.size", "Größe", "Wie groß das Motiv am Himmel ist", 30, 200));
		placing.add(MenuEntry.tune("sky.height", "Höhe", "Schiebt das Motiv hoch oder runter", 50, 150));
		placing.add(MenuEntry.slider("Wie oft", "So oft steht es rundherum", () -> config.skyCount, v -> config.skyCount = v, 1, 6, 1, "x", 1));
		placing.add(MenuEntry.slider("Richtung", "0 ist Süden, 90 Westen, 180 Norden, 270 Osten", () -> config.skyTurn, v -> {
			config.skyTurn = v;
			lookYaw = v - 180;
		}, 0, 355, 5, "°", 180));
		placing.add(new MenuEntry("", "Vor mich stellen", "Dreht das Motiv dahin, wo du gerade hinschaust", "", new MenuEntry.Action(() -> "Los", this::turn)));
		lookYaw = config.skyTurn - 180;
	}

	private void turn() {
		MinecraftClient client = MinecraftClient.getInstance();

		if (client.player != null) {
			StyleConfig.get().skyTurn = Math.floorMod(Math.round(client.gameRenderer.getCamera().getYaw() / 5) * 5, 360);
			lookYaw = StyleConfig.get().skyTurn - 180;
		}
	}

	private void nextOther() {
		List<String> files = SkyRenderer.files().stream().filter(name -> !name.equals(file)).toList();

		if (!files.isEmpty()) {
			StyleConfig.get().skyOther = files.get((files.indexOf(StyleConfig.get().skyOther) + 1) % files.size());
		}
	}

	/** Läuft nebenher; was in der Zwischenzeit gemalt wurde, zählt trotzdem. */
	private void automatic() {
		if (working) {
			return;
		}

		working = true;
		byte[] strokes = marks.clone();
		GedxnkenStyles.WORKER.execute(() -> {
			byte[] found;

			try {
				found = CutOut.auto(pixels, w, h, strokes);
			} catch (RuntimeException | OutOfMemoryError e) {
				GedxnkenStyles.LOGGER.warn("Motiv nicht gefunden", e);
				found = null;
			}

			byte[] done = found;
			GedxnkenStyles.onClientThread(() -> {
				working = false;

				if (done != null && !closed) {
					remember();

					for (int i = 0; i < done.length; i++) {
						mask[i] = marks[i] == CutOut.AWAY ? 0 : marks[i] == CutOut.KEEP ? (byte) 255 : done[i];
					}
				}
			});
		});
	}

	private void remember() {
		undo.push(new State(mask.clone(), marks.clone()));
		redo.clear();
		version++;
		changed = true;
		dirty = true;

		if (undo.size() > UNDO) {
			undo.removeLast();
		}
	}

	private void step(boolean back) {
		Deque<State> from = back ? undo : redo;

		if (!from.isEmpty()) {
			(back ? redo : undo).push(new State(mask, marks));
			State state = from.pop();
			mask = state.mask;
			marks = state.marks;
			version++;
			changed = true;
			dirty = true;
		}
	}

	private BufferedImage maskImage() {
		BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);

		for (int i = 0; i < mask.length; i++) {
			result.setRGB(i % w, i / w, (mask[i] & 255) * 0x010101);
		}

		return result;
	}

	@Override
	protected void build() {
		int panelWidth = Math.min(height > 480 ? 720 : 470, width - 12);
		int panelHeight = Math.min(height > 480 ? 440 : 290, height - 12);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		right = left + panelWidth;
		bottom = top + panelHeight;
		release();
	}

	private int side() {
		return Math.max(130, Math.min(180, (right - left) * 3 / 10));
	}

	private int sideLeft() {
		return right - PAD - side();
	}

	private int areaLeft() {
		return left + PAD;
	}

	private int areaTop() {
		return top + PAD + HEAD;
	}

	private int areaRight() {
		return sideLeft() - 8;
	}

	private int areaBottom() {
		return bottom - PAD - 13;
	}

	private int saveY() {
		return bottom - PAD - BUTTON;
	}

	private int entriesTop() {
		return page == 0 ? areaTop() + 2 * (BUTTON + 4) + 2 : areaTop() + BUTTON + 18;
	}

	private List<MenuEntry> entries() {
		// Das zweite Bild gibt es nur, wenn es auch zu sehen ist.
		return page == 0 ? cutting : placing.stream().filter(entry -> !entry.name().equals("Bild dahinter") || StyleConfig.get().skyBack == SkyMotif.OTHER).toList();
	}

	/** In kleinen Fenstern rücken die Zeilen etwas zusammen. */
	private int entryY(int i) {
		int step = Math.min(STEP, (saveY() - 3 - entriesTop()) / Math.max(1, entries().size()));
		return entriesTop() + i * step;
	}

	private int hoveredEntry() {
		for (int i = entries().size() - 1; i >= 0; i--) {
			if (over(sideLeft(), entryY(i), side(), Controls.SETTING_HEIGHT)) {
				return i;
			}
		}

		return -1;
	}

	private boolean over(int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private boolean overArea() {
		return over(areaLeft(), areaTop(), areaRight() - areaLeft(), areaBottom() - areaTop());
	}

	private double cell() {
		return zoom == 0 ? Math.min((areaRight() - areaLeft()) / (double) w, (areaBottom() - areaTop()) / (double) h) : zoom;
	}

	private double imageLeft() {
		return (areaLeft() + areaRight()) / 2.0 - w * cell() / 2 + panX;
	}

	private double imageTop() {
		return (areaTop() + areaBottom()) / 2.0 - h * cell() / 2 + panY;
	}

	private int cellX() {
		return (int) Math.floor((mouseX - imageLeft()) / cell());
	}

	private int cellY() {
		return (int) Math.floor((mouseY - imageTop()) / cell());
	}

	@Override
	protected void draw(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		controls.frame(mouseX);
		dragging();
		Theme.window(context, left, top, right, bottom);

		for (int i = 0; i < TABS.length; i++) {
			pill(context, Lang.t(TABS[i]), tabX(i), top + PAD - 1, tabWidth(), page == i, over(tabX(i), top + PAD - 1, tabWidth(), BUTTON));
		}

		Theme.write(context, textRenderer, Controls.fit(file, right - PAD - tabX(2) - 4), tabX(2) + 4, top + PAD + 4, Theme.muted());
		Ui.rounded(context, areaLeft() - 2, areaTop() - 2, areaRight() + 2, areaBottom() + 2, 4, 0xFF0C0C0E);
		context.enableScissor(areaLeft(), areaTop(), areaRight(), areaBottom());

		if (page == 0) {
			picture(context);
		} else {
			sky(context);
		}

		context.disableScissor();

		if (page == 0) {
			for (int i = 0; i < TOOLS.length; i++) {
				square(context, TOOLS[i], toolX(i, TOOLS.length), areaTop(), toolWidth(TOOLS.length), tool == i, true);
			}

			for (int i = 0; i < ACTIONS.length; i++) {
				boolean usable = i == 0 ? !undo.isEmpty() : i != 1 || !redo.isEmpty();
				square(context, ACTIONS[i], toolX(i, ACTIONS.length), areaTop() + BUTTON + 4, toolWidth(ACTIONS.length), i == 3 && result, usable);
			}
		}

		if (page == 1) {
			int back = StyleConfig.get().skyBack;

			for (int i = 0; i < BACK_ICONS.length; i++) {
				square(context, BACK_ICONS[i], toolX(i, BACK_ICONS.length), areaTop(), toolWidth(BACK_ICONS.length), back == i, true);
			}

			Theme.write(context, textRenderer, Controls.fit(Lang.t(SkyMotif.BACKDROPS[back]), side()), sideLeft() + 1, areaTop() + BUTTON + 5, Theme.muted());
		}

		List<MenuEntry> entries = entries();
		int hovered = hoveredEntry();

		for (int i = 0; i < entries.size(); i++) {
			controls.setting(context, entries.get(i), sideLeft(), entryY(i), side(), i == hovered);
		}

		int half = (side() - 4) / 2;
		pill(context, Lang.t(page == 0 ? "Weiter" : "Speichern"), sideLeft(), saveY(), half, true, over(sideLeft(), saveY(), half, BUTTON));
		pill(context, Lang.t(discard ? "Sicher?" : "Abbrechen"), sideLeft() + half + 4, saveY(), half, false, over(sideLeft() + half + 4, saveY(), half, BUTTON));
		Theme.write(context, textRenderer, Controls.fit(help(hovered), areaRight() - areaLeft()), areaLeft(), bottom - PAD - 8, discard ? 0xFFFF6B5E : Theme.muted());
		super.draw(context, mouseX, mouseY, delta);
	}

	private int tabWidth() {
		return 104;
	}

	private int tabX(int i) {
		return left + PAD + i * (tabWidth() + 4);
	}

	private int toolWidth(int count) {
		return (side() - (count - 1) * 3) / count;
	}

	private int toolX(int i, int count) {
		return sideLeft() + i * (toolWidth(count) + 3);
	}

	private void pill(DrawContext context, String label, int x, int y, int width, boolean strong, boolean hovered) {
		Theme.colored(context, x, y, x + width, y + BUTTON, 6, strong ? Theme.accent() : hovered ? Theme.off() : Theme.tile());
		String text = Controls.fit(label, width - 6);
		Theme.label(context, textRenderer, text, x + (width - textRenderer.getWidth(text)) / 2, y + 5, strong ? Theme.onAccent() : Theme.text(), !strong);
	}

	private void square(DrawContext context, String icon, int x, int y, int width, boolean active, boolean usable) {
		Theme.colored(context, x, y, x + width, y + BUTTON, 5, active ? Theme.accent() : over(x, y, width, BUTTON) ? Theme.off() : Theme.tile());
		Ui.icon(context, icon, x + (width - 12) / 2, y + 3, 12, active ? Theme.onAccent() : usable ? Theme.text() : Theme.muted());
	}

	private String help(int hovered) {
		if (discard) {
			return Lang.t("Nicht gespeichert! Noch einmal drücken verwirft alles");
		}

		if (hovered >= 0) {
			return Lang.t(entries().get(hovered).description());
		}

		if (page == 1) {
			for (int i = 0; i < BACK_ICONS.length; i++) {
				if (over(toolX(i, BACK_ICONS.length), areaTop(), toolWidth(BACK_ICONS.length), BUTTON)) {
					return Lang.t("Dahinter") + ": " + Lang.t(SkyMotif.BACKDROPS[i]);
				}
			}

			return motif == null && !built.isEmpty() && !working ? Lang.t("Es ist kein Motiv übrig. Geh zurück und hol es dir wieder") : Lang.t("Ziehen: umschauen");
		}

		for (int i = 0; i < TOOLS.length; i++) {
			if (over(toolX(i, TOOLS.length), areaTop(), toolWidth(TOOLS.length), BUTTON)) {
				return Lang.t(TOOL_HELP[i]);
			}
		}

		for (int i = 0; i < ACTIONS.length; i++) {
			if (over(toolX(i, ACTIONS.length), areaTop() + BUTTON + 4, toolWidth(ACTIONS.length), BUTTON)) {
				return Lang.t(ACTION_HELP[i]);
			}
		}

		return Lang.t(working ? "Sucht das Motiv ..." : "Rot kommt weg. Rechtsklick macht das Gegenteil, Mausrad zoomt");
	}

	private void picture(DrawContext context) {
		if (image == null) {
			image = new Canvas(w, h, 0);
			dirty = true;
		}

		if (dirty) {
			dirty = false;
			image.paint(this::pixel);
		}

		int x = (int) Math.round(imageLeft());
		int y = (int) Math.round(imageTop());
		image.draw(context, x, y, (int) Math.round(w * cell()), (int) Math.round(h * cell()));

		if (overArea() && tool < 2 && drag != Drag.PAN) {
			ring(context, mouseX, mouseY, size / 2.0 * cell());
		}
	}

	/** Was wegkommt, ist rot getönt; in der Ergebnis-Ansicht ist dort ein Karomuster. */
	private int pixel(int x, int y) {
		int color = 0xFF000000 | pixels[y * w + x];
		double away = 1 - (mask[y * w + x] & 255) / 255.0;

		if (result) {
			return Controls.mix(color, (x / 8 + y / 8) % 2 == 0 ? 0xFF3A3D46 : 0xFF2C2F37, away);
		}

		int gray = (int) ((color >> 16 & 255) * 0.3 + (color >> 8 & 255) * 0.59 + (color & 255) * 0.11);
		return Controls.mix(color, 0xFF000000 | 70 + gray * 130 / 255 << 16 | gray * 45 / 255 << 8 | gray * 50 / 255, away * 0.9);
	}

	private static void ring(DrawContext context, double x, double y, double radius) {
		int dots = (int) Math.max(12, Math.min(160, radius * 4));

		for (int i = 0; i < dots; i++) {
			double angle = i * 2 * Math.PI / dots;
			int px = (int) Math.round(x + Math.cos(angle) * radius);
			int py = (int) Math.round(y + Math.sin(angle) * radius);
			context.fill(px, py, px + 1, py + 1, i % 2 == 0 ? 0xFFFFFFFF : 0xFF000000);
		}
	}

	/** Rechnet Motiv und Hintergrund neu, wenn sich daran etwas geändert hat. */
	private void prepare() {
		StyleConfig config = StyleConfig.get();
		String wanted = config.skyBack + "|" + (config.skyBack == SkyMotif.OTHER ? config.skyOther : "") + "|" + version;

		if (wanted.equals(built)) {
			return;
		}

		built = wanted;
		BufferedImage own = maskImage();
		int kind = config.skyBack;
		String other = config.skyOther;
		GedxnkenStyles.WORKER.execute(() -> {
			try {
				CutOut.Motif next = CutOut.motif(source, own);
				BufferedImage behind = SkyRenderer.backdrop(source, own, kind, other);
				BufferedImage ready = behind == null ? null : CutOut.limited(behind, 1536);
				GedxnkenStyles.onClientThread(() -> {
					if (wanted.equals(built)) {
						motif = next;
						backdrop = ready;
						shown = "";
					}
				});
			} catch (Exception | OutOfMemoryError e) {
				GedxnkenStyles.LOGGER.warn("Himmel-Vorschau nicht gerechnet", e);
			}
		});
	}

	private void sky(DrawContext context) {
		prepare();
		int width = areaRight() - areaLeft();
		int height = areaBottom() - areaTop();

		if (preview == null) {
			preview = new Canvas(width, height, 0);
			raster = new Raster(width, height);
			shown = "";
		}

		StyleConfig config = StyleConfig.get();
		String state = lookYaw + "|" + lookPitch + "|" + config.skyCount + "|" + config.skyTurn + "|" + config.tune("sky.size") + "|" + config.tune("sky.height");

		if (!state.equals(shown)) {
			shown = state;
			raster.clear(0x78A7FF, 0xC0D8FF);
			raster.camera(75, lookPitch, lookYaw);

			if (backdrop != null) {
				raster.texture(backdrop);
				raster.sky(false, mesh -> SkyMotif.sphere(mesh, 0xFFFFFFFF));
			}

			if (motif != null) {
				raster.texture(motif.image());
				raster.sky(false, mesh -> SkyMotif.mesh(mesh, motif.aspect(), motif.grounded(), 0xFFFFFF, 1));
			}

			raster.texture(null);
			raster.sky(false, CutScreen::ground);
			preview.paint(raster::argb);
		}

		preview.draw(context, areaLeft(), areaTop(), width, height);
	}

	/** Dunkler Boden, damit man den Horizont sieht. */
	static void ground(Mesh out) {
		for (int i = 0; i < 24; i++) {
			double from = i * Math.PI / 12;
			double to = (i + 1) * Math.PI / 12;
			out.add(0, -1, 0, 0xFF2B3A2C);
			out.add(0, -1, 0, 0xFF2B3A2C);
			out.add((float) Math.cos(from) * 40, -1, (float) Math.sin(from) * 40, 0xFF18211A);
			out.add((float) Math.cos(to) * 40, -1, (float) Math.sin(to) * 40, 0xFF18211A);
		}
	}

	private void dragging() {
		if (drag == Drag.PAN) {
			panX += mouseX - grabX;
			panY += mouseY - grabY;
		} else if (drag == Drag.LOOK) {
			lookYaw -= (mouseX - grabX) * 0.3;
			lookPitch = Math.max(-90, Math.min(20, lookPitch - (mouseY - grabY) * 0.3));
		} else if (drag == Drag.PAINT && (cellX() != lastX || cellY() != lastY)) {
			double far = Math.hypot(cellX() - lastX, cellY() - lastY);
			int steps = (int) Math.max(1, Math.ceil(far / Math.max(1, size / 5.0)));
			int fromX = lastX;
			int fromY = lastY;

			for (int i = 1; i <= steps; i++) {
				paint(fromX + (int) Math.round((double) (cellX() - fromX) * i / steps), fromY + (int) Math.round((double) (cellY() - fromY) * i / steps));
			}

			lastX = cellX();
			lastY = cellY();
		}

		grabX = mouseX;
		grabY = mouseY;
	}

	private void paint(int x, int y) {
		CutOut.brush(pixels, w, h, mask, marks, x, y, size / 2.0, keep, edges ? exact : -1);
		dirty = true;
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		int button = click.button();
		int half = (side() - 4) / 2;

		if (over(sideLeft() + half + 4, saveY(), half, BUTTON)) {
			close();
			return true;
		}

		discard = false;

		if (overArea()) {
			if (page == 1) {
				drag = Drag.LOOK;
			} else if (button == MIDDLE_BUTTON) {
				drag = Drag.PAN;
			} else {
				begin(button);
			}

			return true;
		}

		for (int i = 0; i < TABS.length; i++) {
			if (over(tabX(i), top + PAD - 1, tabWidth(), BUTTON)) {
				page = i;
				return true;
			}
		}

		if (over(sideLeft(), saveY(), half, BUTTON)) {
			if (page == 0) {
				page = 1;
			} else {
				save();
			}

			return true;
		}

		int hovered = hoveredEntry();

		if (hovered >= 0) {
			controls.click(entries().get(hovered), sideLeft(), side(), mouseX, button);
			return true;
		}

		for (int i = 0; i < BACK_ICONS.length && page == 1; i++) {
			if (over(toolX(i, BACK_ICONS.length), areaTop(), toolWidth(BACK_ICONS.length), BUTTON)) {
				StyleConfig.get().skyBack = i;
				return true;
			}
		}

		return page == 0 && press() || super.mouseClicked(click, doubled);
	}

	private void begin(int button) {
		keep = tool == 1 != (button == RIGHT_BUTTON);

		if (tool == 2) {
			if (cellX() >= 0 && cellY() >= 0 && cellX() < w && cellY() < h) {
				remember();
				CutOut.spread(pixels, w, h, mask, marks, cellX(), cellY(), w + h, keep, exact);
			}

			return;
		}

		remember();
		lastX = cellX();
		lastY = cellY();
		paint(lastX, lastY);
		drag = Drag.PAINT;
	}

	private boolean press() {
		for (int i = 0; i < TOOLS.length; i++) {
			if (over(toolX(i, TOOLS.length), areaTop(), toolWidth(TOOLS.length), BUTTON)) {
				tool = i;
				return true;
			}
		}

		for (int i = 0; i < ACTIONS.length; i++) {
			if (!over(toolX(i, ACTIONS.length), areaTop() + BUTTON + 4, toolWidth(ACTIONS.length), BUTTON)) {
				continue;
			}

			switch (i) {
				case 0, 1 -> step(i == 0);
				case 2 -> {
					remember();

					for (int k = 0; k < mask.length; k++) {
						mask[k] = (byte) (255 - (mask[k] & 255));
						marks[k] = marks[k] == CutOut.FREE ? CutOut.FREE : marks[k] == CutOut.KEEP ? CutOut.AWAY : CutOut.KEEP;
					}
				}
				case 3 -> {
					result = !result;
					dirty = true;
				}
				default -> {
					remember();
					Arrays.fill(mask, (byte) 255);
					Arrays.fill(marks, CutOut.FREE);
				}
			}

			return true;
		}

		return false;
	}

	private void save() {
		BufferedImage own = maskImage();
		StyleConfig config = StyleConfig.get();
		config.skyCut = true;
		config.sky = true;
		config.save();
		changed = false;
		GedxnkenStyles.WORKER.execute(() -> {
			try {
				Path target = SkyRenderer.mask(file);
				Files.createDirectories(target.getParent());
				ImageIO.write(own, "png", target.toFile());
				GedxnkenStyles.onClientThread(() -> {
					Scenes.clear();
					SkyRenderer.reload();
				});
			} catch (Exception e) {
				GedxnkenStyles.LOGGER.warn("Ausgeschnittenes Motiv nicht gespeichert", e);
				GedxnkenStyles.onClientThread(() -> GedxnkenStyles.message(Lang.t("Das Motiv konnte nicht gespeichert werden.")));
			}
		});
		close();
	}

	@Override
	public boolean mouseReleased(Click click) {
		drag = Drag.NONE;
		controls.release();
		return super.mouseReleased(click);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (!overArea() || page != 0 || vertical == 0) {
			return false;
		}

		if (GLFW.glfwGetKey(MinecraftClient.getInstance().getWindow().getHandle(), LEFT_CONTROL) == GLFW.GLFW_PRESS) {
			size = Math.max(2, Math.min(100, size + (vertical > 0 ? 4 : -4)));
			return true;
		}

		double old = cell();
		double next = Math.min(24, old * (vertical > 0 ? 1.25 : 0.8));
		// Die Stelle unter der Maus bleibt beim Zoomen liegen.
		double atX = (mouseX - imageLeft()) / old;
		double atY = (mouseY - imageTop()) / old;
		zoom = next;
		panX += mouseX - (imageLeft() + atX * next);
		panY += mouseY - (imageTop() + atY * next);
		zoom = 0;

		if (next <= cell()) {
			panX = 0;
			panY = 0;
		} else {
			zoom = next;
		}

		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		InputUtil.Key key = InputUtil.fromKeyCode(input);

		// Auf deutschen Tastaturen meldet das Spiel für Z die Taste Y, darum zählen beide.
		if (input.hasCtrl() && (key.equals(InputUtil.fromTranslationKey("key.keyboard.z")) || key.equals(InputUtil.fromTranslationKey("key.keyboard.y")))) {
			step(!input.hasShift());
			return true;
		}

		return super.keyPressed(input);
	}

	@Override
	public void close() {
		// Die Automatik am Anfang allein ist noch keine Arbeit, die verloren gehen kann.
		if (changed && undo.size() > (first ? 1 : 0) && !discard) {
			discard = true;
			return;
		}

		StyleConfig.get().save();
		MinecraftClient.getInstance().setScreen(parent);
	}

	private void release() {
		if (image != null) {
			image.close();
			image = null;
		}

		if (preview != null) {
			preview.close();
			preview = null;
		}
	}

	@Override
	public void removed() {
		closed = true;
		release();
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
