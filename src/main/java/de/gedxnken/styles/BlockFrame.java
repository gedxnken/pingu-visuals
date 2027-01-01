package de.gedxnken.styles;

/** Der Rahmen um den angeschauten Block. Er springt nicht, sondern gleitet zum nächsten Block. */
final class BlockFrame {
	private static final double FADE_SECONDS = 0.12;
	/** Weiter weg wirkt das Gleiten wie ein Fehler, zum Beispiel nach einem Teleport. */
	private static final double MAX_GLIDE = 12;

	/** minX, minY, minZ, maxX, maxY, maxZ in Weltkoordinaten. */
	private double[] shown;
	private double alpha;
	private long last;

	/** target ist null, wenn man keinen Block anschaut. Gibt false zurück, wenn nichts zu zeichnen ist. */
	boolean update(double[] target, long now, int glideMs) {
		double seconds = Math.max(0, Math.min(0.1, (now - last) / 1000.0));
		last = now;
		double step = seconds / FADE_SECONDS;
		alpha = Math.max(0, Math.min(1, alpha + (target == null ? -step : step)));

		if (target == null) {
			return shown != null && alpha > 0;
		} else if (shown == null || alpha <= step || glideMs == 0
				|| Math.abs(target[0] - shown[0]) + Math.abs(target[1] - shown[1]) + Math.abs(target[2] - shown[2]) > MAX_GLIDE) {
			shown = target.clone();
			return true;
		}

		// Nach glideMs sind etwa 95 Prozent des Wegs geschafft.
		double part = 1 - Math.exp(-3000 * seconds / glideMs);

		for (int i = 0; i < 6; i++) {
			shown[i] += (target[i] - shown[i]) * part;
		}

		return true;
	}

	double alpha() {
		return alpha;
	}

	double get(int index) {
		return shown[index];
	}

	void clear() {
		shown = null;
		alpha = 0;
	}
}
