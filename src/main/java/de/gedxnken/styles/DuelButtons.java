package de.gedxnken.styles;

import java.util.List;
import java.util.Locale;

import de.gedxnken.styles.mixin.HandledScreenAccessor;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;

/** Knöpfe neben dem Invsee nach der RTP-Queue: kämpfen oder mit /rtpqueue wieder aussteigen. */
final class DuelButtons {
	static final String QUEUE = "rtpqueue";
	private static final int WIDTH = 84;
	private static final int HEIGHT = 24;
	private static final int GAP = 6;
	/** So lange nach dem Befehl darf sich das Fenster öffnen, und so lange gilt der Gegner als frisch gefunden. */
	private static final long ANSWER_MS = 8000;
	private static final long FRESH_MS = 60_000;

	private static long asked;
	private static Screen shown;

	private DuelButtons() {
	}

	/** Gerade ging /invsee für den Gegner aus der Queue raus. */
	static void expect() {
		asked = System.currentTimeMillis();
	}

	static void clear() {
		asked = 0;
		shown = null;
	}

	static boolean belongs(Screen screen, String title, long now) {
		String name = Opponents.current();

		if (!StyleConfig.get().queueButtons || name == null || screen instanceof InventoryScreen) {
			return false;
		}

		// Beim Ändern der Fenstergröße kommt dasselbe Fenster noch einmal.
		return screen == shown || now - asked < ANSWER_MS
				|| now - Opponents.since() < FRESH_MS && title.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT));
	}

	static void add(HandledScreen<?> screen) {
		if (!belongs(screen, screen.getTitle().getString(), System.currentTimeMillis())) {
			return;
		}

		shown = screen;
		asked = 0;
		HandledScreenAccessor place = (HandledScreenAccessor) screen;
		int x = Math.min(screen.width - WIDTH - 4, place.gedxnken$x() + place.gedxnken$backgroundWidth() + GAP);
		int y = place.gedxnken$y() + 4;
		List<ClickableWidget> widgets = Screens.getButtons(screen);
		widgets.add(new Button(x, y, "Fighten", "sword", 0xFF3FBF6B, screen::close));
		widgets.add(new Button(x, y + HEIGHT + GAP, "Abbrechen", "close", 0xFFE2554B, () -> leave(screen)));
	}

	private static void leave(Screen screen) {
		clear();
		Opponents.forget();
		screen.close();
		MinecraftClient.getInstance().getNetworkHandler().sendChatCommand(QUEUE);
	}

	private static final class Button extends ClickableWidget {
		private final String label;
		private final String icon;
		private final int color;
		private final Runnable action;

		Button(int x, int y, String label, String icon, int color, Runnable action) {
			super(x, y, WIDTH, HEIGHT, Text.literal(Lang.t(label)));
			this.label = label;
			this.icon = icon;
			this.color = color;
			this.action = action;
		}

		@Override
		protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
			int x = getX();
			int y = getY();
			Ui.rounded(context, x - 1, y - 1, x + WIDTH + 1, y + HEIGHT + 1, 8, isHovered() ? color : 0xFF000000 | Names.mix(Theme.look().back, Theme.look().text, 0.2));
			Ui.rounded(context, x, y, x + WIDTH, y + HEIGHT, 7, 0xFF000000 | (isHovered() ? Theme.look().card : Theme.look().back));
			Ui.rounded(context, x + 4, y + 4, x + 20, y + 20, 5, color);
			Ui.icon(context, icon, x + 7, y + 7, 10, 0xFFFFFFFF);
			var font = MinecraftClient.getInstance().textRenderer;
			Theme.write(context, font, Controls.fit(Lang.t(label), WIDTH - 28), x + 25, y + 8, Theme.text());
		}

		@Override
		public void onClick(Click click, boolean doubled) {
			action.run();
		}

		@Override
		protected void appendClickableNarrations(NarrationMessageBuilder builder) {
			appendDefaultNarrations(builder);
		}
	}
}
