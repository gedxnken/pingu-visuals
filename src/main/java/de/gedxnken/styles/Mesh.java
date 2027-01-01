package de.gedxnken.styles;

/** Nimmt farbige Eckpunkte entgegen, je vier ergeben eine Fläche. Ziel ist das Spiel oder die Vorschau im Menü. */
@FunctionalInterface
interface Mesh {
	void add(float x, float y, float z, int argb);

	/** Eckpunkt mit Stelle im Bild (0..1); ohne Bild zählt nur die Farbe. */
	default void add(float x, float y, float z, int argb, float u, float v) {
		add(x, y, z, argb);
	}

	/** Dasselbe Ziel, aber alles um den Punkt herum vergrößert oder verkleinert. */
	default Mesh scaled(double x, double y, double z, double scale) {
		return scale == 1 ? this : (px, py, pz, argb) -> add((float) (x + (px - x) * scale), (float) (y + (py - y) * scale),
				(float) (z + (pz - z) * scale), argb);
	}
}
