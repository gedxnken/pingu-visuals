package de.gedxnken.styles;

import java.util.List;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;

/** Was die Mod ins Esc-Menü stellt: links die Musik zum Bedienen, rechts der eigene Spieler. */
public final class PauseMenu {
	/** Gerade entsteht die Figur, siehe InventoryScreenMixin. */
	public static boolean drawing;

	/** Halbe Breite der Knöpfe in der Mitte samt Abstand. */
	private static final int MIDDLE = 112;
	private static final int EDGE = 10;
	private static final int TOP = 34;

	private PauseMenu() {
	}

	static void add(List<ClickableWidget> widgets, int width, int height) {
		StyleConfig config = StyleConfig.get();
		int space = width / 2 - MIDDLE - EDGE;

		if (config.enabled && config.pauseMusic && space >= 84) {
			int panel = Math.min(150, space);
			int cover = Math.max(24, Math.min(panel - 16, height - 2 * TOP - Music.BELOW));
			int tall = cover + Music.BELOW;
			widgets.add(new Music(EDGE, Math.max(8, (height - tall) / 2), panel, tall, cover));
			SpotifyWatcher.askVolume();
		}

		if (config.enabled && config.pauseSkin && space >= 50 && MinecraftClient.getInstance().player != null) {
			int tall = Math.min(height - 2 * TOP - 10, (int) (space * 1.9));
			widgets.add(new Figure(width / 2 + MIDDLE, TOP + 10 + (height - 2 * TOP - 10 - tall) / 2, space, tall));
		}
	}

	/** Der eigene Spieler mit Rüstung und Item in der Hand, schaut zur Maus. */
	private static final class Figure extends ClickableWidget {
		private static final int SIGN = 33;

		Figure(int x, int y, int width, int height) {
			super(x, y, width, height, Text.literal(""));
			active = false;
		}

		@Override
		protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
			MinecraftClient client = MinecraftClient.getInstance();

			if (client.player != null) {
				boolean named = StyleConfig.get().pauseName;
				int top = getY() + (named ? SIGN : 0);
				int size = Math.min((getY() + getHeight() - top) * 42 / 100, getWidth() * 3 / 4);

				if (named) {
					sign(context, client);
				}

				drawing = true;

				try {
					InventoryScreen.drawEntity(context, getX(), top, getX() + getWidth(), getY() + getHeight(), size, 0.0625f, mouseX, mouseY, client.player);
				} finally {
					drawing = false;
				}
			}
		}

		/** Name und Kontostand wie ein Namensschild über der Figur. */
		private void sign(DrawContext context, MinecraftClient client) {
			StyleConfig config = StyleConfig.get();
			String name = client.getSession().getUsername();
			String money = Purse.money();
			TextRenderer font = client.textRenderer;
			int wide = font.getWidth(name);
			int half = Math.max(wide, font.getWidth(money)) / 2 + 9;
			int middle = getX() + getWidth() / 2;
			int y = getY() + (money.isEmpty() ? 11 : 0);
			Ui.rounded(context, middle - half, y, middle + half, getY() + SIGN - 4, 6, 0x78101218);
			context.getMatrices().pushMatrix();
			context.getMatrices().translate(middle - wide / 2, y + 5);

			if (config.name) {
				Names.title(context, name);
			} else {
				context.drawTextWithShadow(font, name, 0, 0, 0xFFFFFFFF);
			}

			context.getMatrices().popMatrix();

			if (!money.isEmpty()) {
				context.drawTextWithShadow(font, money, middle - font.getWidth(money) / 2, y + 16, 0xFF6BE675);
			}
		}

		@Override
		protected void appendClickableNarrations(NarrationMessageBuilder builder) {
		}
	}

	static final class Music extends ClickableWidget {
		/** Alles unter dem Cover: Titel, Fortschritt, Knöpfe und Lautstärke. */
		static final int BELOW = 103;
		private static final int PAD = 8;
		private static final double STEP = 0.05;

		private final int cover;
		private int mouseX;
		private int mouseY;
		private boolean dragging;
		/** Zuletzt beim Ziehen geschickter Wert, damit nicht jedes Bild ein Befehl rausgeht. */
		private double sent = -1;

		Music(int x, int y, int width, int height, int cover) {
			super(x, y, width, height, Text.literal("Spotify"));
			this.cover = cover;
		}

		private static TextRenderer font() {
			return MinecraftClient.getInstance().textRenderer;
		}

		private int titleY() {
			return getY() + PAD + cover + 7;
		}

		private int buttonsY() {
			return titleY() + 40;
		}

		private int volumeY() {
			return buttonsY() + 27;
		}

		private int barLeft() {
			return getX() + PAD + 17;
		}

		private int barRight() {
			return getX() + getWidth() - PAD - 17;
		}

		private boolean over(int x, int y, int width, int height) {
			return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
		}

		@Override
		protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
			this.mouseX = mouseX;
			this.mouseY = mouseY;
			SpotifyWatcher.Track track = SpotifyWatcher.current();
			int x = getX();
			int right = x + getWidth();
			int inner = getWidth() - 2 * PAD;
			int middle = x + getWidth() / 2;
			int coverX = middle - cover / 2;
			int coverY = getY() + PAD;
			Theme.window(context, x, getY(), right, getY() + getHeight());

			if (track == null || !Cover.draw(context, coverX, coverY, cover, 6)) {
				Ui.rounded(context, coverX, coverY, coverX + cover, coverY + cover, 6, Theme.card());
				int icon = cover / 3;
				Ui.icon(context, "music", middle - icon / 2, coverY + (cover - icon) / 2, icon, Theme.muted());
			}

			Theme.write(context, font(), Controls.fit(track == null ? Lang.t("Spotify ist still") : track.title(), inner), x + PAD, titleY(), Theme.text());
			Theme.write(context, font(), Controls.fit(track == null ? Lang.t("Starte einen Song in der App") : track.artist(), inner), x + PAD, titleY() + 11, Theme.muted());
			long length = track == null ? 0 : track.durationMs();
			long now = track == null ? 0 : Math.max(0, length > 0 ? Math.min(length, track.now()) : track.now());
			bar(context, x + PAD, right - PAD, titleY() + 24, length > 0 ? (double) now / length : 0, false);
			Theme.write(context, font(), time(now), x + PAD, titleY() + 29, Theme.muted());
			String total = length > 0 ? time(length) : "";
			Theme.write(context, font(), total, right - PAD - font().getWidth(total), titleY() + 29, Theme.muted());

			button(context, "previous", middle - 38, buttonsY() + 2, 18, false, track != null);
			button(context, track != null && track.playing() ? "pause" : "play", middle - 11, buttonsY(), 22, true, track != null);
			button(context, "next", middle + 20, buttonsY() + 2, 18, false, track != null);

			drag();
			double volume = SpotifyWatcher.volume();
			sign(context, x + PAD, volumeY(), false);
			sign(context, right - PAD - 13, volumeY(), true);
			bar(context, barLeft(), barRight(), volumeY() + 5, Math.max(0, volume), overBar() || dragging);
		}

		private static String time(long ms) {
			return ms / 60000 + ":" + String.format("%02d", ms / 1000 % 60);
		}

		private static void bar(DrawContext context, int from, int to, int y, double part, boolean knob) {
			int at = from + (int) Math.round((to - from) * Math.min(1, part));
			Ui.rounded(context, from, y, to, y + 3, 1, Theme.off());

			if (at > from + 1) {
				Ui.rounded(context, from, y, at, y + 3, 1, Theme.accent());
			}

			if (knob) {
				Ui.rounded(context, at - 3, y - 2, at + 4, y + 5, 3, 0xFFFFFFFF);
			}
		}

		private void button(DrawContext context, String icon, int x, int y, int size, boolean strong, boolean usable) {
			boolean hovered = usable && over(x, y, size, size);

			if (strong || hovered) {
				Ui.rounded(context, x, y, x + size, y + size, size / 2, strong && usable ? hovered ? 0xFFFFFFFF : Theme.accent() : Theme.off());
			}

			Ui.icon(context, icon, x + (size - 10) / 2, y + (size - 10) / 2, 10, strong && usable ? Theme.onAccent() : usable ? Theme.text() : Theme.muted());
		}

		private void sign(DrawContext context, int x, int y, boolean plus) {
			boolean hovered = over(x, y, 13, 13);
			Theme.colored(context, x, y, x + 13, y + 13, 4, hovered ? Theme.accent() : Theme.tile());
			int color = hovered ? Theme.onAccent() : Theme.text();
			context.fill(x + 4, y + 6, x + 9, y + 7, color);

			if (plus) {
				context.fill(x + 6, y + 4, x + 7, y + 9, color);
			}
		}

		private boolean overBar() {
			return over(barLeft() - 3, volumeY(), barRight() - barLeft() + 6, 13);
		}

		private void drag() {
			if (dragging) {
				double wanted = Math.round(Math.max(0, Math.min(1, (mouseX - barLeft()) / (double) (barRight() - barLeft()))) * 50) / 50.0;

				if (wanted != sent) {
					sent = wanted;
					SpotifyWatcher.setVolume(wanted);
				}
			}
		}

		@Override
		public void onClick(Click click, boolean doubled) {
			int middle = getX() + getWidth() / 2;

			if (over(middle - 38, buttonsY() + 2, 18, 18)) {
				SpotifyWatcher.send("previous", true);
			} else if (over(middle - 11, buttonsY(), 22, 22)) {
				SpotifyWatcher.send("toggle", true);
			} else if (over(middle + 20, buttonsY() + 2, 18, 18)) {
				SpotifyWatcher.send("next", true);
			} else if (over(getX() + PAD, volumeY(), 13, 13)) {
				louder(-STEP);
			} else if (over(getX() + getWidth() - PAD - 13, volumeY(), 13, 13)) {
				louder(STEP);
			} else if (overBar()) {
				dragging = true;
				sent = -1;
			}
		}

		@Override
		public void onRelease(Click click) {
			dragging = false;
		}

		private static void louder(double change) {
			double volume = SpotifyWatcher.volume();
			SpotifyWatcher.setVolume((volume < 0 ? 0.5 : volume) + change);
		}

		@Override
		public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
			if (vertical != 0) {
				louder(vertical > 0 ? STEP : -STEP);
			}

			return true;
		}

		@Override
		protected void appendClickableNarrations(NarrationMessageBuilder builder) {
		}
	}
}
