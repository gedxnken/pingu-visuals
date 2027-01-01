package de.gedxnken.styles;

import de.gedxnken.styles.mixin.GameRendererAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.util.Identifier;

/**
 * Bildfilter und Aussehen der Umrandungen. Minecraft liest die Werte aus festen Dateien, darum gibt
 * es für jede Stufe eine eigene unter assets/gedxnkenstyles/post_effect.
 */
public final class PostEffects {
	static final String[] FILTERS = {"Aus", "Klar", "Kräftig", "Warm", "Kühl", "Kino"};
	static final String[] OUTLINES = {"Linie", "Glühen", "Füllung"};
	static final int MAX_THICKNESS = 8;

	/** Sättigung, Vibrance, Kontrast, Gamma, Wärme. */
	record Grade(double saturation, double vibrance, double contrast, double gamma, double warmth) {
		/** Rechnet wie grade.fsh, für die Vorschau. */
		int apply(int argb) {
			double[] color = {(argb >> 16 & 255) / 255.0, (argb >> 8 & 255) / 255.0, (argb & 255) / 255.0};
			double range = Math.max(color[0], Math.max(color[1], color[2])) - Math.min(color[0], Math.min(color[1], color[2]));
			double luma = color[0] * 0.299 + color[1] * 0.587 + color[2] * 0.114;
			double amount = saturation * (1 + vibrance * (1 - range));
			double[] tint = {1 + 0.10 * warmth, 1 + 0.02 * warmth, 1 - 0.10 * warmth};
			int result = argb >>> 24;

			for (int i = 0; i < 3; i++) {
				double value = ((luma + (color[i] - luma) * amount - 0.5) * contrast + 0.5) * tint[i];
				value = Math.max(0, Math.min(1, value));
				result = result << 8 | (int) ((gamma == 1 ? value : Math.pow(value, 1 / gamma)) * 255);
			}

			return result;
		}
	}

	private static final Grade[] GRADES = {new Grade(1, 0, 1, 1, 0), new Grade(1.06, 0.25, 1.06, 1, 0),
			new Grade(1.25, 0.3, 1.12, 1, 0), new Grade(1.05, 0.2, 1.04, 1.02, 0.6), new Grade(1.03, 0.2, 1.06, 1, -0.6),
			new Grade(0.82, 0.1, 1.18, 0.97, 0.15)};

	/** Linienbreite, Stärke des Scheins, Füllung und Reichweite in Pixeln. */
	record Edge(double thickness, double glow, double fill, int reach, double strength, double softness) {
		/** Deckkraft im Abstand zum Rand, wie outline_down.fsh. */
		double alpha(double nearest) {
			double fade = Math.max(0, 1 - nearest / (reach + 1));
			double line = Math.max(0, Math.min(1, (thickness - nearest) / softness + 0.5));
			return nearest < 0.5 ? fill : strength * Math.max(line, glow * fade * fade);
		}
	}

	private PostEffects() {
	}

	static Grade grade(int filter) {
		return GRADES[filter];
	}

	/** Ruhig heißt: durchscheinende Linie mit weichem Rand und kaum Schein. */
	static Edge edge(int style, int thickness, boolean neon) {
		double line = style == 1 ? thickness * 0.5 + 0.5 : thickness;
		double glow = style == 1 ? 0.8 : 0;
		double fill = style == 2 ? 0.3 : 0;
		return neon ? new Edge(line, glow, fill, style == 1 ? thickness * 2 + 5 : thickness + 1, 1, 1)
				: new Edge(line, glow * 0.3, fill * 0.6, thickness + 3, 0.8, 1.8);
	}

	/** Eigene Fassung für den Umrandungs-Effekt des Spiels oder null. */
	public static Identifier outline(Identifier wanted) {
		StyleConfig config = StyleConfig.get();
		return config.enabled && wanted.toString().equals("minecraft:entity_outline")
				? id("outline_" + (config.outlineNeon ? "" : "calm_") + config.outlineStyle + "_" + config.outlineThickness) : null;
	}

	/** Nach Welt und Hand, vor HUD und Menüs. */
	public static void renderFilters() {
		StyleConfig config = StyleConfig.get();

		if (!config.enabled) {
			return;
		}

		if (config.filter > 0) {
			run("filter_" + config.filter);
		}

		if (config.saturation != 100) {
			run("saturation_" + config.saturation);
		}

		if (config.contrast != 100) {
			run("contrast_" + config.contrast);
		}
	}

	private static void run(String name) {
		GedxnkenStyles.draw("Bildfilter", () -> {
			MinecraftClient client = MinecraftClient.getInstance();
			PostEffectProcessor effect = client.getShaderLoader().loadPostEffect(id(name), DefaultFramebufferSet.MAIN_ONLY);

			if (effect != null) {
				effect.render(client.getFramebuffer(), ((GameRendererAccessor) client.gameRenderer).gedxnken$pool());
			}
		});
	}

	private static Identifier id(String name) {
		return Identifier.of("gedxnkenstyles", name);
	}
}
