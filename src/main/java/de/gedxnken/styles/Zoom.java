package de.gedxnken.styles;

/** Weicher Zoom, solange die Taste gehalten wird. */
public final class Zoom {
	private static double amount;
	private static long lastFrame = System.nanoTime();

	private Zoom() {
	}

	/** Passt das Sichtfeld an. Läuft einmal oder mehrmals pro Bild und richtet sich nur nach der Zeit. */
	public static float apply(float fov) {
		boolean held = GedxnkenStyles.zoomKey != null && GedxnkenStyles.zoomKey.isPressed();
		long now = System.nanoTime();
		double seconds = Math.min(0.1, (now - lastFrame) / 1e9);
		lastFrame = now;
		amount += ((held ? 1 : 0) - amount) * (1 - Math.exp(-seconds * 14));

		if (amount < 0.002) {
			amount = 0;
			return fov;
		}

		double factor = 1 + (StyleConfig.get().zoomFactor - 1) * amount;
		return (float) (fov / factor);
	}
}
