package de.gedxnken.styles;

import org.joml.Matrix4f;

/** Stretched Res: Die Welt sieht aus wie in einem schmaleren Format, auf den ganzen Bildschirm gezogen. Menü und HUD bleiben scharf. */
public final class Stretch {
	static final String[] FORMATS = {"4:3", "5:4", "16:10", "1:1", "Eigenes"};
	private static final double[] RATIOS = {4 / 3.0, 5 / 4.0, 16 / 10.0, 1};

	private Stretch() {
	}

	/** Um wie viel die Welt breiter wird; 1 heißt gar nicht. */
	public static float factor(int width, int height) {
		StyleConfig config = StyleConfig.get();

		if (!config.enabled || !config.stretch || width <= 0 || height <= 0) {
			return 1;
		}

		if (config.stretchFormat >= RATIOS.length) {
			return config.stretchOwn / 100f;
		}

		// Auf einem Bildschirm, der schon so schmal ist, gibt es nichts zu strecken.
		return (float) Math.max(1, (double) width / height / RATIOS[config.stretchFormat]);
	}

	/** Setzt die Breite fest statt sie zu vervielfachen: doppelt aufgerufen oder von einer anderen Mod schon gestreckt, das Ergebnis bleibt gleich. */
	public static void apply(Matrix4f projection, int width, int height) {
		float factor = factor(width, height);

		if (factor != 1 && projection != null) {
			projection.m00(projection.m11() * height / width * factor);
		}
	}
}
