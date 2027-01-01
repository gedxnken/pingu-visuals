package de.gedxnken.styles;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Merkt, wenn der Server hängt: zu wenig TPS, zu viel Ping, Funkstille oder eigene End-Kristalle, die er nicht bestätigt.
 * Schaut nur zu und schickt selbst nichts.
 */
public final class LagWatch {
	private static final long REMEMBER_MS = 8000;
	private static final long SILENCE_MS = 1900;

	/** Eigene Aktion, auf die der Server antworten muss. crystal fehlt beim Setzen. */
	private record Waiting(BlockPos pos, Entity crystal, long since) {
	}

	private record Result(boolean arrived, long time) {
	}

	record Warning(String title, String detail, boolean severe) {
	}

	private static final List<Waiting> WAITING = new ArrayList<>();
	private static final Deque<Result> RESULTS = new ArrayDeque<>();

	private LagWatch() {
	}

	static void clear() {
		WAITING.clear();
		RESULTS.clear();
	}

	/** Ein Kristall wurde auf diesen Block gesetzt, und das Spiel hielt es für möglich. */
	public static void placed(BlockPos ground) {
		placed(ground, System.currentTimeMillis());
	}

	static void placed(BlockPos ground, long now) {
		if (watching()) {
			WAITING.add(new Waiting(new BlockPos(ground.getX(), ground.getY() + 1, ground.getZ()), null, now));
		}
	}

	public static void attacked(Entity entity) {
		attacked(entity, System.currentTimeMillis());
	}

	static void attacked(Entity entity, long now) {
		// Mehrere Schläge auf denselben Kristall zählen einmal.
		if (watching() && entity instanceof EndCrystalEntity && WAITING.stream().noneMatch(waiting -> waiting.crystal == entity)) {
			WAITING.add(new Waiting(null, entity, now));
		}
	}

	private static boolean watching() {
		return StyleConfig.get().enabled && StyleConfig.get().lagWarning && StyleConfig.get().lagCrystals;
	}

	/** Der Server hat ein neues Wesen geschickt. */
	public static void appeared(Entity entity) {
		if (!(entity instanceof EndCrystalEntity) || WAITING.isEmpty()) {
			return;
		}

		Vec3d at = entity.getLerpedPos(1);

		for (Waiting waiting : WAITING) {
			if (waiting.pos != null && waiting.pos.getX() == (int) Math.floor(at.x) && waiting.pos.getY() == (int) Math.floor(at.y + 0.01)
					&& waiting.pos.getZ() == (int) Math.floor(at.z)) {
				WAITING.remove(waiting);
				RESULTS.add(new Result(true, System.currentTimeMillis()));
				return;
			}
		}
	}

	static void tick() {
		tick(System.currentTimeMillis(), ping());
	}

	static void tick(long now, int ping) {
		// So lange darf eine Antwort bei diesem Ping normalerweise dauern.
		long patience = Math.max(500, ping * 2L + 300);
		WAITING.removeIf(waiting -> {
			if (waiting.crystal != null && !waiting.crystal.isAlive()) {
				RESULTS.add(new Result(true, now));
				return true;
			} else if (now - waiting.since > patience) {
				RESULTS.add(new Result(false, now));
				return true;
			}

			return false;
		});
		RESULTS.removeIf(result -> now - result.time > REMEMBER_MS);
	}

	static int ping() {
		MinecraftClient client = MinecraftClient.getInstance();
		PlayerListEntry entry = client.getNetworkHandler() == null || client.player == null ? null
				: client.getNetworkHandler().getPlayerListEntry(client.player.getNameForScoreboard());
		return entry == null ? 0 : entry.getLatency();
	}

	/** Das Schlimmste zuerst oder null, wenn alles läuft. */
	static Warning warning() {
		return MinecraftClient.getInstance().isPaused() ? null : warning(Tps.silence(), Tps.current(), ping());
	}

	static Warning warning(long silence, double tps, int ping) {
		StyleConfig config = StyleConfig.get();
		long lost = RESULTS.stream().filter(result -> !result.arrived).count();

		if (silence > SILENCE_MS) {
			return new Warning(Lang.t("Server antwortet nicht"), Lang.t("seit") + String.format(Locale.ROOT, " %.1f s", silence / 1000.0), true);
		} else if (lost > 0) {
			return new Warning(Lang.t("Crystals gehen nicht durch"), lost + " " + Lang.t("von") + " " + RESULTS.size() + " " + Lang.t("verloren"), true);
		} else if (tps >= 0 && tps < config.lagTps) {
			return new Warning(Lang.t("Server laggt"), String.format(Locale.ROOT, "%.1f TPS", tps), tps < config.lagTps * 0.6);
		} else if (ping > config.lagPing) {
			return new Warning(Lang.t("Hoher Ping"), ping + " ms", false);
		}

		return null;
	}
}
