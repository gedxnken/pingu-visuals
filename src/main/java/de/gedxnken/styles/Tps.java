package de.gedxnken.styles;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Misst die TPS des Servers. Er schickt alle 20 Ticks seine Weltzeit; wie viel echte Zeit dazwischen vergeht, zeigt, wie
 * schnell er wirklich läuft. Die Ankunft wird im Netzwerk-Thread gestoppt, sonst würden eigene Ruckler wie Serverlag aussehen.
 */
public final class Tps {
	static final int SHORT = 10_000;
	static final int LONG = 60_000;
	private static final int MAX_JUMP = 400;

	private record Sample(long worldTime, long realTime) {
	}

	/**
	 * Manche Server mischen echte und vorgetäuschte Weltzeiten. Was zusammenpasst, landet in derselben Spur, damit ein
	 * Sprung nicht die ganze Messung löscht.
	 */
	private static final List<Deque<Sample>> TRACKS = new ArrayList<>();
	/** Falls die Zeit stillsteht oder Unsinn ist: nur die Ankunft zählt, zwischen zwei Paketen liegen immer 20 Ticks. */
	private static final Deque<Sample> ARRIVALS = new ArrayDeque<>();
	private static final int MAX_TRACKS = 8;
	private static final int PACKET_TICKS = 20;
	/** Dichter aufeinander gehören Pakete zusammen und sind kein eigener Takt. */
	private static final int TOGETHER = 400;
	private static Object seen;

	private Tps() {
	}

	static void clear() {
		synchronized (TRACKS) {
			TRACKS.clear();
			ARRIVALS.clear();
			seen = null;
		}
	}

	/** Jedes Paket zählt einmal, beim ersten Mal, egal in welchem Thread es zuerst auftaucht. */
	public static void onPacket(Object packet, long worldTime) {
		synchronized (TRACKS) {
			if (packet == seen) {
				return;
			}

			seen = packet;
		}

		onWorldTime(worldTime, System.nanoTime() / 1_000_000);
	}

	static void onWorldTime(long worldTime, long now) {
		synchronized (TRACKS) {
			if (ARRIVALS.isEmpty() || now - ARRIVALS.getLast().realTime >= TOGETHER) {
				add(ARRIVALS, ARRIVALS.isEmpty() ? 0 : ARRIVALS.getLast().worldTime + PACKET_TICKS, now);
			}

			TRACKS.removeIf(track -> now - track.getLast().realTime > LONG);

			for (Deque<Sample> track : TRACKS) {
				long passed = worldTime - track.getLast().worldTime;

				if (passed == 0) {
					return;
				} else if (passed > 0 && passed <= MAX_JUMP) {
					add(track, worldTime, now);
					return;
				}
			}

			if (TRACKS.size() >= MAX_TRACKS) {
				TRACKS.remove(0);
			}

			Deque<Sample> track = new ArrayDeque<>();
			track.add(new Sample(worldTime, now));
			TRACKS.add(track);
		}
	}

	private static void add(Deque<Sample> track, long worldTime, long now) {
		track.add(new Sample(worldTime, now));

		while (now - track.getFirst().realTime > LONG) {
			track.poll();
		}
	}

	/** Die Spur, die zuletzt weiterlief, sonst die Ankunftszeiten. */
	private static Deque<Sample> best() {
		Deque<Sample> best = null;

		for (Deque<Sample> track : TRACKS) {
			if (track.size() > 1 && (best == null || track.getLast().realTime > best.getLast().realTime)) {
				best = track;
			}
		}

		// Kommen noch Pakete, aber diese Spur steht schon länger, dann war sie von einer anderen Welt.
		return best == null || ARRIVALS.size() > 2 && ARRIVALS.getLast().realTime - best.getLast().realTime > 2500 ? ARRIVALS : best;
	}

	/** Millisekunden seit der letzten Weltzeit; normal kommt jede Sekunde eine. 0, solange noch nichts gemessen ist. */
	static long silence() {
		synchronized (TRACKS) {
			return ARRIVALS.size() < 2 ? 0 : System.nanoTime() / 1_000_000 - ARRIVALS.getLast().realTime;
		}
	}

	/** Zwischen 0 und 20 oder -1, solange noch nichts gemessen ist. */
	static double current() {
		return current(System.nanoTime() / 1_000_000);
	}

	static double current(long now) {
		return rate(now, SHORT);
	}

	static double average() {
		return rate(System.nanoTime() / 1_000_000, LONG);
	}

	/** TPS über die letzten window Millisekunden. */
	static double rate(long now, int window) {
		List<Sample> samples = new ArrayList<>();

		synchronized (TRACKS) {
			Deque<Sample> times = best();

			for (Sample sample : times) {
				if (times.getLast().realTime - sample.realTime <= window) {
					samples.add(sample);
				}
			}
		}

		if (samples.size() < 2) {
			return -1;
		}

		Sample first = samples.get(0);
		Sample last = samples.get(samples.size() - 1);
		double seconds = Math.max(0.05, (last.realTime - first.realTime) / 1000.0);
		double ticks = slope(samples) * seconds;
		// Hängt der Server, kommt nichts mehr: Dann zählt die Wartezeit mit.
		double waiting = (now - last.realTime) / 1000.0;
		double usual = seconds / (samples.size() - 1);

		if (waiting > usual * 2) {
			seconds += waiting - usual;
		}

		return Math.max(0, Math.min(20, ticks / seconds));
	}

	/** Ausgleichsgerade durch alle Messungen, damit ein einzelnes verspätetes Paket kaum zählt. */
	private static double slope(List<Sample> samples) {
		Sample first = samples.get(0);
		double x = 0;
		double y = 0;

		for (Sample sample : samples) {
			x += (sample.realTime - first.realTime) / 1000.0 / samples.size();
			y += (double) (sample.worldTime - first.worldTime) / samples.size();
		}

		double both = 0;
		double square = 0;

		for (Sample sample : samples) {
			double dx = (sample.realTime - first.realTime) / 1000.0 - x;
			both += dx * (sample.worldTime - first.worldTime - y);
			square += dx * dx;
		}

		return square < 1e-6 ? 0 : both / square;
	}

	private static int received() {
		synchronized (TRACKS) {
			return ARRIVALS.size();
		}
	}

	/** Die Antwort auf /tps. */
	static List<String> report(double now, double minute, int ping, long run, long calendar) {
		List<String> lines = new ArrayList<>();

		if (now < 0) {
			lines.add("§b[Pingu] §7" + Lang.t(received() == 0 ? "Der Server schickt keine Uhrzeit, darum gibt es nichts zu messen" : "Noch keine Messung, versuch es in ein paar Sekunden noch mal"));
		} else {
			lines.add("§b[Pingu] §fTPS " + colored(now) + " §7(" + Lang.t("letzte 10 s") + ")  " + colored(minute) + " §7(" + Lang.t("letzte Minute") + ")");
		}

		lines.add("§b[Pingu] §fPing " + (ping < 80 ? "§a" : ping < 180 ? "§e" : "§c") + ping + " ms");
		lines.add("§b[Pingu] §f" + Lang.t("Tag") + " §a" + run + " §7(" + Lang.t("Laufzeit der Welt") + ")  §f" + calendar + " §7(" + Lang.t("wie F3") + ")");
		return lines;
	}

	private static String colored(double tps) {
		return (tps >= 18 ? "§a" : tps >= 14 ? "§e" : "§c") + String.format(java.util.Locale.ROOT, "%.1f", tps);
	}
}
