package de.gedxnken.styles;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/** Fragt nach dem Code für die geheime Kategorie. Der richtige öffnet sie sofort, ohne Enter. */
final class CodeScreen extends Screen {
	private static final String CODE = "pingu";
	private static final int WIDTH = 170;
	private static final int HEIGHT = 74;

	private final Screen parent;
	private final Runnable unlock;
	private String typed = "";
	private boolean open;

	CodeScreen(Screen parent, Runnable unlock) {
		super(Text.literal("Code"));
		this.parent = parent;
		this.unlock = unlock;
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - HEIGHT) / 2;
	}

	@Override
	protected void init() {
		TextFieldWidget field = new TextFieldWidget(textRenderer, left() + 32, top() + 32, WIDTH - 50, 10, Text.literal("Code"));
		Theme.input(field);
		field.setMaxLength(16);
		field.setText(typed);
		field.setChangedListener(text -> {
			typed = text;
			open = text.trim().equalsIgnoreCase(CODE);
		});
		addDrawableChild(field);
		setInitialFocus(field);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		int x = left();
		int y = top();
		Theme.window(context, x, y, x + WIDTH, y + HEIGHT);
		Theme.write(context, textRenderer, Lang.t("Code eingeben"), x + 12, y + 11, Theme.text());
		Theme.field(context, x + 11, y + 26, x + WIDTH - 11, y + 46);
		Ui.icon(context, "lock", x + 17, y + 31, 10, typed.isEmpty() ? Theme.muted() : Theme.accent());
		boolean wrong = typed.trim().length() >= CODE.length();
		Theme.write(context, textRenderer, Lang.t(wrong ? "Falscher Code" : "ESC geht zurück"), x + 12, y + 55,
				wrong ? 0xFFFF6B5E : Theme.muted());
		super.render(context, mouseX, mouseY, delta);
	}

	/** Nicht schon beim Tippen wechseln: Das Feld ist da noch mit dem Tastendruck beschäftigt. */
	@Override
	public void tick() {
		if (open) {
			open = false;
			unlock.run();
			MinecraftClient.getInstance().setScreen(parent);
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
