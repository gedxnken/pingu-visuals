package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/** Auswahl eines Skins: der eigene, irgendein Spieler oder eine Datei aus dem Ordner. */
final class SkinScreen extends Screen {
	private static final int WIDTH = 330;
	private static final int HEIGHT = 214;
	private static final int PAD = 12;
	private static final int BAR = 20;
	private static final int BIG = 72;
	private static final int TILE = 34;
	private static final int GAP = 5;
	/** Zuletzt benutzte Namen, damit man zwischen ihnen wechseln kann. */
	private static final int MOST = 12;

	private final Screen parent;
	private final Supplier<String> read;
	private final Consumer<String> write;
	private final List<String> sources = new ArrayList<>();
	private String typed = "";
	private double scroll;
	private int mouseX;
	private int mouseY;

	SkinScreen(Screen parent, String title, Supplier<String> read, Consumer<String> write) {
		super(Text.literal(title));
		this.parent = parent;
		this.read = read;
		this.write = write;
		collect();
	}

	private void collect() {
		Skins.refresh();
		sources.clear();
		sources.add("");
		StyleConfig.get().skinNames.forEach(name -> sources.add(Skins.named(name)));
		Skins.files().forEach(file -> sources.add(Skins.file(file)));
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - HEIGHT) / 2;
	}

	private int listX() {
		return left() + PAD + BIG + 14;
	}

	private int listWidth() {
		return left() + WIDTH - PAD - listX();
	}

	private int fieldY() {
		return top() + PAD + BAR + 8;
	}

	private int listY() {
		return fieldY() + BAR + 8;
	}

	private int listBottom() {
		return top() + HEIGHT - PAD - BAR - 8;
	}

	private int buttonY() {
		return top() + HEIGHT - PAD - BAR;
	}

	private int takeWidth() {
		return textRenderer.getWidth(Lang.t("Nehmen")) + 16;
	}

	private int columns() {
		return (listWidth() + GAP) / (TILE + GAP);
	}

	private int tileX(int i) {
		return listX() + i % columns() * (TILE + GAP);
	}

	private int tileY(int i) {
		return listY() + i / columns() * (TILE + GAP) - (int) scroll;
	}

	@Override
	protected void init() {
		TextFieldWidget field = new TextFieldWidget(textRenderer, listX() + 8, fieldY() + 6, listWidth() - takeWidth() - 20, 10, Text.literal("Name"));
		Theme.input(field);
		field.setMaxLength(16);
		field.setText(typed);
		field.setChangedListener(text -> typed = text);
		addDrawableChild(field);
		setInitialFocus(field);
	}

	private boolean over(int x, int y, int w, int h) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	private int tileAt() {
		if (mouseY >= listY() && mouseY < listBottom()) {
			for (int i = 0; i < sources.size(); i++) {
				if (over(tileX(i), tileY(i), TILE, TILE)) {
					return i;
				}
			}
		}

		return -1;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		int x = left();
		int y = top();
		Theme.window(context, x, y, x + WIDTH, y + HEIGHT);
		boolean back = over(x + PAD, y + PAD, BAR, BAR);
		Theme.colored(context, x + PAD, y + PAD, x + PAD + BAR, y + PAD + BAR, 6, back ? Theme.accent() : Theme.tile());
		Ui.icon(context, "back", x + PAD + 5, y + PAD + 5, 10, back ? Theme.onAccent() : Theme.text());
		Theme.write(context, textRenderer, Lang.t(getTitle().getString()), x + PAD + BAR + 9, y + PAD + 6, Theme.text());

		// Großer Kopf links: was gerade gewählt ist oder unter der Maus liegt.
		int hovered = tileAt();
		String shown = hovered >= 0 ? sources.get(hovered) : read.get();
		int headY = fieldY();
		Ui.rounded(context, x + PAD, headY, x + PAD + BIG, headY + BIG, 7, Theme.tile());
		head(context, shown, x + PAD + 6, headY + 6, BIG - 12);
		String label = Controls.fit(Skins.label(shown), BIG + 8);
		Theme.write(context, textRenderer, label, x + PAD + (BIG - textRenderer.getWidth(label)) / 2, headY + BIG + 6, Theme.text());

		Theme.field(context, listX(), fieldY(), listX() + listWidth() - takeWidth() - 5, fieldY() + BAR);

		if (typed.isEmpty()) {
			Theme.write(context, textRenderer, Controls.fit(Lang.t("Name eines Spielers"), listWidth() - takeWidth() - 22), listX() + 9, fieldY() + 6, Theme.muted());
		}

		boolean valid = Skins.validName(typed);
		button(context, Lang.t("Nehmen"), listX() + listWidth() - takeWidth(), fieldY(), takeWidth(), valid);
		int view = listBottom() - listY();
		int content = (sources.size() + columns() - 1) / columns() * (TILE + GAP) - GAP;
		scroll = Math.max(0, Math.min(scroll, content - view));
		context.enableScissor(listX() - 2, listY() - 2, x + WIDTH - 2, listBottom());

		for (int i = 0; i < sources.size(); i++) {
			int tileY = tileY(i);

			if (tileY + TILE < listY() || tileY > listBottom()) {
				continue;
			}

			boolean active = sources.get(i).equals(read.get());

			if (active || i == hovered) {
				Ui.rounded(context, tileX(i) - 1, tileY - 1, tileX(i) + TILE + 1, tileY + TILE + 1, 7, active ? Theme.accent() : Theme.off());
			}

			Ui.rounded(context, tileX(i), tileY, tileX(i) + TILE, tileY + TILE, 6, active ? Theme.picked() : 0xFF000000 | Theme.look().card);
			head(context, sources.get(i), tileX(i) + 5, tileY + 5, TILE - 10);
		}

		context.disableScissor();
		String open = Lang.t("Skin-Ordner öffnen");
		button(context, open, listX(), buttonY(), textRenderer.getWidth(open) + 16, false);
		int hintX = listX() + textRenderer.getWidth(open) + 24;
		Theme.write(context, textRenderer, Controls.fit(Lang.t("für .png-Dateien"), x + WIDTH - PAD - hintX), hintX, buttonY() + 6, Theme.muted());
		super.render(context, mouseX, mouseY, delta);
	}

	private static void head(DrawContext context, String source, int x, int y, int size) {
		SkinTextures textures = Skins.textures(source);

		if (textures != null) {
			PlayerSkinDrawer.draw(context, textures, x, y, size);
		}
	}

	private void button(DrawContext context, String label, int x, int y, int w, boolean strong) {
		boolean hovered = over(x, y, w, BAR);
		Theme.colored(context, x, y, x + w, y + BAR, 6, strong ? Theme.accent() : hovered ? Theme.off() : Theme.tile());
		Theme.label(context, textRenderer, label, x + (w - textRenderer.getWidth(label)) / 2, y + 6, strong ? Theme.onAccent() : Theme.text(), !strong);
	}

	private void take() {
		if (!Skins.validName(typed)) {
			return;
		}

		String name = typed.trim();
		List<String> names = StyleConfig.get().skinNames;
		names.removeIf(name::equalsIgnoreCase);
		names.add(0, name);

		while (names.size() > MOST) {
			names.remove(names.size() - 1);
		}

		choose(Skins.named(name));
		collect();
	}

	private void choose(String source) {
		write.accept(source);
		StyleConfig.get().save();
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		int tile = tileAt();

		if (over(left() + PAD, top() + PAD, BAR, BAR)) {
			close();
		} else if (over(listX() + listWidth() - takeWidth(), fieldY(), takeWidth(), BAR)) {
			take();
		} else if (tile >= 0) {
			choose(sources.get(tile));
		} else if (over(listX(), buttonY(), textRenderer.getWidth(Lang.t("Skin-Ordner öffnen")) + 16, BAR)) {
			Skins.files();
			Util.getOperatingSystem().open(Skins.FOLDER);
		} else {
			return super.mouseClicked(click, doubled);
		}

		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (input.isEnter()) {
			take();
			return true;
		}

		return super.keyPressed(input);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		scroll -= vertical * 20;
		return true;
	}

	@Override
	public void tick() {
		// Neue Dateien tauchen auf, sobald man aus dem Ordner zurückkommt.
		if (System.currentTimeMillis() / 1000 % 2 == 0 && Skins.files().size() != sources.stream().filter(source -> source.startsWith("file:")).count()) {
			collect();
		}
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
