package de.gedxnken.styles;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.MinecraftClient;

/** Liest den Gegner aus der Servermeldung der RTP-Queue und merkt ihn sich für das HUD und /invsee. */
final class Opponents {
	/**
	 * Zum Beispiel "[HugoSMP] Opponent found: Name. World: Normal World." Davor ist nur ein kurzes Präfix
	 * ohne Doppelpunkt erlaubt, damit niemand die Meldung im Chat nachmachen kann.
	 */
	private static final Pattern MESSAGE = Pattern.compile(
			"^[^:]{0,24}?\\bOpponent found: (\\.?[A-Za-z0-9_]{1,16})\\.? World:.*", Pattern.CASE_INSENSITIVE);
	private static final long REPEAT_MS = 5000;

	private static String waiting;
	private static long runAt;
	private static String lastName = "";
	private static long lastTime;
	/** Begegnungen seit dem Spielstart, wird nicht gespeichert. */
	private static final Map<String, Integer> MEETINGS = new HashMap<>();
	private static String current;
	private static long since;
	private static long lastHit;
	/** So lange bleibt der Gegner ohne Treffer im HUD. */
	private static final long FORGET_MS = 60_000;

	private Opponents() {
	}

	/** Name des Gegners oder null, wenn die Meldung etwas anderes ist. */
	static String parse(String message) {
		String plain = message.replaceAll("§.", "").replaceAll("\\s+", " ").trim();
		Matcher matcher = MESSAGE.matcher(plain);
		return matcher.matches() ? matcher.group(1) : null;
	}

	static void onMessage(String message) {
		String name = parse(message);
		long now = System.currentTimeMillis();

		if (name == null || name.equals(lastName) && now - lastTime < REPEAT_MS) {
			return;
		}

		lastName = name;
		lastTime = now;
		current = name;
		since = now;
		MEETINGS.merge(name, 1, Integer::sum);
		StyleConfig config = StyleConfig.get();

		if (config.autoInvsee) {
			waiting = name;
			runAt = now + config.invseeDelay * 1000L;
		}
	}

	static void tick(MinecraftClient client) {
		if (waiting != null && System.currentTimeMillis() >= runAt) {
			String name = waiting;
			waiting = null;
			DuelButtons.expect();
			client.getNetworkHandler().sendChatCommand("invsee " + name);
		}
	}

	static String current() {
		return current;
	}

	static long since() {
		return since;
	}

	/** Spielername des Wesens, das gerade Schaden genommen hat. */
	static void onHit(String name) {
		if (name.equalsIgnoreCase(current)) {
			lastHit = System.currentTimeMillis();
		}
	}

	/** Seit der Meldung oder dem letzten Treffer ist noch keine Minute vergangen. */
	static boolean fighting() {
		return current != null && System.currentTimeMillis() - Math.max(since, lastHit) < FORGET_MS;
	}

	static int meetings() {
		return current == null ? 0 : MEETINGS.get(current);
	}

	/** Der Kampf ist abgesagt. */
	static void forget() {
		waiting = null;
		current = null;
	}

	static void clear() {
		DuelButtons.clear();
		waiting = null;
		current = null;
	}
}
