package de.gedxnken.styles;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/** Verteilt Bilder auf die vier Himmelsrichtungen, mit Rundumblick als Vorschau. */
final class SidesScreen extends Fine {
	private static final int PAD = 9;
	private static final int HEAD = 20;
	private static final int BUTTON = 18;
	private static final int SLOT = 20;
	private static final int THUMB_WIDTH = 62;
	private static final int THUMB_HEIGHT = 38;
	private static final int GAP = 4;
	private static final int STEP = Controls.SETTING_HEIGHT + 2;
	private static final String[] BACK_ICONS = {"star", "palette", "aurora", "sun", "image"};

	private final Screen parent;
	private final Controls controls = new Controls();
	private final List<MenuEntry> entries = new ArrayList<>();
	private final Map<String, Canvas> thumbs = new HashMap<>();
	private final Map<String, SkySides.Look> looks = new HashMap<>();
	/** Womit ein Bild geladen wurde; ändert sich das, ist es veraltet. */
	private final Map<String, String> stamps = new HashMap<>();
	private List<String> files = List.of();
	private int slot;
	private double scroll;

	private Canvas preview;
	private Raster raster;
	private BufferedImage backdrop;
	private String behind = "";
	private String shown = "";
	private int version;
	private long checked;
	private double lookYaw;
	private double lookPitch = -24;
	private boolean looking;
	private double grabX;
	private double grabY;
	/** Im Hintergrund, zum Beispiel während des Ausschneidens. */
	private boolean closed;
	private int left;
	private int top;
	private int right;
	private int bottom;
	private int mouseX;
	private int mouseY;

	static void open() {
		MinecraftClient client = MinecraftClient.getInstance();
		client.setScreen(new SidesScreen(client.currentScreen));
	}

	SidesScreen(Screen parent) {
		super(Text.literal("Vier Seiten"));
		this.parent = parent;
		StyleConfig config = StyleConfig.get();

		// Wer schon ein Bild hat, fängt damit im Norden an.
		if (sides().stream().allMatch(String::isEmpty) && !config.skyFile.equals(SkyRenderer.BUILT_IN)) {
			sides().set(0, config.skyFile);
		}

		slot = Math.max(0, sides().indexOf(""));
		entries.add(MenuEntry.option("Freie füllen", "Freie Seiten zeigen eines deiner anderen Bilder", () -> config.skyFill, v -> config.skyFill = v));
		entries.add(MenuEntry.tune("sky.size", "Größe", "Wie groß die Bilder am Himmel sind", 30, 200));
		entries.add(MenuEntry.tune("sky.height", "Höhe", "Schiebt die Bilder hoch oder runter", 50, 150));
		look(slot);
	}

	private static List<String> sides() {
		return StyleConfig.get().skySides;
	}

	private void look(int side) {
		lookYaw = SkySides.YAW[side] - 180;
	}

	@Override
	protected void build() {
		int panelWidth = Math.min(height > 480 ? 720 : 470, width - 12);
		int panelHeight = Math.min(height > 480 ? 440 : 290, height - 12);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		right = left + panelWidth;
		bottom = top + panelHeight;
		closed = false;
		refresh();

		if (preview != null) {
			preview.close();
			preview = null;
		}
	}

	private void refresh() {
		files = SkyRenderer.files().stream().filter(file -> !file.equals(SkyRenderer.BUILT_IN)).toList();
	}

	private int side() {
		return Math.max(140, Math.min(190, (right - left) * 3 / 10));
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

	private int stripTop() {
		int rows = bottom - top > 350 ? 3 : 2;
		return bottom - PAD - 13 - rows * (THUMB_HEIGHT + GAP);
	}

	private int stripBottom() {
		return bottom - PAD - 13;
	}

	private int areaBottom() {
		return stripTop() - 6;
	}

	private int columns() {
		return Math.max(1, (areaRight() - areaLeft() + GAP) / (THUMB_WIDTH + GAP));
	}

	private int thumbX(int i) {
		return areaLeft() + i % columns() * (THUMB_WIDTH + GAP);
	}

	private int thumbY(int i) {
		return stripTop() + i / columns() * (THUMB_HEIGHT + GAP) - (int) scroll;
	}

	private int slotY(int i) {
		return areaTop() + i * (SLOT + 2);
	}

	private int backY() {
		return slotY(SkySides.COUNT) + 1;
	}

	private int backWidth() {
		return (side() - (BACK_ICONS.length - 1) * 3) / BACK_ICONS.length;
	}

	private int backX(int i) {
		return sideLeft() + i * (backWidth() + 3);
	}

	private int buttonY() {
		return bottom - PAD - BUTTON;
	}

	private int entryY(int i) {
		int from = backY() + BUTTON + 4;
		return from + i * Math.min(STEP, (buttonY() - 2 - Controls.SETTING_HEIGHT - from) / (entries.size() - 1));
	}

	private boolean over(int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private int hoveredThumb() {
		if (!over(areaLeft(), stripTop(), areaRight() - areaLeft(), stripBottom() - stripTop())) {
			return -1;
		}

		for (int i = 0; i < files.size(); i++) {
			if (over(thumbX(i), thumbY(i), THUMB_WIDTH, THUMB_HEIGHT)) {
				return i;
			}
		}

		return -1;
	}

	private int hoveredEntry() {
		for (int i = entries.size() - 1; i >= 0; i--) {
			if (over(sideLeft(), entryY(i), side(), Controls.SETTING_HEIGHT)) {
				return i;
			}
		}

		return -1;
	}

	private int iconX(int i) {
		return right - PAD - 18 * (2 - i);
	}

	@Override
	protected void draw(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		controls.frame(mouseX);

		if (looking) {
			lookYaw -= (mouseX - grabX) * 0.3;
			lookPitch = Math.max(-90, Math.min(20, lookPitch - (mouseY - grabY) * 0.3));
			grabX = mouseX;
			grabY = mouseY;
		}

		Theme.window(context, left, top, right, bottom);
		Theme.write(context, textRenderer, Lang.t("Vier Seiten"), left + PAD + 1, top + PAD + 3, Theme.text());
		Controls.knob(context, right - PAD - 20, top + PAD + 2, StyleConfig.get().skySided ? 1 : 0);
		Ui.rounded(context, areaLeft() - 2, areaTop() - 2, areaRight() + 2, areaBottom() + 2, 4, 0xFF0C0C0E);
		sky(context);
		strip(context);
		slots(context);
		int back = StyleConfig.get().skyBack;

		for (int i = 0; i < BACK_ICONS.length; i++) {
			boolean hovered = over(backX(i), backY(), backWidth(), BUTTON);
			Theme.colored(context, backX(i), backY(), backX(i) + backWidth(), backY() + BUTTON, 5, back == i ? Theme.accent() : hovered ? Theme.off() : Theme.tile());
			Ui.icon(context, BACK_ICONS[i], backX(i) + (backWidth() - 12) / 2, backY() + 3, 12, back == i ? Theme.onAccent() : Theme.text());
		}

		int hovered = hoveredEntry();

		for (int i = 0; i < entries.size(); i++) {
			controls.setting(context, entries.get(i), sideLeft(), entryY(i), side(), i == hovered);
		}

		int half = (side() - 4) / 2;
		button(context, Lang.t("Fertig"), sideLeft(), half, true);
		button(context, Lang.t("Ordner"), sideLeft() + half + 4, half, false);
		Theme.write(context, textRenderer, Controls.fit(help(hovered), areaRight() - areaLeft()), areaLeft(), bottom - PAD - 8, Theme.muted());
		super.draw(context, mouseX, mouseY, delta);
	}

	private void button(DrawContext context, String label, int x, int width, boolean strong) {
		Theme.colored(context, x, buttonY(), x + width, buttonY() + BUTTON, 6, strong ? Theme.accent() : over(x, buttonY(), width, BUTTON) ? Theme.off() : Theme.tile());
		String text = Controls.fit(label, width - 6);
		Theme.label(context, textRenderer, text, x + (width - textRenderer.getWidth(text)) / 2, buttonY() + 5, strong ? Theme.onAccent() : Theme.text(), !strong);
	}

	private boolean overSwitch() {
		return over(right - PAD - 24, top + PAD - 2, 26, 18);
	}

	private String help(int hovered) {
		if (overSwitch()) {
			return Lang.t("Aus zeigt wieder nur das eine Bild aus dem Menü");
		}

		if (hovered >= 0) {
			return Lang.t(entries.get(hovered).description());
		}

		for (int i = 0; i < SkySides.COUNT; i++) {
			if (!sides().get(i).isEmpty() && over(iconX(0), slotY(i), 18, SLOT)) {
				return Lang.t("Nur das Motiv ausschneiden");
			} else if (!sides().get(i).isEmpty() && over(iconX(1), slotY(i), 18, SLOT)) {
				return Lang.t("Seite freimachen");
			}
		}

		for (int i = 0; i < BACK_ICONS.length; i++) {
			if (over(backX(i), backY(), backWidth(), BUTTON)) {
				return Lang.t("Dahinter") + ": " + Lang.t(SkyMotif.BACKDROPS[i]);
			}
		}

		int thumb = hoveredThumb();
		return thumb >= 0 ? files.get(thumb) : Lang.t("Bild anklicken für die gewählte Seite, neue einfach ins Fenster ziehen");
	}

	private void slots(DrawContext context) {
		String[] seen = SkySides.shown();

		for (int i = 0; i < SkySides.COUNT; i++) {
			int y = slotY(i);
			String file = sides().get(i);
			boolean hovered = over(sideLeft(), y, side(), SLOT);
			Theme.card(context, sideLeft(), y, right - PAD, y + SLOT, slot == i ? Theme.tile() : hovered ? Theme.cardHover() : Theme.card());
			String name = Lang.t(SkySides.NAMES[i]);
			Theme.write(context, textRenderer, name, sideLeft() + 7, y + 6, slot == i ? Theme.accent() : Theme.text());
			int from = sideLeft() + 7 + 46;
			String what = !file.isEmpty() ? file : seen[i].isEmpty() ? Lang.t("frei") : "(" + seen[i] + ")";
			Theme.write(context, textRenderer, Controls.fit(what, (file.isEmpty() ? right - PAD - 4 : iconX(0)) - from - 2), from, y + 6, Theme.muted());

			if (!file.isEmpty()) {
				Ui.icon(context, "scissors", iconX(0) + 3, y + 4, 12, over(iconX(0), y, 18, SLOT) || SkyRenderer.cut(file) ? Theme.accent() : Theme.muted());
				Ui.icon(context, "close", iconX(1) + 4, y + 5, 10, over(iconX(1), y, 18, SLOT) ? 0xFFFF6B5E : Theme.muted());
			}
		}
	}

	private void strip(DrawContext context) {
		int content = (files.size() + columns() - 1) / columns() * (THUMB_HEIGHT + GAP);
		scroll = Math.max(0, Math.min(scroll, content - (stripBottom() - stripTop())));

		if (files.isEmpty()) {
			Theme.write(context, textRenderer, Controls.fit(Lang.t("Noch keine eigenen Bilder. Zieh welche hier rein."), areaRight() - areaLeft()), areaLeft() + 2, stripTop() + 8, Theme.muted());
			return;
		}

		context.enableScissor(areaLeft() - 1, stripTop() - 1, areaRight() + 1, stripBottom());
		int hovered = hoveredThumb();

		for (int i = 0; i < files.size(); i++) {
			int x = thumbX(i);
			int y = thumbY(i);

			if (y + THUMB_HEIGHT < stripTop() || y > stripBottom()) {
				continue;
			}

			String file = files.get(i);
			boolean used = sides().contains(file);
			Ui.rounded(context, x - 1, y - 1, x + THUMB_WIDTH + 1, y + THUMB_HEIGHT + 1, 5, used ? Theme.accent() : i == hovered ? Theme.text() : Theme.tile());
			Canvas canvas = thumb(file);

			if (canvas != null) {
				canvas.draw(context, x, y, THUMB_WIDTH, THUMB_HEIGHT);
			} else {
				Ui.rounded(context, x, y, x + THUMB_WIDTH, y + THUMB_HEIGHT, 4, 0xFF15171C);
			}
		}

		context.disableScissor();
	}

	/** Kleines Bild für die Auswahl, wird beim ersten Mal nebenher geladen. */
	private Canvas thumb(String file) {
		if (!thumbs.containsKey(file)) {
			thumbs.put(file, null);
			GedxnkenStyles.WORKER.execute(() -> {
				try {
					BufferedImage source = SkyRenderer.read(file);
					BufferedImage small = new BufferedImage(THUMB_WIDTH * 2, THUMB_HEIGHT * 2, BufferedImage.TYPE_INT_ARGB);
					double scale = Math.max((double) small.getWidth() / source.getWidth(), (double) small.getHeight() / source.getHeight());
					int w = (int) Math.ceil(source.getWidth() * scale);
					int h = (int) Math.ceil(source.getHeight() * scale);
					Graphics2D g = small.createGraphics();
					g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
					g.drawImage(source, (small.getWidth() - w) / 2, (small.getHeight() - h) / 2, w, h, null);
					g.dispose();
					GedxnkenStyles.onClientThread(() -> {
						if (!closed) {
							Canvas canvas = new Canvas(small.getWidth(), small.getHeight(), 8);
							canvas.paint(small::getRGB);
							thumbs.put(file, canvas);
						}
					});
				} catch (Exception | OutOfMemoryError e) {
					GedxnkenStyles.LOGGER.warn("Bild {} nicht lesbar", file, e);
				}
			});
		}

		return thumbs.get(file);
	}

	/** Lädt, was für die Vorschau fehlt oder sich geändert hat, zum Beispiel nach dem Ausschneiden. */
	private void prepare() {
		long now = System.currentTimeMillis();

		if (now - checked < 200) {
			return;
		}

		checked = now;
		StyleConfig config = StyleConfig.get();
		String first = "";

		for (String file : SkySides.shown()) {
			if (file.isEmpty()) {
				continue;
			}

			first = first.isEmpty() ? file : first;
			String stamp = SkyRenderer.cut(file) + "|" + changed(SkyRenderer.mask(file));

			if (stamp.equals(stamps.get(file))) {
				continue;
			}

			stamps.put(file, stamp);
			GedxnkenStyles.WORKER.execute(() -> {
				try {
					SkySides.Look look = SkySides.load(file, 700);
					GedxnkenStyles.onClientThread(() -> {
						looks.put(file, look);
						version++;
					});
				} catch (Exception | OutOfMemoryError e) {
					GedxnkenStyles.LOGGER.warn("Bild {} nicht lesbar", file, e);
				}
			});
		}

		int kind = config.skyBack;
		String other = config.skyOther;
		String source = kind == SkyMotif.COLORS || kind == SkyMotif.COLORS_AND_STARS ? first : "";
		String wanted = kind + "|" + (kind == SkyMotif.OTHER ? other : "") + "|" + source + "|" + stamps.getOrDefault(source, "");

		if (wanted.equals(behind)) {
			return;
		}

		behind = wanted;
		GedxnkenStyles.WORKER.execute(() -> {
			try {
				BufferedImage picture = SkyRenderer.read(source);
				BufferedImage mask = !source.isEmpty() && SkyRenderer.cut(source) ? javax.imageio.ImageIO.read(SkyRenderer.mask(source).toFile()) : null;
				BufferedImage ready = SkyRenderer.backdrop(picture, mask, kind, other);
				BufferedImage small = ready == null ? null : CutOut.limited(ready, 1536);
				GedxnkenStyles.onClientThread(() -> {
					if (wanted.equals(behind)) {
						backdrop = small;
						version++;
					}
				});
			} catch (Exception | OutOfMemoryError e) {
				GedxnkenStyles.LOGGER.warn("Himmel-Vorschau nicht gerechnet", e);
			}
		});
	}

	private static long changed(Path file) {
		try {
			return Files.getLastModifiedTime(file).toMillis();
		} catch (IOException e) {
			return 0;
		}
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
		String[] seen = SkySides.shown();
		String state = lookYaw + "|" + lookPitch + "|" + version + "|" + String.join("|", seen) + "|" + config.tune("sky.size") + "|" + config.tune("sky.height");

		if (!state.equals(shown)) {
			shown = state;
			raster.clear(0x78A7FF, 0xC0D8FF);
			raster.camera(75, lookPitch, lookYaw);

			if (backdrop != null) {
				raster.texture(backdrop);
				raster.sky(false, mesh -> SkyMotif.sphere(mesh, 0xFFFFFFFF));
			}

			for (int i = 0; i < seen.length; i++) {
				SkySides.Look look = looks.get(seen[i]);

				if (look != null) {
					int direction = i;
					raster.texture(look.image());
					raster.sky(false, mesh -> SkySides.mesh(mesh, look.motif().aspect(), look.motif().grounded(), look.cut(), direction, 0xFFFFFF, 1));
				}
			}

			raster.texture(null);
			raster.sky(false, CutScreen::ground);
			preview.paint(raster::argb);
		}

		preview.draw(context, areaLeft(), areaTop(), width, height);
		compass(context, width);
	}

	/** Kleines Band oben in der Vorschau: wo ist welche Richtung. */
	private void compass(DrawContext context, int width) {
		context.enableScissor(areaLeft(), areaTop(), areaRight(), areaBottom());
		double reach = Math.toDegrees(Math.atan(Math.tan(Math.toRadians(37.5)) * width / (areaBottom() - areaTop())));

		for (int i = 0; i < SkySides.COUNT; i++) {
			double off = ((SkySides.YAW[i] - 180 - lookYaw) % 360 + 540) % 360 - 180;

			if (Math.abs(off) < reach) {
				String name = Lang.t(SkySides.NAMES[i]);
				int half = textRenderer.getWidth(name) / 2;
				int x = (areaLeft() + areaRight()) / 2 + (int) (off / reach * width / 2);
				Ui.rounded(context, x - half - 5, areaTop() + 4, x + half + 5, areaTop() + 17, 5, 0xB0101216);
				Theme.write(context, textRenderer, name, x - half, areaTop() + 7, i == slot ? Theme.accent() : 0xFFFFFFFF);
			}
		}

		context.disableScissor();
	}

	/** Setzt ein Bild auf die gewählte Seite und springt zur nächsten freien. */
	private void put(String file) {
		StyleConfig config = StyleConfig.get();
		sides().set(slot, file);
		config.skySided = true;
		config.sky = true;
		look(slot);

		for (int i = 1; i < SkySides.COUNT; i++) {
			int next = (slot + i) % SkySides.COUNT;

			if (sides().get(next).isEmpty()) {
				slot = next;
				return;
			}
		}
	}

	@Override
	public void onFilesDropped(List<Path> paths) {
		List<Path> pictures = paths.stream().filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).matches(".*\\.(png|jpe?g|bmp|gif)")).toList();

		if (pictures.isEmpty()) {
			return;
		}

		GedxnkenStyles.WORKER.execute(() -> {
			List<String> added = new ArrayList<>();

			for (Path path : pictures) {
				try {
					added.add(copy(path));
				} catch (IOException e) {
					GedxnkenStyles.LOGGER.warn("Bild {} nicht kopiert", path, e);
				}
			}

			GedxnkenStyles.onClientThread(() -> {
				refresh();
				added.stream().limit(SkySides.COUNT).forEach(this::put);
			});
		});
	}

	/** Legt das Bild in den Himmel-Ordner, ohne ein anderes gleichen Namens zu überschreiben. */
	static String copy(Path path) throws IOException {
		String name = path.getFileName().toString();
		int dot = name.lastIndexOf('.');
		Path target = StyleConfig.SKIES.resolve(name);

		for (int i = 2; Files.exists(target); i++) {
			if (Files.isSameFile(path, target) || Files.mismatch(path, target) < 0) {
				return target.getFileName().toString();
			}

			target = StyleConfig.SKIES.resolve(name.substring(0, dot) + " " + i + name.substring(dot));
		}

		Files.copy(path, target);
		return target.getFileName().toString();
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		int button = click.button();

		if (over(areaLeft(), areaTop(), areaRight() - areaLeft(), areaBottom() - areaTop())) {
			looking = true;
			grabX = mouseX;
			grabY = mouseY;
			return true;
		}

		if (overSwitch()) {
			StyleConfig.get().skySided = !StyleConfig.get().skySided;
			return true;
		}

		int thumb = hoveredThumb();

		if (thumb >= 0) {
			put(files.get(thumb));
			return true;
		}

		for (int i = 0; i < SkySides.COUNT; i++) {
			if (!over(sideLeft(), slotY(i), side(), SLOT)) {
				continue;
			}

			String file = sides().get(i);
			slot = i;
			look(i);

			if (!file.isEmpty() && over(iconX(0), slotY(i), 18, SLOT)) {
				CutScreen.open(file);
			} else if (!file.isEmpty() && over(iconX(1), slotY(i), 18, SLOT)) {
				sides().set(i, "");
			}

			return true;
		}

		for (int i = 0; i < BACK_ICONS.length; i++) {
			if (over(backX(i), backY(), backWidth(), BUTTON)) {
				back(i);
				return true;
			}
		}

		int half = (side() - 4) / 2;

		if (over(sideLeft(), buttonY(), half, BUTTON)) {
			close();
			return true;
		} else if (over(sideLeft() + half + 4, buttonY(), half, BUTTON)) {
			Util.getOperatingSystem().open(StyleConfig.SKIES);
			return true;
		}

		int hovered = hoveredEntry();

		if (hovered >= 0) {
			controls.click(entries.get(hovered), sideLeft(), side(), mouseX, button);
			return true;
		}

		return super.mouseClicked(click, doubled);
	}

	/** Beim anderen Bild wechselt jeder weitere Klick zum nächsten. */
	private void back(int kind) {
		StyleConfig config = StyleConfig.get();

		if (kind == SkyMotif.OTHER && !files.isEmpty() && (config.skyBack == kind || config.skyOther.isEmpty())) {
			config.skyOther = files.get((files.indexOf(config.skyOther) + 1) % files.size());
		}

		config.skyBack = kind;
	}

	@Override
	public boolean mouseReleased(Click click) {
		looking = false;
		controls.release();
		return super.mouseReleased(click);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		scroll -= vertical * (THUMB_HEIGHT + GAP);
		return true;
	}

	@Override
	public void close() {
		StyleConfig.get().save();
		MinecraftClient.getInstance().setScreen(parent);
	}

	@Override
	public void removed() {
		// Nach dem Ausschneiden kommt dasselbe Fenster wieder, dann lädt es die Bilder neu.
		thumbs.values().stream().filter(canvas -> canvas != null).forEach(Canvas::close);
		thumbs.clear();
		closed = true;
		StyleConfig.get().save();

		if (preview != null) {
			preview.close();
			preview = null;
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
