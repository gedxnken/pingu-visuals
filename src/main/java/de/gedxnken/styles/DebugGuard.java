package de.gedxnken.styles;

/** Fragt vor dem F3-Bildschirm nach: Erst der zweite Druck öffnet ihn. */
public final class DebugGuard {
	private static final long WAIT_MS = 3000;
	private static long asked;

	private DebugGuard() {
	}

	/** Schließen geht immer sofort. Kombinationen wie F3 und B laufen gar nicht hier durch. */
	public static boolean allow(boolean open) {
		StyleConfig config = StyleConfig.get();

		if (open || !config.enabled || !config.askF3 || asking()) {
			asked = 0;
			return true;
		}

		asked = System.currentTimeMillis();
		return false;
	}

	static boolean asking() {
		return System.currentTimeMillis() - asked < WAIT_MS;
	}

	/** Anteil der Bedenkzeit, der noch übrig ist. */
	static double left() {
		return Math.max(0, 1 - (System.currentTimeMillis() - asked) / (double) WAIT_MS);
	}
}
