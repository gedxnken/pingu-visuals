package de.gedxnken.styles;

import java.awt.Color;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2fStack;

/** Anzeigen auf dem Bildschirm. Position und Sichtbarkeit stellt man im Menü ein. */
public final class Hud {
	/** Breite von FPS, Ping und TPS. */
	private static final int SMALL = 58;
	private static final int KEY = 18;
	private static final int KEY_GAP = 2;
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
	static final String[] ARMOR_LAYOUTS = {"Senkrecht", "Waagerecht"};
	private static final int ARMOR_CELL = 30;
	static final String[] ARMOR_STYLES = {"Balken", "Prozent", "Beides"};
	private static final long COMBO_MS = 3000;
	private static final EquipmentSlot[] ARMOR = {slot("HEAD"), slot("CHEST"), slot("LEGS"), slot("FEET")};

	/** Zeichnet den Inhalt; sample heißt Beispielwerte für den Editor. */
	interface Painter {
		void draw(DrawContext context, int x, int y, boolean sample);
	}

	/** x und y (0..1) sind der Startplatz innerhalb des freien Raums. */
	record Widget(String id, String name, int width, int height, double x, double y, BooleanSupplier on,
			BooleanSupplier hasContent, Painter painter) {
		/** Die Rüstung ist waagerecht anders geformt. */
		@Override
		public int width() {
			return id.equals("armor") && flatArmor() ? 4 * ARMOR_CELL + 4 : width;
		}

		@Override
		public int height() {
			return id.equals("armor") && flatArmor() ? StyleConfig.get().hudArmorStyle == 2 ? 36 : StyleConfig.get().hudArmorStyle == 1 ? 30 : 26 : height;
		}

		int left(int screenWidth) {
			return (int) Math.round(place()[0] * (screenWidth - scaledWidth()));
		}

		int top(int screenHeight) {
			return (int) Math.round(place()[1] * (screenHeight - scaledHeight()));
		}

		void draw(DrawContext context, int left, int top, boolean sample) {
			Matrix3x2fStack matrices = context.getMatrices();
			matrices.pushMatrix();

			try {
				matrices.translate(left, top);
				matrices.scale((float) scale());
				StyleConfig.with("hud/" + id, () -> painter.draw(context, 0, 0, sample));
			} finally {
				matrices.popMatrix();
			}
		}

		double scale() {
			return StyleConfig.get().tune("hud/" + id + ".size");
		}

		int scaledWidth() {
			return (int) Math.ceil(width() * scale());
		}

		int scaledHeight() {
			return (int) Math.ceil(height() * scale());
		}

		private double[] place() {
			double[] saved = StyleConfig.get().hudPlaces.get(id);
			return saved != null && saved.length == 2 ? saved : new double[] {x, y};
		}
	}

	private static final BooleanSupplier ALWAYS = () -> true;

	static final List<Widget> WIDGETS = List.of(
			new Widget("fps", "FPS", SMALL, 16, 0.01, 0.02, () -> StyleConfig.get().hudFps, ALWAYS, Hud::fps),
			new Widget("ping", "Ping", SMALL, 16, 0.01, 0.092, () -> StyleConfig.get().hudPing, ALWAYS, Hud::ping),
			new Widget("tps", "TPS", SMALL, 16, 0.01, 0.164, () -> StyleConfig.get().hudTps, ALWAYS, Hud::tps),
			new Widget("clock", "Uhrzeit", SMALL, 16, 0.01, 0.236, () -> StyleConfig.get().hudClock, ALWAYS, Hud::clock),
			new Widget("day", "Tag", SMALL, 16, 0.01, 0.308, () -> StyleConfig.get().hudDay, ALWAYS, Hud::day),
			new Widget("coords", "Koordinaten", 112, 16, 0.01, 0.38, () -> StyleConfig.get().hudCoords, ALWAYS, Hud::coords),
			new Widget("keys", "Tasten und CPS", 3 * KEY + 2 * KEY_GAP, 4 * KEY - 2 + 3 * KEY_GAP, 0.01, 0.66,
					() -> StyleConfig.get().hudKeys, ALWAYS, Hud::keys),
			new Widget("armor", "Rüstung", 52, 74, 0.99, 0.55, () -> StyleConfig.get().hudArmor, Hud::hasArmor, Hud::armor),
			new Widget("totems", "Totems", 40, 20, 0.70, 0.99, () -> StyleConfig.get().hudTotems, () -> totems() != null,
					Hud::totems),
			new Widget("combo", "Combo", 64, 16, 0.5, 0.62, () -> StyleConfig.get().hudCombo, () -> combo() > 1, Hud::combo),
			new Widget("spotify", "Spotify", 140, 32, 0.99, 0.02, () -> StyleConfig.get().hudSpotify,
					() -> SpotifyWatcher.current() != null, Hud::spotify),
			new Widget("opponent", "Gegner", 124, 32, 0.99, 0.18, () -> StyleConfig.get().hudOpponent,
					Opponents::fighting, Hud::opponent),
			new Widget("lag", "Lag-Warnung", 156, 32, 0.5, 0.16, () -> StyleConfig.get().lagWarning, () -> LagWatch.warning() != null, Hud::lag),
			new Widget("elytra", "Wichtige Items", 156, 32, 0.5, 0.27, () -> StyleConfig.get().elytraFirst && StyleConfig.get().wantedHud, ElytraFirst::found, Hud::elytra));

	private static final Deque<Long> LEFT_CLICKS = new ArrayDeque<>();
	private static final Deque<Long> RIGHT_CLICKS = new ArrayDeque<>();
	private static int combo;
	private static long comboTime;
	private static int lastOwnHurt;

	private Hud() {
	}

	private static EquipmentSlot slot(String name) {
		return Enum.valueOf(EquipmentSlot.class, name);
	}

	static void render(DrawContext context) {
		MinecraftClient client = MinecraftClient.getInstance();

		if (!StyleConfig.get().enabled || client.player == null || client.options.hudHidden
				|| client.debugHudEntryList.isF3Enabled() || client.currentScreen instanceof HudEditor) {
			return;
		}

		int width = context.getScaledWindowWidth();
		int height = context.getScaledWindowHeight();

		if (DebugGuard.asking()) {
			askF3(context, width, height);
		}

		for (Widget widget : WIDGETS) {
			if (widget.on().getAsBoolean() && widget.hasContent().getAsBoolean()) {
				// Ein Fehler in einer Anzeige soll die anderen nicht mitnehmen.
				GedxnkenStyles.draw(widget.name(),
						() -> widget.draw(context, widget.left(width), widget.top(height), false));
			}
		}
	}

	/** Rückfrage über der Hotbar; der Balken zeigt, wie lange der zweite Druck noch zählt. */
	private static void askF3(DrawContext context, int width, int height) {
		String title = Lang.t("F3 wirklich öffnen?");
		String help = Lang.t("Zum Bestätigen nochmal drücken");
		int box = Math.max(font().getWidth(title), font().getWidth(help)) + 20;
		int x = (width - box) / 2;
		int y = height / 2 + 24;
		Theme.window(context, x, y, x + box, y + 36);
		text(context, title, (width - font().getWidth(title)) / 2, y + 7, Theme.text());
		text(context, help, (width - font().getWidth(help)) / 2, y + 18, Theme.muted());
		context.fill(x + 10, y + 30, x + 10 + (int) ((box - 20) * DebugGuard.left()), y + 31, accent());
	}

	/** Wird bei jedem echten Tastendruck aufgerufen, nicht beim Halten. */
	public static void onPress(boolean attack) {
		(attack ? LEFT_CLICKS : RIGHT_CLICKS).add(System.currentTimeMillis());
	}

	private static int perSecond(Deque<Long> clicks) {
		long now = System.currentTimeMillis();

		while (!clicks.isEmpty() && now - clicks.peek() > 1000) {
			clicks.poll();
		}

		return clicks.size();
	}

	/** Treffer in Folge, bis man selbst getroffen wird oder zu lange pausiert. */
	static void onHit() {
		combo = combo() + 1;
		comboTime = System.currentTimeMillis();
	}

	private static int combo() {
		return System.currentTimeMillis() - comboTime > COMBO_MS ? 0 : combo;
	}

	static void tick(PlayerEntity player) {
		if (player.hurtTime > lastOwnHurt) {
			combo = 0;
		}

		lastOwnHurt = player.hurtTime;
		// Hält die Listen klein, auch wenn die Anzeige aus ist.
		perSecond(LEFT_CLICKS);
		perSecond(RIGHT_CLICKS);
	}

	private static TextRenderer font() {
		return MinecraftClient.getInstance().textRenderer;
	}

	private static int accent() {
		return Theme.accent();
	}

	private static void text(DrawContext context, String text, int x, int y, int color) {
		Theme.write(context, font(), text, x, y, color);
	}

	private static String fit(String text, int maxWidth) {
		return font().getWidth(text) <= maxWidth ? text
				: font().trimToWidth(text, maxWidth - font().getWidth("...")) + "...";
	}

	/** Kleine Anzeige aus Zahl und grauer Einheit, mittig. */
	private static void small(DrawContext context, String value, String unit, int color, int x, int y) {
		Theme.hud(context, x, y, x + SMALL, y + 16, 5);
		int start = x + (SMALL - font().getWidth(value + " " + unit) + 1) / 2;
		text(context, value, start, y + 4, color);
		text(context, unit, start + font().getWidth(value + " "), y + 4, Theme.muted());
	}

	private static void fps(DrawContext context, int x, int y, boolean sample) {
		small(context, Integer.toString(MinecraftClient.getInstance().getCurrentFps()), "FPS", Theme.text(), x, y);
	}

	private static void ping(DrawContext context, int x, int y, boolean sample) {
		small(context, sample ? "23" : ping(MinecraftClient.getInstance().player.getNameForScoreboard()), "ms", Theme.text(), x, y);
	}

	private static void clock(DrawContext context, int x, int y, boolean sample) {
		small(context, LocalTime.now().format(CLOCK), Lang.t("Uhr"), Theme.text(), x, y);
	}

	/**
	 * Wie lange die Welt schon läuft. Die Uhrzeit aus F3 taugt dafür nicht: Netzwerke stellen sie auf allen Servern gleich,
	 * dann steht überall derselbe Tag.
	 */
	static long daysRun() {
		return Math.max(0, MinecraftClient.getInstance().world.getTime() / 24000);
	}

	static long daysCalendar() {
		return Math.max(0, MinecraftClient.getInstance().world.getTimeOfDay() / 24000);
	}

	private static void day(DrawContext context, int x, int y, boolean sample) {
		String day = Lang.t("Tag");
		String number = Long.toString(StyleConfig.get().dayCalendar == 0 ? daysRun() : daysCalendar());
		Theme.hud(context, x, y, x + SMALL, y + 16, 5);
		int start = x + (SMALL - font().getWidth(day + " " + number) + 1) / 2;
		text(context, day, start, y + 4, Theme.muted());
		text(context, number, start + font().getWidth(day + " "), y + 4, Theme.text());
	}

	private static void tps(DrawContext context, int x, int y, boolean sample) {
		double tps = Tps.current();

		if (tps < 0) {
			small(context, sample ? "20.0" : "-", "TPS", Theme.text(), x, y);
		} else {
			small(context, String.format(Locale.ROOT, "%.1f", tps), "TPS",
					tps >= 18 ? Theme.text() : tps >= 14 ? 0xFFFFC85A : 0xFFFF6B5E, x, y);
		}
	}

	private static String ping(String name) {
		PlayerListEntry entry = MinecraftClient.getInstance().getNetworkHandler().getPlayerListEntry(name);
		return entry == null ? "-" : Integer.toString(entry.getLatency());
	}

	private static void coords(DrawContext context, int x, int y, boolean sample) {
		Vec3d pos = MinecraftClient.getInstance().player.getLerpedPos(1);
		String value = CoordShuffler.hud((int) Math.floor(pos.x), (int) Math.floor(pos.y), (int) Math.floor(pos.z));
		Theme.hud(context, x, y, x + 112, y + 16, 5);
		text(context, "XYZ", x + 6, y + 4, Theme.muted());
		text(context, fit(value, 80), x + 28, y + 4, Theme.text());
	}

	private static void keys(DrawContext context, int x, int y, boolean sample) {
		MinecraftClient client = MinecraftClient.getInstance();
		int step = KEY + KEY_GAP;
		key(context, client.options.forwardKey, x + step, y, KEY, KEY);
		key(context, client.options.leftKey, x, y + step, KEY, KEY);
		key(context, client.options.backKey, x + step, y + step, KEY, KEY);
		key(context, client.options.rightKey, x + 2 * step, y + step, KEY, KEY);
		int half = (3 * KEY + 2 * KEY_GAP - KEY_GAP) / 2;
		mouse(context, client.options.attackKey, "L", perSecond(LEFT_CLICKS), x, y + 2 * step, half);
		mouse(context, client.options.useKey, "R", perSecond(RIGHT_CLICKS), x + half + KEY_GAP, y + 2 * step, half);
		boolean jump = client.options.jumpKey.isPressed();
		int barY = y + 3 * step;
		keyBack(context, x, barY, x + 3 * step - KEY_GAP, barY + KEY - 2, jump);
		context.fill(x + 14, barY + 7, x + 3 * step - KEY_GAP - 14, barY + 9, jump ? Theme.onAccent() : Theme.muted());
	}

	private static void keyBack(DrawContext context, int x1, int y1, int x2, int y2, boolean pressed) {
		if (pressed) {
			Theme.colored(context, x1, y1, x2, y2, Theme.glass() ? 7 : 4, accent());
		} else {
			Theme.hud(context, x1, y1, x2, y2, 4);
		}
	}

	private static void key(DrawContext context, KeyBinding key, int x, int y, int width, int height) {
		boolean pressed = key.isPressed();
		String label = fit(key.getBoundKeyLocalizedText().getString().toUpperCase(java.util.Locale.ROOT), width - 2);
		keyBack(context, x, y, x + width, y + height, pressed);
		Theme.label(context, font(), label, x + (width - font().getWidth(label) + 1) / 2, y + (height - 7) / 2,
				pressed ? Theme.onAccent() : Theme.text(), !pressed);
	}

	private static void mouse(DrawContext context, KeyBinding key, String side, int clicks, int x, int y, int width) {
		boolean pressed = key.isPressed();
		String label = clicks > 0 ? Integer.toString(clicks) : side;
		keyBack(context, x, y, x + width, y + KEY, pressed);
		Theme.label(context, font(), label, x + (width - font().getWidth(label) + 1) / 2, y + 6, pressed ? Theme.onAccent() : Theme.text(),
				!pressed);
	}

	private static boolean hasArmor() {
		for (EquipmentSlot slot : ARMOR) {
			if (!MinecraftClient.getInstance().player.getEquippedStack(slot).isEmpty()) {
				return true;
			}
		}

		return false;
	}

	private static boolean flatArmor() {
		return StyleConfig.get().hudArmorLayout == 1;
	}

	private static void armor(DrawContext context, int x, int y, boolean sample) {
		if (flatArmor()) {
			flatArmor(context, x, y, sample);
			return;
		}

		Theme.hud(context, x, y, x + 52, y + 74, 5);

		for (int i = 0; i < ARMOR.length; i++) {
			ItemStack stack = MinecraftClient.getInstance().player.getEquippedStack(ARMOR[i]);
			int rowY = y + 2 + i * 18;

			if (stack.isEmpty()) {
				if (sample) {
					durability(context, 100 - i * 28, x + 23, rowY);
				} else {
					text(context, "-", x + 23, rowY + 5, Theme.muted());
				}

				continue;
			}

			context.drawItem(stack, x + 3, rowY + 1);

			if (stack.isDamageable()) {
				int percent = 100 - stack.getDamage() * 100 / Math.max(1, stack.getMaxDamage());
				durability(context, percent, x + 23, rowY);
			}
		}
	}

	/** Alle vier Teile nebeneinander, der Zustand steht darunter. */
	private static void flatArmor(DrawContext context, int x, int y, boolean sample) {
		int style = StyleConfig.get().hudArmorStyle;
		Theme.hud(context, x, y, x + 4 * ARMOR_CELL + 4, y + (style == 2 ? 36 : style == 1 ? 30 : 26), 5);

		for (int i = 0; i < ARMOR.length; i++) {
			ItemStack stack = MinecraftClient.getInstance().player.getEquippedStack(ARMOR[i]);
			int middle = x + 2 + i * ARMOR_CELL + ARMOR_CELL / 2;

			if (stack.isEmpty() && !sample) {
				text(context, "-", middle - font().getWidth("-") / 2, y + 7, Theme.muted());
				continue;
			} else if (!stack.isEmpty()) {
				context.drawItem(stack, middle - 8, y + 2);
			}

			if (!stack.isEmpty() && !stack.isDamageable()) {
				continue;
			}

			int percent = stack.isEmpty() ? 100 - i * 28 : 100 - stack.getDamage() * 100 / Math.max(1, stack.getMaxDamage());
			int color = Color.HSBtoRGB(percent / 300f, 0.72f, 1);

			if (style > 0) {
				String label = percent + "%";
				text(context, label, middle - font().getWidth(label) / 2, y + 20, color);
			}

			if (style != 1) {
				int top = y + (style == 0 ? 20 : 30);
				Ui.rounded(context, middle - 11, top, middle + 11, top + 3, 1, Theme.off());
				context.fill(middle - 11, top, middle - 11 + Math.max(1, Math.round(22 * percent / 100f)), top + 3, color);
			}
		}
	}

	/** Von Grün über Gelb nach Rot, wie der Balken am Item. */
	private static void durability(DrawContext context, int percent, int x, int y) {
		int style = StyleConfig.get().hudArmorStyle;
		int color = Color.HSBtoRGB(percent / 300f, 0.72f, 1);

		if (style > 0) {
			text(context, percent + "%", x, y + (style == 1 ? 5 : 2), color);
		}

		if (style != 1) {
			int top = y + (style == 0 ? 7 : 12);
			int high = style == 0 ? 4 : 3;
			Ui.rounded(context, x, top, x + 25, top + high, 1, Theme.off());
			context.fill(x, top, x + Math.max(1, Math.round(25 * percent / 100f)), top + high, color);
		}
	}

	/** Irgendein Totem aus dem Inventar oder null. */
	private static ItemStack totems() {
		PlayerInventory inventory = MinecraftClient.getInstance().player.getInventory();

		for (int i = 0; i < inventory.size(); i++) {
			if (isTotem(inventory.getStack(i))) {
				return inventory.getStack(i);
			}
		}

		return null;
	}

	private static boolean isTotem(ItemStack stack) {
		return !stack.isEmpty() && DropLock.id(stack).equals("minecraft:totem_of_undying");
	}

	private static void totems(DrawContext context, int x, int y, boolean sample) {
		PlayerInventory inventory = MinecraftClient.getInstance().player.getInventory();
		int count = 0;

		for (int i = 0; i < inventory.size(); i++) {
			count += isTotem(inventory.getStack(i)) ? inventory.getStack(i).getCount() : 0;
		}

		Theme.hud(context, x, y, x + 40, y + 20, 5);
		ItemStack stack = totems();

		if (stack != null) {
			context.drawItem(stack, x + 3, y + 2);
		} else {
			text(context, "T", x + 8, y + 6, Theme.muted());
		}

		text(context, "x" + count, x + 22, y + 6, count == 1 ? 0xFFFFC85A : Theme.text());
	}

	private static void combo(DrawContext context, int x, int y, boolean sample) {
		String value = Integer.toString(sample ? 5 : combo());
		int width = font().getWidth(value + " Combo");
		Theme.hud(context, x, y, x + 64, y + 16, 5);
		int start = x + (64 - width) / 2;
		text(context, value, start, y + 4, accent());
		text(context, "Combo", start + font().getWidth(value + " "), y + 4, Theme.text());
	}

	private static void spotify(DrawContext context, int x, int y, boolean sample) {
		SpotifyWatcher.Track track = SpotifyWatcher.current();
		String title = track == null ? Lang.t("Songtitel") : track.title();
		String artist = track == null ? Lang.t("Interpret") : track.artist();
		Theme.hud(context, x, y, x + 140, y + 32, 6);

		// Solange es kein Cover gibt, steht dort die Note.
		if (track == null || !Cover.draw(context, x + 5, y + 5, 18, 4)) {
			Theme.colored(context, x + 5, y + 5, x + 23, y + 23, 5, accent());
			Ui.icon(context, "music", x + 8, y + 8, 12, Theme.onAccent());
		}

		text(context, fit(title, 106), x + 28, y + 5, Theme.text());
		text(context, fit(artist, 106), x + 28, y + 15, Theme.muted());
		double part = track == null || track.durationMs() <= 0 ? 0.4
				: Math.max(0, Math.min(1, (double) track.now() / track.durationMs()));
		context.fill(x + 6, y + 27, x + 134, y + 29, Theme.off());
		context.fill(x + 6, y + 27, x + 6 + (int) Math.round(128 * part), y + 29, accent());
	}

	private static void lag(DrawContext context, int x, int y, boolean sample) {
		LagWatch.Warning warning = sample ? new LagWatch.Warning(Lang.t("Server laggt"), "11.4 TPS", false) : LagWatch.warning();

		if (warning == null) {
			return;
		}

		int color = warning.severe() ? 0xFFFF6B5E : 0xFFFFC85A;
		// Bei ernsten Problemen blinkt das Zeichen.
		boolean lit = !warning.severe() || System.currentTimeMillis() % 700 < 450;
		Theme.hud(context, x, y, x + 156, y + 32, 6);
		Theme.colored(context, x + 5, y + 7, x + 23, y + 25, 5, lit ? color : Theme.off());
		Ui.icon(context, "warning", x + 8, y + 10, 12, Theme.onAccent());
		text(context, fit(warning.title(), 122), x + 29, y + 7, Theme.text());
		text(context, fit(warning.detail(), 122), x + 29, y + 18, color);
	}

	private static void elytra(DrawContext context, int x, int y, boolean sample) {
		PlayerEntity player = MinecraftClient.getInstance().player;
		boolean space = sample || ElytraFirst.fits(player.getInventory());
		String meters = "  " + (sample ? "7" : Integer.toString((int) Math.round(ElytraFirst.distance()))) + " m";
		String title = fit(sample ? "Elytra" : ElytraFirst.name(), 122 - font().getWidth(meters)) + meters;
		String key = GedxnkenStyles.spaceKey == null ? "" : GedxnkenStyles.spaceKey.getBoundKeyLocalizedText().getString();
		Theme.hud(context, x, y, x + 156, y + 32, 6);
		Theme.colored(context, x + 5, y + 7, x + 23, y + 25, 5, 0xFF000000 | ElytraFirst.color());
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate(x + 14, y + 16);
		matrices.rotate((float) (sample ? 0.6 : ElytraFirst.angle(player)));
		Ui.icon(context, "arrow", -6, -6, 12, Theme.onAccent());
		matrices.popMatrix();
		text(context, title, x + 29, y + 7, Theme.text());
		text(context, fit(space ? Lang.t("Platz ist frei") : Lang.t("Inventar voll:") + " " + key + " " + Lang.t("macht Platz"), 122), x + 29, y + 18,
				space ? Theme.muted() : 0xFFFF6B5E);
	}

	private static void opponent(DrawContext context, int x, int y, boolean sample) {
		String name = sample && Opponents.current() == null ? Lang.t("Gegnername") : Opponents.current();
		int meetings = Math.max(1, Opponents.meetings());
		long seconds = Opponents.current() == null ? 0 : (System.currentTimeMillis() - Opponents.since()) / 1000;
		Theme.hud(context, x, y, x + 124, y + 32, 6);
		Theme.colored(context, x + 5, y + 7, x + 23, y + 25, 5, accent());
		Ui.icon(context, "sword", x + 8, y + 10, 12, Theme.onAccent());
		text(context, fit(name, 90), x + 29, y + 7, Theme.text());
		String ping = sample ? "23" : ping(name);
		String detail = String.format("%d:%02d", seconds / 60, seconds % 60) + (ping.equals("-") ? "" : "  " + ping + " ms")
				+ (meetings > 1 ? "  " + meetings + Lang.t(". Mal") : "");
		text(context, fit(detail, 90), x + 29, y + 18, Theme.muted());
	}
}
