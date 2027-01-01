package de.gedxnken.styles;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.TreeMap;

import de.gedxnken.styles.mixin.ChatHudAccessor;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHudLine;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

/** Zeigt neben der Chatzeile unter der Maus, wann sie ankam. Die Nachricht selbst bleibt unverändert. */
public final class ChatTimes {
	private static final int REMEMBER = 1000;
	/** So viel Platz lässt das Spiel unter dem Chat. */
	private static final int BOTTOM = 40;
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM. HH:mm");

	/** Tick, in dem eine Nachricht kam, und die echte Uhrzeit dazu. Den Tick merkt sich das Spiel an jeder Zeile. */
	private static final TreeMap<Integer, Long> TIMES = new TreeMap<>();

	private ChatTimes() {
	}

	public static void added(int tick) {
		added(tick, System.currentTimeMillis());
	}

	static void added(int tick, long now) {
		// Beim Umbrechen nach einer Größenänderung kommen alte Zeilen noch einmal, da gilt die erste Uhrzeit.
		TIMES.putIfAbsent(tick, now);

		while (TIMES.size() > REMEMBER) {
			TIMES.pollFirstEntry();
		}
	}

	/** Nummer der Zeile unter der Maus, von unten ab 0, oder -1. */
	static int line(double mouseX, double mouseY, int height, double scale, int width, int lineHeight, int count) {
		double x = mouseX / scale;
		double up = Math.floor((height - BOTTOM) / scale) - mouseY / scale;
		int line = (int) Math.floor(up / lineHeight);
		return x < 0 || x > width / scale + 12 || up < 0 || line >= count ? -1 : line;
	}

	public static void render(ChatHudAccessor chat, DrawContext context, TextRenderer font, int mouseX, int mouseY) {
		if (!StyleConfig.get().chatTimes) {
			return;
		}

		// Manche Clients verschieben den Chat, dann muss die Maus mit.
		Vector2f mouse = new Matrix3x2f(context.getMatrices()).invert().transformPosition(new Vector2f(mouseX, mouseY));
		List<ChatHudLine.Visible> lines = chat.gedxnken$lines();
		int scrolled = chat.gedxnken$scrolled();
		double scale = chat.gedxnken$scale();
		int lineHeight = chat.gedxnken$lineHeight();
		int count = Math.min(lines.size() - scrolled, chat.gedxnken$visibleCount());
		int line = line(mouse.x, mouse.y, context.getScaledWindowHeight(), scale, chat.gedxnken$width(), lineHeight, count);

		if (line < 0 || line + scrolled >= lines.size()) {
			return;
		}

		Long time = TIMES.get(lines.get(line + scrolled).comp_895());

		if (time == null) {
			return;
		}

		String text = text(time, System.currentTimeMillis(), ZoneId.systemDefault());
		int width = font.getWidth(text) + 12;
		int left = Math.min((int) (chat.gedxnken$width() + 12 * scale) + 4, context.getScaledWindowWidth() - width - 4);
		double middle = (Math.floor((context.getScaledWindowHeight() - BOTTOM) / scale) - (line + 0.5) * lineHeight) * scale;
		int top = (int) Math.round(middle) - 8;
		Ui.rounded(context, left, top, left + width, top + 16, 5, 0xF0141417);
		Theme.write(context, font, text, left + 6, top + 4, Theme.text());
	}

	static String text(long time, long now, ZoneId zone) {
		LocalDateTime then = LocalDateTime.ofInstant(Instant.ofEpochMilli(time), zone);
		boolean today = then.toLocalDate().equals(LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone).toLocalDate());
		return then.format(today ? TIME : DATE) + "  " + ago(Math.max(0, now - time) / 1000);
	}

	private static String ago(long seconds) {
		if (seconds < 3) {
			return Lang.t("gerade eben");
		}

		String amount = seconds < 60 ? seconds + " s" : seconds < 3600 ? seconds / 60 + " min" : seconds / 3600 + " h " + seconds % 3600 / 60 + " min";
		return String.format(Lang.t("vor %s"), amount);
	}
}
