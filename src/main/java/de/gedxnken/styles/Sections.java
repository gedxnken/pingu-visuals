package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;

/** Ordnet die Module für die Übersicht nach dem, was man sucht, mit Zwischenüberschriften. */
final class Sections {
	record Group(String title, List<MenuEntry> entries) {
	}

	record Section(String name, String icon, String help, List<Group> groups) {
		int count() {
			return groups.stream().mapToInt(group -> group.entries.size()).sum();
		}
	}

	private record Plan(String name, String icon, String help, String[][] groups) {
	}

	private static final List<Plan> PLANS = List.of(
			new Plan("Kampf", "sword", "Fadenkreuz, Treffer, Totems, Hitboxen", new String[][] {
					{"Zielen und treffen", "Eigenes Fadenkreuz", "Ziel einfärben", "Treffer-Farbe", "Treffer-Funken"},
					{"Waffen und Werkzeug", "Butterfly-Schwerter", "Toolguard", "Drop Tweaks"},
					{"Totems", "Totem-Geist", "Totem-Partikel", "Totem hochhalten"},
					{"Hitboxen", "Hitbox Spieler", "Hitbox Crystals", "Hitbox Mobs", "Hitbox Items", "Hitbox Sonstige"}}),
			new Plan("Spieler", "user", "Name, Flügel, Aura, Effekte beim Laufen", new String[][] {
					{"Namen", "Animierter Name", "Kopf neben dem Namen", "Whois"},
					{"Am Körper", "Umrandung", "Aura", "Halo", "Flügel", "Elytra-Flügel", "Backbling", "Minis", "Verwandlung", "Cosmetics online"},
					{"Beim Bewegen", "Laufspur", "Orbs", "Sprungkreise", "Block-Welle", "Landewelle"}}),
			new Plan("Himmel und Welt", "moon", "Himmel, Blöcke, Items am Boden, Regen", new String[][] {
					{"Himmel", "Eigener Himmel", "Polarlichter", "Sternschnuppen", "Ringplanet"},
					{"Blöcke und Items", "Block-Leuchten", "Item-Umrandung"},
					{"Stimmung", "Boden-Spiegelung", "Boden-Gitter", "Linien-Formen", "Leuchtregen"}}),
			new Plan("Bild und Texturen", "image", "Texture Styles, Schrift, Filter, FPS", new String[][] {
					{"Texturen und Sounds", "Texture Styles", "Sound Styles"},
					{"Bild", "Bildfilter", "Schrift", "Stretched Res", "FPS-Boost"},
					{"Störendes weg", "Kleines Feuer", "Kein Wackeln", "Keine Vignette", "Kein FWM-Zähler"}}),
			new Plan("Anzeigen", "monitor", "FPS, Ping, Rüstung, Koordinaten", new String[][] {
					{"Anordnen", "HUD verschieben", "Market-Design"},
					{"Im Kampf", "Rüstung", "Totems", "Combo", "Gegner", "Tasten und CPS"},
					{"Spiel und Server", "FPS", "Ping", "TPS", "Lag-Warnung", "Tag", "Uhrzeit"},
					{"Position und F3", "Koordinaten", "Coords-Shuffler", "F3-Nachfrage"}}),
			new Plan("Chat und Namen", "chat", "Rename, Sign, Farbcodes, MSG-Verlauf", new String[][] {
					{"Farbige Texte", "Rename und Sign"},
					{"Chat", "MSG-Verlauf", "Chat-Uhrzeit"}}),
			new Plan("Musik", "music", "Spotify, Lyrics, Sounds leiser", new String[][] {
					{"Spotify", "Spotify-Anzeige", "Sky Lyrics", "Musik-Tasten", "Musik im Esc-Menü"},
					{"Minecraft-Sounds", "Sound Muffler"}}),
			new Plan("Tasten", "keyboard", "Alle Tasten der Mod", new String[][] {
					{"Mod", "Menü", "Alles an/aus"},
					{"Im Spiel", "Zoom", "Chunks neu laden", "Item sperren", "Messer-Animation", "Stretched Res an/aus"},
					{"Musik", "Nächster Song", "Song zurück", "Pause"}}),
			new Plan("Menüs", "palette", "Design, Esc-Menü, Sprache", new String[][] {
					{"Diese Mod", "Aussehen", "Sprache"},
					{"Esc-Menü und Einstellungen", "Mein Spieler im Esc-Menü", "Server-List-Knopf", "Verlassen oben rechts", "Minecraft-Einstellungen"}}));

	private Sections() {
	}

	/** Die geheimen Module sind nie dabei. Was in keinem Plan steht, landet hinten unter "Weiteres". */
	static List<Section> of(List<MenuEntry> entries) {
		List<MenuEntry> left = new ArrayList<>(entries.stream().filter(entry -> !entry.category().equals(MenuEntry.SECRET)).toList());
		List<Section> sections = new ArrayList<>();

		for (Plan plan : PLANS) {
			List<Group> groups = new ArrayList<>();

			for (String[] names : plan.groups) {
				List<MenuEntry> own = new ArrayList<>();

				for (int i = 1; i < names.length; i++) {
					String name = names[i];
					left.stream().filter(entry -> entry.name().equals(name)).findFirst().ifPresent(entry -> {
						own.add(entry);
						left.remove(entry);
					});
				}

				if (!own.isEmpty()) {
					groups.add(new Group(names[0], own));
				}
			}

			sections.add(new Section(plan.name, plan.icon, plan.help, groups));
		}

		if (!left.isEmpty()) {
			sections.add(new Section("Weiteres", "grid", "", List.of(new Group("Weiteres", left))));
		}

		return sections;
	}
}
