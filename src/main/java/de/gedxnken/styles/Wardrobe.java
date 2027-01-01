package de.gedxnken.styles;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Wer gerade welche Cosmetics trägt: man selbst und alle in der Nähe, die die Mod auch haben. */
public final class Wardrobe {
	private static final double RANGE = 48;
	private static final int MOST = 12;
	private static final int BATCH = 50;
	private static final long ASK_MS = 4000;
	/** So alt darf ein Look werden, bevor neu gefragt wird. */
	private static final long FRESH_MS = 60_000;
	/** Bei allen, die etwas teilen, öfter, damit eine neue Verwandlung nicht erst nach einer Minute ankommt. */
	private static final long WEARER_MS = 10_000;
	private static final long SHARE_MS = 1500;
	/** Auch ohne Änderung ab und zu melden, sonst löscht der Server den Look irgendwann. */
	private static final long AGAIN_MS = 7L * 24 * 60 * 60 * 1000;
	private static final long FIRST_WAIT = 30_000;
	private static final long LONGEST_WAIT = 15 * 60_000;

	/** look null heißt: gefragt, hat aber keinen. */
	private record Known(StyleConfig look, long time) {
	}

	private static final Motion OWN = new Motion();
	private static final Map<UUID, Known> KNOWN = new HashMap<>();
	private static final Map<UUID, Motion> MOTIONS = new HashMap<>();
	/** Die Spieler, die gerade gezeichnet werden, nach ihrer Nummer im Spiel. */
	private static Map<Integer, Wearer> worn = Map.of();
	private static final Map<String, String> HEADS = new HashMap<>();

	private static boolean asking;
	private static boolean sharing;
	private static long asked;
	private static long quietUntil;
	private static long wait = FIRST_WAIT;
	private static long shareQuietUntil;
	private static long shareWait = FIRST_WAIT;
	private static String pending = "";
	private static long pendingSince;
	private static int ticks;

	private Wardrobe() {
	}

	static void clear() {
		worn = Map.of();
		MOTIONS.clear();
		HEADS.clear();
	}

	/** Zeichnet für jeden mit dessen Einstellungen. */
	static void each(Consumer<Wearer> draw) {
		PlayerEntity player = MinecraftClient.getInstance().player;

		if (player instanceof AbstractClientPlayerEntity self) {
			draw.accept(new Wearer(self, StyleConfig.get(), OWN, true));
		}

		others(draw);
	}

	static void others(Consumer<Wearer> draw) {
		for (Wearer wearer : worn.values()) {
			StyleConfig.as(wearer.config(), () -> draw.accept(wearer));
		}
	}

	/** Einstellungen zu diesem Wesen, null wenn es keine Cosmetics trägt. */
	static StyleConfig config(int entity) {
		PlayerEntity player = MinecraftClient.getInstance().player;

		if (player != null && player.getId() == entity) {
			return StyleConfig.get();
		}

		Wearer wearer = worn.get(entity);
		return wearer == null ? null : wearer.config();
	}

	static AbstractClientPlayerEntity player(int entity) {
		PlayerEntity player = MinecraftClient.getInstance().player;
		Wearer wearer = worn.get(entity);
		return player != null && player.getId() == entity ? (AbstractClientPlayerEntity) player : wearer == null ? null : wearer.player();
	}

	/** Gewählter Kopf eines anderen Spielers, Name in Kleinbuchstaben. */
	static String head(String name) {
		return HEADS.getOrDefault(name, "");
	}

	static void tick(MinecraftClient client) {
		StyleConfig config = StyleConfig.get();
		long now = System.currentTimeMillis();

		if (!Cloud.ready()) {
			return;
		}

		if (!config.enabled || !config.online || !config.onlineOthers) {
			clear();
		} else {
			dress(client, config, now);
			ask(client, now);
		}

		share(config, now);
	}

	private static void dress(MinecraftClient client, StyleConfig config, long now) {
		Vec3d eye = client.player.getLerpedPos(1);
		List<AbstractClientPlayerEntity> near = new ArrayList<>();

		for (PlayerEntity player : client.world.getPlayers()) {
			Known known = KNOWN.get(player.getUuid());

			if (known == null || known.look == null || player == client.player || !(player instanceof AbstractClientPlayerEntity other)) {
				continue;
			}

			HEADS.put(player.getNameForScoreboard().toLowerCase(Locale.ROOT), known.look.headSkin);

			// Wer unsichtbar ist, darf sich durch seine Cosmetics nicht verraten.
			if (!player.isInvisible() && !player.isSpectator() && !player.isSleeping() && player.getLerpedPos(1).distanceTo(eye) < RANGE) {
				near.add(other);
			}
		}

		near.sort(Comparator.comparingDouble(player -> player.getLerpedPos(1).distanceTo(eye)));
		Map<Integer, Wearer> next = new LinkedHashMap<>();
		Map<UUID, Motion> motions = new HashMap<>();

		for (AbstractClientPlayerEntity player : near.subList(0, Math.min(MOST, near.size()))) {
			StyleConfig look = KNOWN.get(player.getUuid()).look;
			Motion motion = MOTIONS.getOrDefault(player.getUuid(), new Motion());
			StyleConfig.as(look, () -> motion.tick(player.getLerpedPos(1), now));
			look.enabled = true;
			motions.put(player.getUuid(), motion);
			next.put(player.getId(), new Wearer(player, look, motion, false));
		}

		MOTIONS.clear();
		MOTIONS.putAll(motions);
		worn = next;
	}

	private static void ask(MinecraftClient client, long now) {
		if (asking || now - asked < ASK_MS || now < quietUntil) {
			return;
		}

		List<UUID> wanted = new ArrayList<>();

		for (PlayerEntity player : client.world.getPlayers()) {
			UUID id = player.getUuid();
			Known known = KNOWN.get(id);

			// Nur echte Accounts, Figuren vom Server haben andere Nummern.
			if (player != client.player && id.version() == 4 && (known == null || now - known.time > (known.look == null ? FRESH_MS : WEARER_MS)) && wanted.size() < BATCH) {
				wanted.add(id);
			}
		}

		if (wanted.isEmpty()) {
			return;
		}

		asking = true;
		asked = now;
		GedxnkenStyles.WORKER.execute(() -> {
			Map<UUID, StyleConfig> found = null;

			try {
				found = Cloud.looks(wanted);
			} catch (IOException | InterruptedException | RuntimeException e) {
				GedxnkenStyles.LOGGER.info("Cosmetics der anderen nicht geladen: {}", e.toString());
			}

			Map<UUID, StyleConfig> looks = found;
			GedxnkenStyles.onClientThread(() -> {
				asking = false;

				if (looks == null) {
					quietUntil = System.currentTimeMillis() + wait;
					wait = Math.min(LONGEST_WAIT, wait * 2);
					return;
				}

				wait = FIRST_WAIT;
				KNOWN.values().removeIf(known -> System.currentTimeMillis() - known.time > 10 * FRESH_MS);
				wanted.forEach(id -> {
					Known before = KNOWN.put(id, new Known(looks.get(id), System.currentTimeMillis()));
					String summary = summary(looks.get(id));

					// Fürs Log: So sieht man, was von jemandem wirklich ankommt.
					if (!summary.equals(summary(before == null ? null : before.look))) {
						GedxnkenStyles.LOGGER.info("Cosmetics: {}", id + " " + summary);
					}
				});
			});
		});
	}

	private static String summary(StyleConfig look) {
		return look == null ? "keine" : SharedLook.pack(look).get("on") + (look.morph ? " Figur " + look.morphModel : "");
	}

	/** Meldet die eigene Auswahl, wenn sie sich geändert hat und eine Weile so bleibt. */
	private static void share(StyleConfig config, long now) {
		if (++ticks % 20 != 0) {
			return;
		}

		boolean show = config.online && config.onlineShare;
		JsonObject look = show ? SharedLook.pack(config) : null;
		String text = look == null ? "" : look.toString();

		if (!text.equals(pending)) {
			pending = text;
			pendingSince = now;
			return;
		}

		boolean old = show && now - config.sharedAt > AGAIN_MS;

		if (sharing || now < shareQuietUntil || now - pendingSince < SHARE_MS || !old && text.equals(config.sharedLook)) {
			return;
		}

		// Wer nichts trägt und nie etwas geteilt hat, taucht auf dem Server gar nicht erst auf.
		if (look != null && config.sharedLook.isEmpty() && look.getAsJsonArray("on").isEmpty() && !look.has("head")) {
			return;
		}

		sharing = true;
		JsonObject sent = look;
		GedxnkenStyles.WORKER.execute(() -> {
			boolean done = false;

			try {
				Cloud.share(sent);
				done = true;
			} catch (IOException | InterruptedException | RuntimeException e) {
				GedxnkenStyles.LOGGER.info("Eigene Cosmetics nicht geteilt: {}", e.toString());
			}

			boolean worked = done;
			GedxnkenStyles.onClientThread(() -> {
				sharing = false;

				if (!worked) {
					shareQuietUntil = System.currentTimeMillis() + shareWait;
					shareWait = Math.min(LONGEST_WAIT, shareWait * 2);
					return;
				}

				shareWait = FIRST_WAIT;
				StyleConfig mine = StyleConfig.get();
				boolean first = mine.sharedAt == 0 && sent != null;
				mine.sharedLook = sent == null ? "" : sent.toString();
				mine.sharedAt = System.currentTimeMillis();
				mine.save();

				if (first) {
					GedxnkenStyles.message(Lang.t("Andere mit Pingu Visuals sehen jetzt deine Cosmetics. Ausschalten: /pingu, Cosmetics online"));
				}
			});
		});
	}
}
