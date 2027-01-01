package de.gedxnken.styles;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Zum Verschieben der Anzeigen mit der Maus. */
public final class HudEditor extends Screen {
	private static final int SNAP = 4;

	private Hud.Widget dragged;
	private int grabX;
	private int grabY;
	private int mouseX;
	private int mouseY;

	public HudEditor() {
		super(Text.literal("HUD verschieben"));
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		// Kein Weichzeichner: Man soll sehen, wo die Anzeigen im Spiel landen.
		context.fill(0, 0, width, height, 0x50000000);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		this.mouseX = mouseX;
		this.mouseY = mouseY;

		if (dragged != null) {
			drag(context);
		}

		Hud.Widget hovered = dragged != null ? dragged : widgetAt();

		for (Hud.Widget widget : Hud.WIDGETS) {
			if (widget.on().getAsBoolean()) {
				int x = widget.left(width);
				int y = widget.top(height);

				if (widget == hovered) {
					int accent = Theme.accent();
					Ui.rounded(context, x - 2, y - 2, x + widget.scaledWidth() + 2, y + widget.scaledHeight() + 2, 7, accent);
					Ui.rounded(context, x - 1, y - 1, x + widget.scaledWidth() + 1, y + widget.scaledHeight() + 1, 6,
							0xFF000000 | Theme.look().back);
				}

				widget.draw(context, x, y, true);
			}
		}

		if (dragged != null) {
			// Der Hinweis säße sonst genau dort, wo man etwas mittig ablegen will.
			return;
		}

		String help = hovered != null ? Lang.t(hovered.name()) + "  " + Math.round(hovered.scale() * 100) + "%"
				: Lang.t("Ziehen verschiebt, Mausrad ändert die Größe, Rechtsklick setzt zurück");
		int textWidth = textRenderer.getWidth(help);
		Theme.hud(context, (width - textWidth) / 2 - 8, height / 2 - 9, (width + textWidth) / 2 + 8, height / 2 + 9, 6);
		context.drawCenteredTextWithShadow(textRenderer, help, width / 2, height / 2 - 4, 0xFFECEAE6);
	}

	private Hud.Widget widgetAt() {
		// Rückwärts, weil später gezeichnete Anzeigen oben liegen.
		for (int i = Hud.WIDGETS.size() - 1; i >= 0; i--) {
			Hud.Widget widget = Hud.WIDGETS.get(i);
			int x = widget.left(width);
			int y = widget.top(height);

			if (widget.on().getAsBoolean() && mouseX >= x && mouseX < x + widget.scaledWidth() && mouseY >= y
					&& mouseY < y + widget.scaledHeight()) {
				return widget;
			}
		}

		return null;
	}

	private void drag(DrawContext context) {
		int freeX = Math.max(1, width - dragged.scaledWidth());
		int freeY = Math.max(1, height - dragged.scaledHeight());
		int x = snap(mouseX - grabX, freeX);
		int y = snap(mouseY - grabY, freeY);
		StyleConfig.get().hudPlaces.put(dragged.id(), new double[] {(double) x / freeX, (double) y / freeY});

		if (x == freeX / 2) {
			context.fill(width / 2, 0, width / 2 + 1, height, 0x60FFFFFF);
		}

		if (y == freeY / 2) {
			context.fill(0, height / 2, width, height / 2 + 1, 0x60FFFFFF);
		}
	}

	/** Hält am Rand etwas Abstand und rastet in der Mitte ein. */
	private static int snap(int value, int free) {
		if (Math.abs(value - free / 2) <= SNAP) {
			return free / 2;
		} else if (value < 2 + SNAP) {
			return Math.min(2, free);
		} else if (value > free - 2 - SNAP) {
			return Math.max(0, free - 2);
		}

		return value;
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		Hud.Widget widget = widgetAt();

		if (widget == null) {
			return super.mouseClicked(click, doubled);
		}

		if (click.button() == 1) {
			StyleConfig.get().hudPlaces.remove(widget.id());
			StyleConfig.get().tune.remove("hud/" + widget.id() + ".size");
			StyleConfig.get().save();
		} else {
			dragged = widget;
			grabX = mouseX - widget.left(width);
			grabY = mouseY - widget.top(height);
		}

		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragged != null) {
			dragged = null;
			StyleConfig.get().save();
			return true;
		}

		return super.mouseReleased(click);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		Hud.Widget widget = dragged != null ? dragged : widgetAt();

		if (widget == null || vertical == 0) {
			return false;
		}

		int percent = (int) Math.round(widget.scale() * 100) + (vertical > 0 ? 10 : -10);
		StyleConfig.get().tune.put("hud/" + widget.id() + ".size", Math.max(50, Math.min(200, percent)));
		StyleConfig.get().save();
		return true;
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
