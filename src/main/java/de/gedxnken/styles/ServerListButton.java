package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;

import de.gedxnken.styles.mixin.GameMenuScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

/** Knöpfe oben rechts im Esc-Menü: Server verlassen und die Serverliste öffnen, ohne ihn vorher zu verlassen. */
final class ServerListButton {
	private static final int WIDTH = 76;
	private static final int HEIGHT = 20;
	private static final int EDGE = 4;
	/** Die Ecke bleibt frei, dort sitzt bei manchen Mods eine Weltkugel. */
	private static final int CORNER = 28;

	private ServerListButton() {
	}

	/** Führt aus der Serverliste zurück. Ist man inzwischen vom Server getrennt, gäbe es im Esc-Menü einen Absturz. */
	private static final class Return extends Screen {
		private final Screen menu;

		Return(Screen menu) {
			super(Text.literal(""));
			this.menu = menu;
		}

		@Override
		public void tick() {
			MinecraftClient client = MinecraftClient.getInstance();
			client.setScreen(client.world == null ? null : menu);
		}
	}

	static void add(GameMenuScreen screen) {
		StyleConfig config = StyleConfig.get();
		List<ClickableWidget> widgets = Screens.getButtons(screen);
		// Von rechts nach links: erst der Knopf zum Verlassen, daneben die Serverliste.
		List<ClickableWidget> row = new ArrayList<>();
		ButtonWidget leave = ((GameMenuScreenAccessor) screen).gedxnken$exitButton();

		if (leave != null && (config.leaveCorner || !config.leaveBanner)) {
			banner(screen, leave, config.leaveBanner);
		}

		if (config.leaveCorner && leave != null) {
			int text = MinecraftClient.getInstance().textRenderer.getWidth(leave.getMessage().getString());
			leave.setWidth(Math.max(WIDTH, Math.min(150, text + 14)));
			row.add(leave);
		}

		if (config.serverButton) {
			ButtonWidget button = ButtonWidget.builder(Text.literal("Server List"),
					pressed -> MinecraftClient.getInstance().setScreen(new MultiplayerScreen(new Return(screen))))
					.dimensions(screen.width - CORNER - WIDTH, EDGE, WIDTH, HEIGHT).build();
			widgets.add(button);
			row.add(button);
		}

		PauseMenu.add(widgets, screen.width, screen.height);

		if (!row.isEmpty()) {
			// Andere Mods fügen ihre Knöpfe zum Teil erst nach diesem hinzu, darum jedes Bild prüfen.
			ScreenEvents.beforeRender(screen).register((current, context, mouseX, mouseY, delta) -> arrange(row, widgets, current.width));
		}
	}

	/** Zeichen, mit denen Server-Packs Bilder in einen Text malen oder ihn verschieben. */
	static boolean picture(int code) {
		return code >= 0xE000 && code <= 0xF8FF || code >= 0xF0000;
	}

	/**
	 * Manche Server hängen an den Text des Knopfs ein großes Bild. Mit shown bleibt es an seinem alten
	 * Platz, sonst verschwindet es.
	 */
	private static void banner(Screen screen, ButtonWidget leave, boolean shown) {
		Text message = leave.getMessage();
		String words = words(message.getString());

		if (words.equals(message.getString())) {
			return;
		}

		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		OrderedText text = message.asOrderedText();
		int x = leave.getX() + (leave.getWidth() - font.getWidth(text)) / 2;
		int y = leave.getY() + (leave.getHeight() - 8) / 2;
		leave.setMessage(words.isBlank() ? Text.translatable("menu.disconnect") : Text.literal(words.trim()));

		if (shown) {
			ScreenEvents.afterRender(screen).register((current, context, mouseX, mouseY, delta) -> pictures(context, font, text, x, y));
		}
	}

	static String words(String text) {
		StringBuilder result = new StringBuilder();
		text.codePoints().filter(code -> !picture(code)).forEach(result::appendCodePoint);
		return result.toString();
	}

	/** Zeichnet nur die Bilder; die Buchstaben dazwischen zählen mit ihrer Breite, damit alles an seiner Stelle bleibt. */
	private static void pictures(DrawContext context, TextRenderer font, OrderedText text, int x, int y) {
		List<OrderedText> parts = new ArrayList<>();
		List<Boolean> shown = new ArrayList<>();
		text.accept((index, style, code) -> {
			parts.add(visitor -> visitor.accept(0, style, code));
			shown.add(picture(code));
			return true;
		});
		float at = x;

		for (int i = 0; i < parts.size(); i++) {
			if (shown.get(i)) {
				context.drawTextWithShadow(font, parts.get(i), Math.round(at), y, 0xFFFFFFFF);
			}

			at += font.getTextHandler().getWidth(parts.get(i));
		}
	}

	static void arrange(List<ClickableWidget> row, List<ClickableWidget> widgets, int screenWidth) {
		int end = screenWidth - CORNER;

		for (ClickableWidget button : row) {
			button.setY(EDGE);
			// Knöpfe derselben Reihe, die erst noch ihren Platz bekommen, sind nicht im Weg.
			List<ClickableWidget> others = widgets.stream().filter(other -> !row.contains(other)).toList();
			place(button, others, end);
			end = button.getX() - EDGE;
		}
	}

	/** Rutscht nach links, bis nichts mehr im Weg ist. end ist der rechte Rand. */
	static void place(ClickableWidget button, List<ClickableWidget> others, int end) {
		int width = button.getWidth();
		int x = end - width;

		for (int tries = 0; tries < others.size(); tries++) {
			ClickableWidget blocking = null;

			for (ClickableWidget other : others) {
				if (other != button && other.visible && other.getX() < x + width + 2 && other.getX() + other.getWidth() > x - 2
						&& other.getY() < EDGE + HEIGHT && other.getY() + other.getHeight() > EDGE) {
					blocking = other;
				}
			}

			if (blocking == null) {
				break;
			}

			x = blocking.getX() - width - EDGE;
		}

		button.setX(Math.max(EDGE, x));
	}
}
