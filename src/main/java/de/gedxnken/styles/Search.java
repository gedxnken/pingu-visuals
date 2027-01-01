package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Suche im Menü. Sie kennt jeden Text auf Deutsch und Englisch, egal welche Sprache eingestellt ist, verzeiht
 * Tippfehler und stellt das Beste nach oben.
 */
final class Search {
	/** Wörter, die dasselbe meinen. Steht eins davon in der Suche, zählen auch die anderen. */
	private static final String[][] SAME = {
			{"fadenkreuz", "crosshair", "zielkreuz", "cursor"}, {"himmel", "sky"}, {"flugel", "wings", "wing"}, {"schwert", "sword", "messer", "knife", "butterfly"},
			{"farbe", "color", "colour", "farben"}, {"verlauf", "gradient", "ubergang"}, {"name", "nametag", "namensschild"}, {"kopf", "head"}, {"umrandung", "outline", "rand", "glow"},
			{"treffer", "hit", "schlag"}, {"schaden", "damage", "hurt"}, {"rustung", "armor", "armour"}, {"musik", "music", "song", "lied"}, {"leiser", "lautstarke", "volume", "lauter"},
			{"taste", "key", "keybind", "hotkey", "keys", "tasten"}, {"uhr", "uhrzeit", "clock", "time", "zeit"}, {"tag", "day"}, {"koordinaten", "coords", "coordinates", "position"},
			{"regen", "rain"}, {"stern", "star", "sterne", "stars"}, {"boden", "ground", "floor"}, {"spiegelung", "reflection", "mirror"}, {"gegner", "enemy", "opponent"},
			{"werkzeug", "tool"}, {"haltbarkeit", "durability"}, {"schrift", "font", "text"}, {"feuer", "fire"}, {"wackeln", "shake"}, {"verlassen", "leave", "disconnect", "quit"},
			{"einstellungen", "settings", "optionen", "options"}, {"sprache", "language"}, {"aussehen", "design", "look", "theme"}, {"schild", "sign", "signatur", "signieren"},
			{"umbenennen", "rename"}, {"rucken", "back"}, {"springen", "jump", "sprung"}, {"spur", "trail"}, {"wegwerfen", "drop", "droppen"}, {"sperren", "lock", "gesperrt", "locked"},
			{"verschieben", "move"}, {"nachricht", "message", "msg", "nachrichten", "messages"}, {"anzeige", "display", "hud"}, {"texturen", "textures", "texture", "textur"}, {"pixeln", "draw", "malen", "paint"},
			{"verwandlung", "morph", "disguise"}, {"trefferflache", "hitbox"}, {"kamera", "camera"}, {"spieler", "player"}, {"geist", "ghost"}, {"partikel", "particles", "funken", "sparks"}};

	/** setting ist der Name der Einstellung, in der der Treffer steckt, oder leer. */
	record Hit(MenuEntry entry, int score, String setting) {
	}

	private Search() {
	}

	static String plain(String text) {
		return text.toLowerCase(Locale.ROOT).replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("ß", "ss")
				.replace("ae", "a").replace("oe", "o").replace("ue", "u");
	}

	static List<Hit> find(List<MenuEntry> entries, String search) {
		List<Hit> hits = new ArrayList<>();

		for (MenuEntry entry : entries) {
			Hit hit = hit(entry, search);

			if (hit != null) {
				hits.add(hit);
			}
		}

		// Ungenaue Treffer nur, wenn es nichts Besseres gibt.
		int best = hits.stream().mapToInt(Hit::score).max().orElse(0);
		hits.removeIf(hit -> hit.score * 6 < best);
		hits.sort(Comparator.comparingInt(Hit::score).reversed());
		return hits;
	}

	/** null, wenn ein Wort der Suche nirgends vorkommt. */
	static Hit hit(MenuEntry entry, String search) {
		String query = plain(search).trim();
		String german = plain(entry.name());
		String english = plain(Lang.englishFor(entry.name()));
		String keywords = plain(entry.keywords() + " " + entry.category() + " " + Lang.englishFor(entry.category()));
		String help = plain(entry.description() + " " + Lang.englishFor(entry.description()));
		int sum = german.equals(query) || english.equals(query) ? 200 : german.startsWith(query) || english.startsWith(query) ? 60 : 0;
		String where = "";

		for (String word : query.split("\\s+")) {
			int best = Math.max(Math.max(score(joined(german), word, 100), score(joined(english), word, 100)), Math.max(score(keywords, word, 50), score(help, word, 24)));
			String setting = "";

			for (MenuEntry other : entry.settings()) {
				String title = plain(other.name() + " " + Lang.englishFor(other.name()) + choices(other));
				int score = Math.max(score(title, word, 44), score(plain(other.description() + " " + Lang.englishFor(other.description())), word, 14));

				if (score > best) {
					best = score;
					setting = other.title();
				}
			}

			if (best == 0) {
				return null;
			}

			sum += best;
			where = setting.isEmpty() ? where : setting;
		}

		return new Hit(entry, sum, where);
	}

	/** Findet "trefferfarbe" auch bei "Treffer-Farbe". */
	private static String joined(String title) {
		return title + " " + title.replaceAll("[^a-z0-9]", "");
	}

	private static String choices(MenuEntry entry) {
		StringBuilder names = new StringBuilder();

		if (entry.control() instanceof MenuEntry.Choice choice) {
			for (String name : choice.names()) {
				names.append(' ').append(name).append(' ').append(Lang.englishFor(name));
			}
		}

		return names.toString();
	}

	/** Anfang eines Wortes zählt voll, mittendrin etwas mehr als die Hälfte, ein anderes Wort dafür oder ein Tippfehler weniger. */
	private static int score(String text, String word, int full) {
		int direct = direct(text, word, full);

		if (direct > 0) {
			return direct;
		}

		if (word.length() > 2) {
			for (String[] group : SAME) {
				boolean meant = false;

				for (String same : group) {
					meant |= same.equals(word) || word.length() > 3 && same.startsWith(word);
				}

				for (int i = 0; meant && i < group.length; i++) {
					direct = Math.max(direct, direct(text, group[i], full * 7 / 10));
				}
			}
		}

		if (direct > 0 || word.length() < 4) {
			return direct;
		}

		int allowed = word.length() < 8 ? 1 : 2;

		for (String other : text.split("[^a-z0-9]+")) {
			if (other.length() >= 4 && (distance(word, other) <= allowed || other.length() > word.length() && distance(word, other.substring(0, word.length())) <= 1)) {
				return full * 4 / 10;
			}
		}

		return 0;
	}

	private static int direct(String text, String word, int full) {
		int at = text.indexOf(word);

		if (at < 0) {
			return 0;
		}

		for (int i = at; i >= 0; i = text.indexOf(word, i + 1)) {
			if (i == 0 || !Character.isLetterOrDigit(text.charAt(i - 1))) {
				return full;
			}
		}

		// Kurze Schnipsel mitten in einem Wort sind meistens Zufall.
		return word.length() < 3 ? 0 : full * 6 / 10;
	}

	/** Wie viele Buchstaben falsch, zu viel, zu wenig oder vertauscht sind. */
	static int distance(String a, String b) {
		if (Math.abs(a.length() - b.length()) > 2) {
			return 9;
		}

		int[][] cost = new int[a.length() + 1][b.length() + 1];

		for (int i = 0; i <= a.length(); i++) {
			for (int k = 0; k <= b.length(); k++) {
				if (i == 0 || k == 0) {
					cost[i][k] = i + k;
					continue;
				}

				int same = a.charAt(i - 1) == b.charAt(k - 1) ? 0 : 1;
				cost[i][k] = Math.min(Math.min(cost[i - 1][k], cost[i][k - 1]) + 1, cost[i - 1][k - 1] + same);

				if (i > 1 && k > 1 && a.charAt(i - 1) == b.charAt(k - 2) && a.charAt(i - 2) == b.charAt(k - 1)) {
					cost[i][k] = Math.min(cost[i][k], cost[i - 2][k - 2] + 1);
				}
			}
		}

		return cost[a.length()][b.length()];
	}
}
