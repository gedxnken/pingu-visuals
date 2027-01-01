package de.gedxnken.styles;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Übersetzt die Texte der Mod. Im Code stehen sie auf Deutsch, die englischen liegen in english.txt. */
final class Lang {
	static final String[] NAMES = {"Deutsch", "English"};
	private static final Map<String, String> ENGLISH = read();

	/** Diese Namen kennt jeder auf Englisch, darum heißen sie auch im deutschen Menü so. */
	private static final Set<String> USUAL = Set.of("Kleines Feuer", "Kein Wackeln", "Keine Vignette", "Treffer-Farbe", "Treffer-Funken", "Eigenes Fadenkreuz", "Totem-Partikel", "Sprungkreise", "Block-Leuchten", "Landewelle");

	private Lang() {
	}

	private static Map<String, String> read() {
		Map<String, String> map = new HashMap<>();

		try (InputStream in = Lang.class.getResourceAsStream("/assets/gedxnkenstyles/english.txt")) {
			if (in == null) {
				throw new IOException("english.txt fehlt");
			}

			BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			String line;

			while ((line = reader.readLine()) != null) {
				int split = line.indexOf('=');

				if (split > 0) {
					map.put(line.substring(0, split), line.substring(split + 1));
				}
			}
		} catch (IOException e) {
			GedxnkenStyles.LOGGER.warn("Übersetzung nicht geladen", e);
		}

		return map;
	}

	static boolean english() {
		return StyleConfig.get().language == 1;
	}

	/** Text in der gewählten Sprache. Was nicht in der Liste steht, bleibt wie es ist. */
	static String t(String german) {
		return english() || USUAL.contains(german) ? ENGLISH.getOrDefault(german, german) : german;
	}

	/** Immer Englisch, damit die Suche in beiden Sprachen trifft. */
	static String englishFor(String german) {
		return ENGLISH.getOrDefault(german, german);
	}
}
