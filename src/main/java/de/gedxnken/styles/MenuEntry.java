package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Util;

/** Ein Modul im Menü: Beschreibung, Suchwörter, das Bedienelement und seine Einstellungen. */
record MenuEntry(String category, String name, String description, String keywords, Control control, List<MenuEntry> settings) {
	static final List<String> CATEGORIES = List.of("Alle", "Packs", "Bild", "Himmel", "Welt", "Spieler", "Kampf", "HUD", "Musik",
			"Tasten", "Menü");
	/** Was eine Zusatzversion der Mod noch ins Menü hängt. */
	static final List<Consumer<List<MenuEntry>>> EXTRAS = new ArrayList<>();
	/** Taucht in keiner Liste und keiner Suche auf, erst der Code zeigt die Kategorie. */
	static final String SECRET = "Tactical";

	MenuEntry(String category, String name, String description, String keywords, Control control) {
		this(category, name, description, keywords, control, List.of());
	}

	/** Name in der gewählten Sprache; name selbst bleibt als Kennung immer deutsch. */
	String title() {
		return Lang.t(name);
	}

	String help() {
		return Lang.t(description);
	}

	sealed interface Control {
	}

	record Toggle(BooleanSupplier value, Consumer<Boolean> change) implements Control {
	}

	record Slider(IntSupplier value, IntConsumer change, int min, int max, int step, String unit, int standard) implements Control {
	}

	record Action(Supplier<String> label, Runnable run) implements Control {
	}

	record Choice(String[] names, IntSupplier value, IntConsumer change) implements Control {
	}

	/** Führt nur zur eigenen Seite. */
	record Page(Supplier<String> label) implements Control {
	}

	record Key(KeyBinding binding) implements Control {
	}

	String icon() {
		return switch (name) {
			case "Texture Styles" -> "image";
			case "Sound Styles", "Spotify-Anzeige" -> "music";
			case "Bildfilter" -> "sun";
			case "Kleines Feuer", "Aura" -> "flame";
			case "Kein Wackeln" -> "sword";
			case "Kein FWM-Zähler" -> "chest";
			case "Market-Design" -> "palette";
			case "Keine Vignette", "Block-Leuchten" -> "frame";
			case "Eigener Himmel" -> "moon";
			case "Polarlichter" -> "aurora";
			case "Sternschnuppen" -> "star";
			case "Ringplanet" -> "planet";
			case "Boden-Spiegelung" -> "drop";
			case "Linien-Formen" -> "cube";
			case "Boden-Gitter" -> "hash";
			case "Leuchtregen" -> "rain";
			case "Item-Umrandung" -> "bag";
			case "Halo" -> "halo";
			case "Verwandlung" -> "mask";
			case "Ziel einfärben" -> "target";
			case "Animierter Name" -> "tag";
			case "Eigenes Fadenkreuz" -> "crosshair";
			case "Treffer-Farbe" -> "sword";
			case "Toolguard" -> "lock";
			case "Totem hochhalten" -> "totempose";
			case "MSG-Verlauf" -> "chat";
			case "Rename und Sign" -> "pen";
			case "Schrift" -> "letter";
			case "FPS-Boost" -> "boost";
			case "Freecam", "Freecam an/aus" -> "camera";
			case "Auto-Schildbruch", "Auto-Schildbruch an/aus" -> "armor";
			case "Durch Pflanzen schlagen", "Durch Pflanzen an/aus" -> "sword";
			case "Hitbox Spieler", "Hitbox Mobs", "Hitbox Crystals", "Hitbox Items", "Hitbox Sonstige" -> "hitbox";
			case "Stretched Res", "Stretched Res an/aus" -> "stretch";
			case "Sound Muffler" -> "mute";
			case "Lag-Warnung" -> "warning";
			case "Wichtige Items" -> "star";
			case "Platz machen" -> "bag";
			case "Totem-Geist" -> "ghost";
			case "Totem-Partikel" -> "burst";
			case "Backbling" -> "backpack";
			case "Minis" -> "user";
			case "Cosmetics online" -> "globe";
			case "Flügel" -> "wing";
			case "Elytra-Flügel" -> "wings";
			case "Laufspur" -> "trail";
			case "Orbs" -> "orbs";
			case "Sprungkreise" -> "jump";
			case "Block-Welle" -> "voxels";
			case "Landewelle" -> "land";
			case "Umrandung" -> "outline";
			case "Whois", "Zoom" -> "search";
			case "Treffer-Funken", "Combo" -> "spark";
			case "Butterfly-Schwerter", "Messer-Animation" -> "knife";
			case "Auto-Invsee", "/invsee" -> "chest";
			case "Drop Tweaks", "Item sperren" -> "lock";
			case "Kopf neben dem Namen", "Mein Spieler im Esc-Menü" -> "user";
			case "Musik im Esc-Menü" -> "music";
			case "HUD verschieben" -> "move";
			case "FPS" -> "monitor";
			case "Ping" -> "signal";
			case "TPS" -> "gauge";
			case "Chat-Uhrzeit" -> "clock";
			case "Uhrzeit" -> "clock";
			case "Tag" -> "sun";
			case "Koordinaten" -> "pin";
			case "Coords-Shuffler" -> "swap";
			case "F3-Nachfrage" -> "monitor";
			case "Tasten und CPS" -> "keyboard";
			case "Rüstung" -> "armor";
			case "Totems" -> "totem";
			case "Gegner" -> "sword";
			case "Sky Lyrics" -> "layers";
			case "Musik-Tasten" -> "keyboard";
			case "Nächster Song" -> "next";
			case "Song zurück" -> "previous";
			case "Pause" -> "pause";
			case "Menü" -> "menu";
			case "Chunks neu laden", "Chunks dauernd neu laden", "Chunks dauernd an/aus" -> "cube";
			case "Minecraft-Einstellungen" -> "menu";
			case "Alles an/aus" -> "power";
			case "Aussehen" -> "palette";
			case "Sprache" -> "globe";
			case "Server-List-Knopf" -> "signal";
			case "Verlassen oben rechts" -> "leave";
			default -> "sliders";
		};
	}

	/** Name des Moduls für Vorschau und Farbe oder null, wenn es nichts zu zeigen gibt. */
	String module() {
		return switch (name) {
			case "Bildfilter" -> "filter";
			case "Kleines Feuer" -> "fire";
			case "Eigener Himmel" -> "sky";
			case "Sky Lyrics" -> "lyrics";
			case "Polarlichter" -> "aurora";
			case "Sternschnuppen" -> "shootingStars";
			case "Ringplanet" -> "planet";
			case "Boden-Spiegelung" -> "reflections";
			case "Linien-Formen" -> "nebula";
			case "Boden-Gitter" -> "grid";
			case "Leuchtregen" -> "rain";
			case "Block-Leuchten" -> "blockGlow";
			case "Item-Umrandung" -> "itemOutline";
			case "Aura" -> "aura";
			case "Halo" -> "halo";
			case "Backbling" -> "backbling";
			case "Minis" -> Minis.MODULE;
			case "Flügel" -> Wings.PLAIN;
			case "Elytra-Flügel" -> Wings.SPECIAL;
			case "Laufspur" -> "trail";
			case "Orbs" -> "orbs";
			case "Sprungkreise" -> "jumpRings";
			case "Block-Welle" -> "jumpBlocks";
			case "Landewelle" -> "landingWave";
			case "Umrandung" -> "outline";
			case "Treffer-Funken" -> "hitSparks";
			case "Verwandlung" -> Morphs.MODULE;
			case "Ziel einfärben" -> Aim.MODULE;
			case "Animierter Name" -> Names.MODULE;
			case "Eigenes Fadenkreuz" -> Crosshair.MODULE;
			case "Treffer-Farbe" -> HitColor.MODULE;
			case "Schrift" -> CleanFont.MODULE;
			case "Hitbox Spieler" -> Hitboxes.PLAYERS.key();
			case "Hitbox Mobs" -> Hitboxes.MOBS.key();
			case "Hitbox Crystals" -> Hitboxes.CRYSTALS.key();
			case "Hitbox Items" -> Hitboxes.ITEMS.key();
			case "Hitbox Sonstige" -> Hitboxes.OTHERS.key();
			case "Lag-Warnung" -> "hud/lag";
			case "Wichtige Items" -> ElytraFirst.MODULE;
			case "Totem-Geist" -> TotemPop.GHOST;
			case "Totem-Partikel" -> TotemPop.PARTICLES;
			case "Butterfly-Schwerter" -> "butterfly";
			case "FPS" -> "hud/fps";
			case "Ping" -> "hud/ping";
			case "TPS" -> "hud/tps";
			case "Uhrzeit" -> "hud/clock";
			case "Tag" -> "hud/day";
			case "Tasten und CPS" -> "hud/keys";
			case "Rüstung" -> "hud/armor";
			case "Totems" -> "hud/totems";
			case "Combo" -> "hud/combo";
			case "Gegner" -> "hud/opponent";
			case "Spotify-Anzeige" -> "hud/spotify";
			case "Koordinaten" -> "hud/coords";
			default -> StyleConfig.general(category) != null ? category : null;
		};
	}

	/** Ob es eine eigene Seite mit Vorschau, Farbe oder Einstellungen gibt. */
	boolean hasPage() {
		return module() != null || !settings.isEmpty();
	}

	static String categoryIcon(String category) {
		return switch (category) {
			case "Packs" -> "layers";
			case "Bild" -> "sun";
			case "Himmel" -> "moon";
			case "Welt" -> "cube";
			case "Spieler" -> "user";
			case "Kampf" -> "sword";
			case "HUD" -> "monitor";
			case "Musik" -> "music";
			case "Tasten" -> "keyboard";
			case "Menü" -> "palette";
			case SECRET -> "lock";
			default -> "grid";
		};
	}

	/** Jedes Wort der Suche muss irgendwo vorkommen, auf Deutsch oder Englisch. */
	boolean matches(String search) {
		return Search.hit(this, search) != null;
	}

	static List<MenuEntry> all() {
		StyleConfig c = StyleConfig.get();
		List<MenuEntry> list = new ArrayList<>();

		list.add(new MenuEntry("Packs", "Texture Styles", "Jeder Block und jedes Item aus dem Pack, das du willst",
				"texture pack resource obsidian schwert crystal", new Action(() -> chosen(c, false),
						() -> MinecraftClient.getInstance().setScreen(new PackScreen(false)))));
		list.add(new MenuEntry("Packs", "Sound Styles", "Jeder Sound aus dem Pack, das du willst", "sound pack ton totem xp treffer",
				new Action(() -> chosen(c, true), () -> MinecraftClient.getInstance().setScreen(new PackScreen(true)))));

		list.add(new MenuEntry("Bild", "Bildfilter", "Farben im ganzen Spiel", "shader clean color grading saturation",
				new Page(() -> PostEffects.FILTERS[c.filter]), List.of(
						slider("Sättigung", "Wie kräftig die Farben sind", () -> c.saturation, v -> c.saturation = v, 0, 200, 10, "%", 100),
						slider("Kontrast", "Unterschied zwischen hell und dunkel", () -> c.contrast, v -> c.contrast = v, 80, 140, 5, "%",
								100))));
		toggle(list, "Bild", "FPS-Boost", "VSync aus, Sichtweite 12, Entity-Distanz 100%. Aus stellt alles zurück", "fps leistung performance schneller optimieren lag vsync", () -> c.fpsBoost, FpsBoost::set);
		toggle(list, "Bild", "Schrift", "Andere Schrift im ganzen Spiel, auch in den Menüs von Servern", "font schriftart text clean custom ttf hugosmp pixel glatt", () -> c.cleanFont,
				v -> c.cleanFont = v, tune("font.size", "Größe", "Wie groß die Buchstaben sind", 80, 120),
				new MenuEntry("", "Breite", "Minecraft-Breite, falls in Menüs etwas verrutscht", "", new Choice(CleanFont.WIDTHS, () -> c.fontWidth, v -> c.fontWidth = v)),
				new MenuEntry("", "Schatten", "Der dunkle Schatten hinter dem Text", "", new Choice(CleanFont.SHADOWS, () -> c.fontShadow, v -> c.fontShadow = v)),
				new MenuEntry("", "Eigene Schriften", "Leg hier .ttf- oder .otf-Dateien ab", "datei upload folder", new Action(() -> "Öffnen", () -> Util.getOperatingSystem().open(CleanFont.FOLDER))));
		toggle(list, "Bild", "Stretched Res", "Zieht die Welt in die Breite, Menü und HUD bleiben scharf", "stretched resolution auflösung 4:3 gestreckt breit", () -> c.stretch,
				v -> c.stretch = v,
				new MenuEntry("", "Format", "So sieht die Welt aus, auf deinen Bildschirm gezogen", "", new Choice(Stretch.FORMATS, () -> c.stretchFormat, v -> c.stretchFormat = v)),
				slider("Eigene Streckung", "Gilt nur, wenn das Format auf Eigenes steht", () -> c.stretchOwn, v -> {
					c.stretchOwn = v;
					c.stretchFormat = Stretch.FORMATS.length - 1;
				}, 100, 200, 1, "%", 133));
		toggle(list, "Bild", "Kleines Feuer", "Flammen verdecken weniger, wenn du brennst", "low fire clean brennen", () -> c.lowFire,
				v -> c.lowFire = v, tune("fire.size", "Absenkung", "Wie weit das Feuer nach unten rutscht", 20, 180));
		toggle(list, "HUD", "Market-Design", "HugoSMP Market sieht aus wie dieses Menü, mit deinen Farben", "hugosmp market hud design glas rtp deals afk alarm skin", () -> c.marketSkin, v -> c.marketSkin = v,
				option("Spiel-Schrift", "Normale Minecraft-Schrift statt der eigenen der Mod", () -> c.marketFont, v -> c.marketFont = v));
		toggle(list, "Bild", "Kein FWM-Zähler", "Versteckt den Knopf und die Liste der FWM-Mod beim /invsee", "fwm zähler counter invsee knopf weg",
				() -> c.hideFwmCounter, v -> c.hideFwmCounter = v);
		toggle(list, "Bild", "Kein Wackeln", "Kamera bleibt ruhig, wenn du Schaden nimmst", "hurt cam shake clean treffer",
				() -> c.noShake, v -> c.noShake = v);
		toggle(list, "Bild", "Keine Vignette", "Schaltet die dunklen Ecken am Bildschirmrand aus", "clean rand schatten",
				() -> c.noVignette, v -> c.noVignette = v);

		toggle(list, "Himmel", "Eigener Himmel", "Ein Bild statt des Minecraft-Himmels", "sky custom datei png jpg", () -> c.sky,
				v -> c.sky = v,
				new MenuEntry("", "Vier Seiten", "Eigene Bilder für Norden, Osten, Süden und Westen", "mehrere bilder himmelsrichtung norden süden osten westen sides multiple", new Action(() -> SkySides.active() ? "An" : "Öffnen", () -> SidesScreen.open())),
				new MenuEntry("", "Motiv freistellen", "Schneidet den Hintergrund weg, dahinter kommen zum Beispiel Sterne", "ausschneiden hintergrund entfernen cutout motiv maske sternenhimmel", new Action(() -> "Öffnen", CutScreen::open)),
				option("Nur das Motiv", "Zeigt das ausgeschnittene Motiv statt des ganzen Bildes", () -> c.skyCut, v -> c.skyCut = v),
				tune("sky.strength", "Helligkeit", "Wie hell das Bild ist", 20, 100),
				new MenuEntry("", "Form", "Wand für normale Bilder, rundum für 360°-Bilder", "panorama kugel spitze verzerrt wand", new Choice(SkyWall.SHAPES, () -> c.skyShape, v -> c.skyShape = v)),
				tune("sky.height", "Höhe", "Schiebt das Bild an der Wand hoch oder runter", 50, 150),
				new MenuEntry("", "Ganz oben", "Was über dem Bild ist, wenn es wie eine Wand steht", "sterne decke zenit oben", new Choice(SkyWall.TOPS, () -> c.skyTop, v -> c.skyTop = v)),
				new MenuEntry("", "Bilder-Ordner", "Hier legst du eigene Bilder ab", "datei upload folder",
						new Action(() -> "Öffnen", () -> Util.getOperatingSystem().open(StyleConfig.SKIES))));
		toggle(list, "Himmel", "Polarlichter", "Ziehen langsam über den Himmel", "aurora nordlichter", () -> c.aurora,
				v -> c.aurora = v, slider("Stärke", "Wie hell sie sind", () -> c.auroraStrength, v -> c.auroraStrength = v, 20, 200, 10,
						"%", 100), speed("aurora"));
		toggle(list, "Himmel", "Sternschnuppen", "Alle paar Sekunden eine", "shooting stars meteor", () -> c.shootingStars,
				v -> c.shootingStars = v, strength("shootingStars"));
		toggle(list, "Himmel", "Ringplanet", "Steht groß am Himmel", "planet saturn space", () -> c.planet, v -> c.planet = v,
				size("planet"), tune("planet.strength", "Schein", "Wie stark der Planet leuchtet", 0, 200));

		toggle(list, "Welt", "Block-Leuchten", "Rahmen um den Block, den du anschaust", "outline selection rahmen glide", () -> c.blockGlow,
				v -> c.blockGlow = v,
				slider("Gleiten", "Zeit bis zum nächsten Block, 0 springt sofort", () -> c.blockGlide, v -> c.blockGlide = v, 0, 1000, 50,
						" ms", 200),
				slider("Dicke", "Breite der Linien", () -> c.blockGlowThickness, v -> c.blockGlowThickness = v, 1, 6, 1, "", 2),
				slider("Füllung", "Färbt die Flächen des Blocks", () -> c.blockGlowFill, v -> c.blockGlowFill = v, 0, 60, 5, "%", 0),
				slider("Durch Blöcke", "Wie stark verdeckte Kanten durchscheinen", () -> c.blockGlowThrough,
						v -> c.blockGlowThrough = v, 0, 100, 10, "%", 60),
				option("Neon", "Kräftig leuchtende Kanten. Aus ist ruhig und weich", () -> c.blockNeon, v -> c.blockNeon = v),
				strength("blockGlow"), option("Pulsieren", "Der Rahmen wird langsam heller und dunkler", () -> c.blockPulse,
						v -> c.blockPulse = v));
		toggle(list, "Welt", "Item-Umrandung", "Rand um Items am Boden, auch durch Blöcke", "drops loot outline glow boden",
				() -> c.itemOutline, v -> c.itemOutline = v, outlineNeon(c), outlineStyle(c), outlineThickness(c));
		toggle(list, "Welt", "Boden-Spiegelung", "Boden und Wasser spiegeln den Himmel", "shader reflection wasser nass",
				() -> c.reflections, v -> c.reflections = v, slider("Stärke", "Wie nass der Boden wirkt", () -> c.reflectionStrength,
						v -> c.reflectionStrength = v, 10, 100, 5, "%", 80));
		toggle(list, "Welt", "Linien-Formen", "Umrisse von Würfeln, Sternen und mehr in der Luft", "nebula voxel outline himmel particles",
				() -> c.nebula, v -> c.nebula = v, size("nebula"), speed("nebula"), strength("nebula"));
		toggle(list, "Welt", "Boden-Gitter", "Linien auf den Blockkanten, die von dir weglaufen", "grid retro synthwave neon",
				() -> c.grid, v -> c.grid = v, speed("grid"), strength("grid"),
				option("Unter der Erde", "Auch in Höhlen, Häusern und im Nether", () -> c.gridCaves, v -> c.gridCaves = v));
		toggle(list, "Welt", "Leuchtregen", "Leuchtende Tropfen, die am Boden zerplatzen", "rain wetter neon", () -> c.rain, v -> c.rain = v,
				speed("rain"), strength("rain"), option("Unter der Erde", "Auch in Höhlen, Häusern und im Nether", () -> c.rainCaves, v -> c.rainCaves = v));

		toggle(list, "Spieler", "Umrandung", "Rand um Spieler, die du gerade siehst", "outline glow neon nametag linie dicke",
				() -> c.outline, v -> c.outline = v, outlineNeon(c), outlineThickness(c), option("Auch bei mir", "Rand um dich selbst mit F5",
						() -> c.outlineSelf, v -> c.outlineSelf = v));
		toggle(list, "Spieler", "Animierter Name", "Dein Name mit Farbverlauf und Bewegung, nur du siehst es", "name nametag animated tab chat gradient regenbogen welle glitch bunt", () -> c.name,
				v -> c.name = v, new MenuEntry("", "Effekt", "Was die Farben machen", "", new Choice(Names.EFFECTS, () -> c.nameEffect, v -> c.nameEffect = v)),
				new MenuEntry("", "Bewegung", "Wie sich die Buchstaben bewegen", "", new Choice(Names.MOVES, () -> c.nameMove, v -> c.nameMove = v)),
				speed(Names.MODULE), tune(Names.MODULE + ".size", "Höhe", "Wie weit sich die Buchstaben bewegen", 30, 200),
				option("In der Welt", "Namensschild über dem Kopf und Hologramme", () -> c.nameWorld, v -> c.nameWorld = v),
				option("Tabliste und Chat", "Überall auf dem Bildschirm, wo dein Name steht", () -> c.nameGui, v -> c.nameGui = v),
				option("Über mir zeigen", "Dein Namensschild auch bei dir selbst, mit F5", () -> c.nameOwn, v -> c.nameOwn = v),
				option("Titel im Menü", "Der Pingu-Schriftzug hier oben links macht mit", () -> c.nameTitle, v -> c.nameTitle = v));
		toggle(list, "Spieler", "Kopf neben dem Namen", "Der Skin-Kopf steht vor dem Namen", "head skin gesicht avatar nametag chat heads", () -> c.heads, v -> c.heads = v,
				option("Bei mir", "Vor deinem Namensschild, auch mit F5", () -> c.headsOwn, v -> c.headsOwn = v),
				option("Bei anderen", "Vor den Namensschildern der anderen Spieler", () -> c.headsOthers, v -> c.headsOthers = v),
				new MenuEntry("", "Platz", "Wo der Kopf im Namensschild steht", "position premium rang", new Choice(Heads.PLACES, () -> c.headsPlace, v -> c.headsPlace = v)),
				new MenuEntry("", "Mein Kopf", "Von irgendeinem Skin, nur du siehst ihn", "skin ändern personalisieren custom", new Action(() -> Skins.label(c.headSkin), () -> skins("Mein Kopf", () -> c.headSkin, v -> c.headSkin = v))),
				option("Im Chat", "Vor neuen Nachrichten, in denen ein Spieler steht", () -> c.headsChat, v -> c.headsChat = v),
				option("Im Mod-Menü", "Dein Kopf hier oben links", () -> c.headsMenu, v -> c.headsMenu = v));
		toggle(list, "Spieler", "Aura", "Effekt um deinen Spieler, zu sehen mit F5", "flammen blitze wirbel runen frost", () -> c.aura,
				v -> c.aura = v, size("aura"), speed("aura"), strength("aura"));
		toggle(list, "Spieler", "Verwandlung", "Werde zu einer 3D-Figur, zu sehen mit F5", "morph skin 3d meme figur kaktus döner toaster ente frosch capybara pinguin gurke disco avocado",
				() -> c.morph, v -> c.morph = v, tune(Morphs.MODULE + ".size", "Größe", "Wie groß die Figur ist", 40, 200));
		toggle(list, "Spieler", "Halo", "Ring über dem Kopf, zu sehen mit F5", "ring kopf", () -> c.halo, v -> c.halo = v,
				size("halo"), strength("halo"));
		toggle(list, "Spieler", "Backbling", "Modell auf deinem Rücken, zu sehen mit F5", "rucksack katana boombox schwert rücken",
				() -> c.backbling, v -> {
					c.backbling = v;
					c.wings &= !v;
				}, tune("backbling.size", "Größe", "Wie groß das Modell ist", 60, 160));
		toggle(list, "Spieler", "Cosmetics online", "Andere mit Pingu Visuals sehen deine Cosmetics und du ihre", "sync teilen freunde multiplayer cloud server privat privacy datenschutz share friends", () -> c.online, v -> c.online = v,
				option("Meine zeigen", "Lädt UUID und Auswahl hoch, aus löscht beides wieder", () -> c.onlineShare, v -> c.onlineShare = v),
				option("Die von anderen sehen", "Fragt den Server nach Spielern in deiner Nähe", () -> c.onlineOthers, v -> c.onlineOthers = v),
				option("Ihre Verwandlungen", "Aus: Andere behalten Skin und Rüstung", () -> c.onlineMorphs, v -> c.onlineMorphs = v));
		toggle(list, "Spieler", "Minis", "Kleine Figuren an deinen Armen oder auf der Schulter, zu sehen mit F5", "mini me minime figur pet begleiter schulter arm haustier klein", () -> c.minis, v -> c.minis = v,
				new MenuEntry("", "Platz", "Wo sie sitzen", "", new Choice(Minis.PLACES, () -> c.miniPlace, v -> c.miniPlace = v)),
				new MenuEntry("", "Seite", "An welchem Arm", "", new Choice(Minis.SIDES, () -> c.miniSide, v -> c.miniSide = v)),
				new MenuEntry("", "Skin vom Mini-Ich", "Dein eigener oder irgendein anderer", "", new Action(() -> Skins.label(c.miniSkin), () -> skins("Skin vom Mini-Ich", () -> c.miniSkin, v -> c.miniSkin = v))),
				tune(Minis.MODULE + ".size", "Größe", "Wie groß sie sind", 60, 160),
				option("Bewegung", "Sie schaukeln und schauen herum", () -> c.miniMove, v -> c.miniMove = v));
		toggle(list, "Spieler", "Flügel", "Für deinen Rücken, zu sehen mit F5",
				"wings engel drache schmetterling federn angel dragon rücken", () -> c.wings, v -> {
					c.wings = v;
					c.backbling &= !v;
				}, wings(Wings.PLAIN, () -> c.wingTips, v -> c.wingTips = v));
		toggle(list, "Spieler", "Elytra-Flügel", "Ersetzen deine Elytra, solange du sie trägst",
				"wings elytra special phönix fliegen gleiten rakete", () -> c.elytraWings, v -> c.elytraWings = v,
				wings(Wings.SPECIAL, () -> c.elytraTips, v -> c.elytraTips = v));
		toggle(list, "Spieler", "Laufspur", "Leuchtband hinter dir", "trail neon", () -> c.trail, v -> c.trail = v,
				tune("trail.length", "Länge", "Wie lange die Spur stehen bleibt", 30, 300), strength("trail"));
		toggle(list, "Spieler", "Orbs", "Drei Lichter kreisen um dich", "kugeln orbit", () -> c.orbs, v -> c.orbs = v, size("orbs"),
				speed("orbs"), strength("orbs"));
		toggle(list, "Spieler", "Sprungkreise", "Kreise am Boden, wenn du abspringst", "jump circles ringe", () -> c.jumpRings,
				v -> c.jumpRings = v, size("jumpRings"), strength("jumpRings"));
		toggle(list, "Spieler", "Block-Welle", "Beim Springen heben sich die Blöcke im Kreis um dich", "jump blocks boden sprung wave",
				() -> c.jumpBlocks, v -> c.jumpBlocks = v, tune("jumpBlocks.size", "Höhe", "Wie weit die Blöcke herauskommen", 30, 250));
		toggle(list, "Spieler", "Landewelle", "Welle am Boden nach einem tiefen Fall", "landing shockwave fallen", () -> c.landingWave,
				v -> c.landingWave = v, size("landingWave"), strength("landingWave"));

		list.add(new MenuEntry("Spieler", "Whois", "Frühere Namen, Skins und Capes, auch mit /whois im Chat", "suche history uuid laby namemc",
				new Action(() -> "Suchen", () -> MinecraftClient.getInstance().setScreen(new WhoisScreen("")))));

		toggle(list, "Kampf", "Butterfly-Schwerter", "Schwerter als Butterfly, auch mit F5", "cs2 knife messer sword skin fade doppler tiger third person",
				() -> c.butterfly, v -> c.butterfly = v,
				new MenuEntry("", "Design", "Farben von Klinge und Griff", "", new Choice(ButterflyKnife.STYLES, () -> c.butterflyStyle, v -> c.butterflyStyle = v)),
				option("Mit F5", "Auch von außen in deiner Hand", () -> c.butterflyThird, v -> c.butterflyThird = v),
				option("Bei anderen", "Auch die Schwerter der anderen Spieler", () -> c.butterflyOthers, v -> c.butterflyOthers = v),
				tune("butterfly.size", "Größe", "Wie groß das Messer ist", 60, 160));
		toggle(list, "Kampf", "Treffer-Funken", "Funken, wenn dein Ziel Schaden nimmt", "hit particles pvp", () -> c.hitSparks,
				v -> c.hitSparks = v, size("hitSparks"), strength("hitSparks"));

		List<MenuEntry> aim = new ArrayList<>(List.of(
				slider("Stärke", "Wie kräftig die Farbe über dem Wesen liegt", () -> c.aimStrength, v -> c.aimStrength = v, 1, Aim.LEVELS, 1, "/" + Aim.LEVELS, 4),
				slider("Reichweite", "Bis zu welcher Entfernung", () -> c.aimRange, v -> c.aimRange = v, 3, 64, 1, " m", 32)));

		for (Hitboxes.Group group : Hitboxes.GROUPS) {
			String kind = group.name().substring("Hitbox ".length());
			aim.add(option(kind, "Diese Art einfärben, wenn dein Fadenkreuz drauf ist", () -> c.aimGroups.contains(group.key()), on -> {
				if (on) {
					c.aimGroups.add(group.key());
				} else {
					c.aimGroups.remove(group.key());
				}
			}));
			aim.add(new MenuEntry("", "Farbe " + kind, "Eigene Farbe nur für diese Art", "", new Action(() -> "Öffnen",
					() -> MinecraftClient.getInstance().setScreen(new PreviewScreen(MinecraftClient.getInstance().currentScreen, new MenuEntry(Aim.GROUP + group.key(), "Farbe " + kind,
							"Eigene Farbe nur für diese Art", "", new Page(() -> "")))))));
		}

		aim.add(option("Rand", "Dazu eine Linie um das Wesen, so dick wie bei Umrandung", () -> c.aimEdge, v -> c.aimEdge = v));
		toggle(list, "Kampf", "Treffer-Farbe", "Wen du triffst, der leuchtet kurz in deiner Farbe auf, mit Rüstung", "hit color hitfarbe schaden rot damage tint treffer", () -> c.hitColor, v -> c.hitColor = v,
				slider("Stärke", "Wie kräftig die Farbe über dem Wesen liegt", () -> c.hitStrength, v -> c.hitStrength = v, 1, HitColor.LEVELS, 1, "/" + HitColor.LEVELS, 5));
		toggle(list, "Kampf", "Toolguard", "Fast kaputtes Werkzeug schlägt und baut nicht mehr", "tool guard durability haltbarkeit kaputt schutz axt spitzhacke", () -> c.toolGuard, v -> c.toolGuard = v,
				slider("Ab", "So viel Haltbarkeit muss übrig bleiben", () -> c.toolGuardLimit, v -> c.toolGuardLimit = v, 1, 25, 1, " %", 5),
				option("Waffen auch", "Auch Schwert, Speer, Mace und Dreizack. Aus, wenn du im Kampf immer schlagen willst", () -> c.toolGuardWeapons, v -> c.toolGuardWeapons = v));
		toggle(list, "Spieler", "Totem hochhalten", "Wer ein Totem in der Hand hat, streckt den Arm aus", "totem arm not enough animations pose halten hoch", () -> c.totemPose, v -> c.totemPose = v,
				new MenuEntry("", "Haltung", "Wohin der Arm zeigt", "", new Choice(TotemPose.POSES, () -> c.totemPoseStyle, v -> c.totemPoseStyle = v)),
				option("Nur bei mir", "Andere Spieler halten es normal", () -> c.totemPoseSelf, v -> c.totemPoseSelf = v));
		toggle(list, "HUD", "Eigenes Fadenkreuz", "Form, Größe und Farbe wählen oder selbst pixeln", "crosshair cursor kreuz punkt kreis cs valorant malen zeichnen pixel editor", () -> c.crosshair, v -> c.crosshair = v,
				new MenuEntry("", "Selbst pixeln", "Dein eigenes Fadenkreuz malen", "", new Action(() -> "Öffnen", Crosshair::edit)),
				slider("Gemalte Größe", "So viele Bildpunkte ist ein gemalter Pixel groß", () -> c.crosshairScale, v -> c.crosshairScale = v, 1, 8, 1, " px", 2),
				slider("Länge", "Wie groß die Form ist", () -> c.crosshairSize, v -> c.crosshairSize = v, 1, 40, 1, " px", 8),
				slider("Dicke", "Wie dick die Striche sind", () -> c.crosshairThickness, v -> c.crosshairThickness = v, 1, 10, 1, " px", 2),
				slider("Lücke", "Abstand zur Mitte", () -> c.crosshairGap, v -> c.crosshairGap = v, 0, 30, 1, " px", 4),
				option("Dunkler Rand", "Damit man es auch auf Schnee sieht", () -> c.crosshairEdge, v -> c.crosshairEdge = v),
				option("Rot bei Gegnern", "Wird rot, wenn du jemanden treffen kannst", () -> c.crosshairTarget, v -> c.crosshairTarget = v),
				option("Angriffs-Balken", "Zeigt darunter, wann der Schlag wieder voll ist", () -> c.crosshairCooldown, v -> c.crosshairCooldown = v));
		list.add(new MenuEntry("HUD", "MSG-Verlauf", "Deine MSGs auf diesem Server, nach Spielern sortiert", "msg nachrichten privat tell whisper history verlauf chat",
				new Action(() -> "Öffnen", () -> MinecraftClient.getInstance().setScreen(new MsgScreen()))));
		list.add(new MenuEntry("HUD", "Rename und Sign", "Bunte Item-Namen und Signaturen mit Übergängen", "farbcodes color codes farbe hex amboss schild verlauf gradient umbenennen signieren bold fett",
				new Action(() -> "Öffnen", () -> MinecraftClient.getInstance().setScreen(new ColorCodes()))));
		toggle(list, "Kampf", "Ziel einfärben", "Färbt das Wesen, auf dem dein Fadenkreuz ist, komplett ein", "aim target crosshair highlight chams spieler mob tier crystal entity farbe", () -> c.aimTint,
				v -> c.aimTint = v, aim.toArray(MenuEntry[]::new));

		for (Hitboxes.Group group : Hitboxes.GROUPS) {
			Hitboxes.Settings box = Hitboxes.settings(group);
			List<MenuEntry> settings = new ArrayList<>(List.of(
					slider("Dicke", "Breite der Linien", () -> box.line, v -> box.line = v, 1, 8, 1, "", 2),
					slider("Füllung", "Färbt die Flächen, 0 lässt sie leer", () -> box.fill, v -> box.fill = v, 0, 80, 5, "%", group == Hitboxes.PLAYERS ? 15 : 0),
					slider("Reichweite", "Bis zu welcher Entfernung", () -> box.range, v -> box.range = v, 4, 128, 4, " m", 48),
					option("Ziel hervorheben", "Stärker, sobald dein Fadenkreuz drauf ist", () -> box.target, v -> box.target = v)));

			if (group == Hitboxes.PLAYERS || group == Hitboxes.MOBS) {
				settings.add(option("Rot bei Treffer", "Kurz rot, wenn das Wesen Schaden nimmt", () -> box.hurt, v -> box.hurt = v));
				settings.add(option("Augenhöhe", "Weiße Linie auf Höhe der Augen", () -> box.eyes, v -> box.eyes = v));
				settings.add(option("Blickrichtung", "Blaue Linie, wohin das Wesen schaut", () -> box.look, v -> box.look = v));
			}

			if (group == Hitboxes.PLAYERS) {
				settings.add(option("Auch bei mir", "Deine eigene Trefferfläche mit F5", () -> box.self, v -> box.self = v));
			}

			toggle(list, "Kampf", group.name(), group.description(), group.keywords(), () -> box.on, v -> box.on = v, settings.toArray(MenuEntry[]::new));
		}

		MenuEntry self = option("Bei mir", "Auch wenn du selbst poppst, gilt für Geist und Partikel", () -> c.totemSelf, v -> c.totemSelf = v);
		MenuEntry others = option("Bei anderen", "Wenn andere Spieler poppen, gilt für Geist und Partikel", () -> c.totemOthers, v -> c.totemOthers = v);
		String particles = TotemPop.PARTICLES;
		toggle(list, "Kampf", "Totem-Geist", "Bei einem Totem-Pop bleibt eine Figur stehen und verschwindet", "totem pop chams ghost geist figur", () -> c.totemPop,
				v -> c.totemPop = v,
				new MenuEntry("", "Verschwinden", "Wie der Geist am Ende weggeht", "", new Action(() -> TotemPop.ENDINGS[c.totemEnd],
						() -> c.totemEnd = (c.totemEnd + 1) % TotemPop.ENDINGS.length)),
				secondColor("Verlauf zum Kopf hin", () -> c.totemSecond, v -> c.totemSecond = v),
				slider("Dauer", "Wie lange der Geist zu sehen ist", () -> c.totemTime, v -> c.totemTime = v, 500, 6000, 250, " ms", 2000),
				slider("Deckkraft", "Wie kräftig die Fläche ist", () -> c.totemAlpha, v -> c.totemAlpha = v, 5, 100, 5, "%", 45),
				slider("Aufstieg", "Wie weit er nach oben schwebt", () -> c.totemRise, v -> c.totemRise = v, 0, 400, 20, " cm", 60),
				slider("Drehung", "Wie weit er sich dabei dreht", () -> c.totemTurn, v -> c.totemTurn = v, 0, 1080, 45, "°", 0),
				slider("Endgröße", "Unter 100% schrumpft er, darüber wächst er", () -> c.totemGrow, v -> c.totemGrow = v, 20, 250, 10, "%", 100),
				slider("Dicke", "Breite der Linien", () -> c.totemLine, v -> c.totemLine = v, 1, 10, 1, "", 3),
				tune(TotemPop.GHOST + ".glow", "Leuchten", "Weicher Schein an den Kanten", 0, 250), self, others);
		toggle(list, "Kampf", "Totem-Partikel", "Eigene Partikel statt der grün-gelben bei einem Totem-Pop", "totem pop particles teilchen sterne herzen",
				() -> c.totemParticles, v -> c.totemParticles = v,
				secondColor("Die Hälfte der Partikel bekommt diese Farbe", () -> c.totemParticleSecond, v -> c.totemParticleSecond = v),
				option("Druckwelle", "Ein Ring läuft am Boden nach außen", () -> c.totemWave, v -> c.totemWave = v),
				tune(particles + ".count", "Menge", "Wie viele Partikel fliegen", 10, 300),
				tune(particles + ".size", "Größe", "Wie groß sie sind", 30, 300),
				tune(particles + ".speed", "Tempo", "Wie schnell sie wegfliegen", 20, 250),
				tune(particles + ".spread", "Streuung", "Wie weit sie zur Seite fliegen", 0, 250),
				tune(particles + ".life", "Dauer", "Wie lange sie zu sehen sind", 30, 300),
				tune(particles + ".gravity", "Schwerkraft", "Wie schnell sie fallen, 0 lässt sie schweben", 0, 300),
				tune(particles + ".spin", "Drehung", "Wie schnell sie sich drehen", 0, 300),
				tune(particles + ".glow", "Leuchten", "Weicher Schein um jedes Partikel", 0, 250), self, others);
		toggle(list, SECRET, "Auto-Invsee", "/invsee beim Gegner aus der RTP-Queue", "rtpqueue opponent gegner 1v1 duell",
				() -> c.autoInvsee, v -> c.autoInvsee = v, slider("Wartezeit", "Pause nach der Meldung im Chat", () -> c.invseeDelay,
						v -> c.invseeDelay = v, 0, 10, 1, " s", 0),
				option("Fighten oder Abbrechen", "Knöpfe rechts neben dem Invsee, Abbrechen schickt /rtpqueue", () -> c.queueButtons, v -> c.queueButtons = v));
		list.add(new MenuEntry("Kampf", "Drop Tweaks", "Diese Items kannst du nur noch mit der Maus aus dem Inventar droppen",
				"gesperrte items lock inventar sperre auswählen wegwerfen", new Action(() -> c.lockedItems.size() + " " + Lang.t("gesperrt"),
						() -> MinecraftClient.getInstance().setScreen(ItemPicker.locked()))));

		list.add(new MenuEntry("HUD", "HUD verschieben", "Platz und Größe aller Anzeigen mit der Maus ändern", "editor position bewegen",
				new Action(() -> "Öffnen", () -> MinecraftClient.getInstance().setScreen(new HudEditor()))));
		toggle(list, "HUD", "FPS", "Bilder pro Sekunde", "frames bilder", () -> c.hudFps, v -> c.hudFps = v, widget("fps"));
		toggle(list, "HUD", "Ping", "Verzögerung zum Server", "ms latenz verbindung", () -> c.hudPing, v -> c.hudPing = v, widget("ping"));
		toggle(list, "HUD", "TPS", "Wie flüssig der Server läuft, 20 ist voll. Genauer mit /tps", "ticks server lag laggt", () -> c.hudTps,
				v -> c.hudTps = v, widget("tps"));
		toggle(list, "HUD", "Uhrzeit", "Die echte Uhrzeit von deinem PC", "clock time", () -> c.hudClock, v -> c.hudClock = v,
				widget("clock"));
		toggle(list, "HUD", "Tag", "Wie viele Tage die Welt schon läuft", "day counter zähler", () -> c.hudDay, v -> c.hudDay = v,
				more(widget("day"), new MenuEntry("", "Zählt", "Laufzeit ist je Server anders, F3 ist die eingestellte Uhrzeit", "", new Choice(new String[] {"Laufzeit", "Wie F3"}, () -> c.dayCalendar, v -> c.dayCalendar = v))));
		toggle(list, "HUD", "Chat-Uhrzeit", "Maus auf eine Nachricht halten und sehen, wann sie kam", "chat hover zeit timestamp tpa rtpqueue nachricht wann", () -> c.chatTimes, v -> c.chatTimes = v);
		toggle(list, "HUD", "Koordinaten", "Deine Position", "xyz coords position", () -> c.hudCoords, v -> c.hudCoords = v,
				widget("coords"));
		toggle(list, "HUD", "Tasten und CPS", "Gedrückte Tasten und Klicks pro Sekunde", "keystrokes wasd clicks", () -> c.hudKeys,
				v -> c.hudKeys = v, widget("keys"));
		MenuEntry[] back = widget("armor");
		toggle(list, "HUD", "Rüstung", "Zustand deiner Rüstung", "armor haltbarkeit durability balken prozent", () -> c.hudArmor,
				v -> c.hudArmor = v, new MenuEntry("", "Anzeige", "Farbbalken, Prozent oder beides", "", new Choice(Hud.ARMOR_STYLES,
						() -> c.hudArmorStyle, v -> c.hudArmorStyle = v)), new MenuEntry("", "Ausrichtung", "Untereinander oder nebeneinander", "horizontal waagerecht quer",
								new Choice(Hud.ARMOR_LAYOUTS, () -> c.hudArmorLayout, v -> c.hudArmorLayout = v)), back[0], back[1]);
		toggle(list, "HUD", "Totems", "Wie viele du noch dabei hast", "totem counter", () -> c.hudTotems, v -> c.hudTotems = v,
				widget("totems"));
		toggle(list, "HUD", "Combo", "Treffer in Folge, ohne selbst getroffen zu werden", "hits pvp", () -> c.hudCombo,
				v -> c.hudCombo = v, widget("combo"));
		toggle(list, "HUD", "Gegner", "Verschwindet nach einer Minute ohne Treffer", "opponent rtpqueue duell", () -> c.hudOpponent,
				v -> c.hudOpponent = v, widget("opponent"));
		MenuEntry[] lag = widget("lag");
		toggle(list, "HUD", "Lag-Warnung", "Warnt, wenn der Server hängt oder Crystals nicht durchgehen", "lag server tps ping crystal kristall desync", () -> c.lagWarning,
				v -> c.lagWarning = v, option("Crystals prüfen", "Zählt eigene Crystals, die der Server nicht bestätigt", () -> c.lagCrystals, v -> c.lagCrystals = v),
				slider("Ab TPS", "Warnt, wenn der Server darunter fällt", () -> c.lagTps, v -> c.lagTps = v, 5, 19, 1, "", 15),
				slider("Ab Ping", "Warnt, wenn dein Ping darüber steigt", () -> c.lagPing, v -> c.lagPing = v, 50, 1000, 50, " ms", 250), lag[0], lag[1]);
		toggle(list, "HUD", "Coords-Shuffler", "Versteckt deine echten Koordinaten in HUD und F3", "koordinaten stream verstecken fake",
				() -> c.shuffleCoords, v -> c.shuffleCoords = v, new MenuEntry("", "Art",
						"Verschoben sieht echt aus, Shuffle wechselt ständig", "", new Choice(CoordShuffler.NAMES, () -> c.shuffleMode,
								v -> c.shuffleMode = v)));
		toggle(list, "HUD", "F3-Nachfrage", "F3 öffnet sich erst beim zweiten Drücken", "debug frage bestätigen", () -> c.askF3,
				v -> c.askF3 = v);

		list.add(new MenuEntry("Musik", "Sound Muffler", "Eigene Lautstärke für jeden Minecraft-Sound", "sound leiser lautstärke volume mute stumm explosion",
				new Action(() -> c.soundVolumes.isEmpty() ? "" : c.soundVolumes.size() + " " + Lang.t("geändert"),
						() -> MinecraftClient.getInstance().setScreen(new MufflerScreen()))));
		toggle(list, "Musik", "Spotify-Anzeige", "Laufender Song mit Cover und Fortschritt", "song lied cover album", () -> c.hudSpotify,
				v -> c.hudSpotify = v, widget("spotify"));
		toggle(list, "Musik", "Sky Lyrics", "Text des Spotify-Songs am Himmel", "spotify song lied", () -> c.lyrics, v -> c.lyrics = v,
				slider("Versatz", "Plus zeigt den Text früher", () -> c.lyricsOffsetMs, v -> c.lyricsOffsetMs = v, -3000, 3000, 100,
						" ms", 0));
		toggle(list, "Musik", "Musik-Tasten", "Pfeil rechts, links und runter steuern Spotify", "skip pause zurück media", () -> c.musicKeys,
				v -> c.musicKeys = v);

		key(list, "Chunks neu laden", "Wie F3 + A, aber mit einer einzigen Taste", "f3 a reload chunks render unsichtbar", GedxnkenStyles.chunksKey);
		key(list, "Menü", "Oder /" + GedxnkenStyles.COMMAND + " im Chat", "menu öffnen", GedxnkenStyles.menuKey);
		key(list, "Alles an/aus", "Schaltet die ganze Optik um", "power", GedxnkenStyles.powerKey);
		key(list, "Nächster Song", "Spotify weiter", "musik skip", GedxnkenStyles.nextKey);
		key(list, "Song zurück", "Einmal startet den Song neu, zweimal geht zum vorigen", "musik previous", GedxnkenStyles.previousKey);
		key(list, "Pause", "Spotify anhalten und weiterspielen", "musik play", GedxnkenStyles.pauseKey);
		list.add(new MenuEntry("Tasten", "Zoom", "Halten zum Heranzoomen", "fernglas taste keybind key hotkey",
				new Key(GedxnkenStyles.zoomKey), List.of(slider("Stärke", "Wie nah der Zoom herangeht", () -> c.zoomFactor,
						v -> c.zoomFactor = v, 2, 10, 1, "x", 4))));
		list.add(new MenuEntry(SECRET, "/invsee", "Inventar des angeschauten Spielers", "", new Key(GedxnkenStyles.invseeKey)));
		List<MenuEntry> wanted = new ArrayList<>();

		for (ElytraFirst.Kind kind : ElytraFirst.KINDS) {
			wanted.add(option(kind.name(), kind.description(), kind::on, kind::set));
		}

		wanted.add(new MenuEntry("", "Alle Items", "Such dir jedes andere Item aus", "auswählen liste", new Action(() -> c.wantedItems.size() + " " + Lang.t("gewählt"),
				() -> MinecraftClient.getInstance().setScreen(ItemPicker.wanted(MinecraftClient.getInstance().currentScreen)))));
		wanted.add(new MenuEntry("", "Aussehen je Item", "Eigene Farbe und Größe für jedes Item", "einzeln farbe strahl", new Action(() -> "Öffnen",
				() -> MinecraftClient.getInstance().setScreen(new WantedScreen(MinecraftClient.getInstance().currentScreen)))));
		wanted.add(option("Lichtsäule", "Der Strahl, der vom Item nach oben geht", () -> c.wantedBeam, v -> c.wantedBeam = v));
		wanted.add(slider("Höhe der Säule", "Wie weit der Strahl nach oben reicht", () -> c.wantedHeight, v -> c.wantedHeight = v, 1, 30, 1, " m", 4));
		wanted.add(slider("Breite der Säule", "Wie dick der Strahl ist", () -> c.wantedWidth, v -> c.wantedWidth = v, 20, 500, 10, "%", 100));
		wanted.add(option("Kreis am Boden", "Leuchtender Ring unter dem Item", () -> c.wantedRing, v -> c.wantedRing = v));
		wanted.add(option("Rand ums Item", "Farbige Umrandung, auch durch Blöcke", () -> c.wantedOutline, v -> c.wantedOutline = v));
		wanted.add(option("Anzeige mit Pfeil", "Zeigt im HUD Richtung, Entfernung und freien Platz", () -> c.wantedHud, v -> c.wantedHud = v));
		wanted.addAll(List.of(widget("elytra")));
		toggle(list, SECRET, "Wichtige Items", "Markiert Items am Boden, die du haben willst, Elytra zuerst", "pickup filter aufheben boden elytra crystal totem", () -> c.elytraFirst,
				v -> c.elytraFirst = v, wanted.toArray(MenuEntry[]::new));
		list.add(new MenuEntry(SECRET, "Platz machen", "Wirft bei vollem Inventar einen doppelten Stapel weg", "", new Key(GedxnkenStyles.spaceKey)));
		key(list, "Stretched Res an/aus", "Schaltet das gestreckte Bild um", "stretched", GedxnkenStyles.stretchKey);
		key(list, "Item sperren", "Item in der Hand oder unter der Maus", "drop lock", GedxnkenStyles.lockKey);
		key(list, "Messer-Animation", "Butterfly drehen", "cs2 inspect knife", GedxnkenStyles.inspectKey);

		toggle(list, "Menü", "Server-List-Knopf", "Öffnet im Esc-Menü die Serverliste, ohne den Server zu verlassen", "server list button wechseln multiplayer",
				() -> c.serverButton, v -> c.serverButton = v);
		toggle(list, "Menü", "Minecraft-Einstellungen", "Schönere Seiten mit Schaltern, Reglern und Karten", "settings optionen barrierefreiheit accessibility steuerung sound suche design", () -> c.settingsStyle,
				v -> c.settingsStyle = v, option("Suchfeld", "Oben auf jeder Seite, bei der Steuerung auch nach Tasten", () -> c.settingsSearch, v -> c.settingsSearch = v));
		toggle(list, "Menü", "Verlassen oben rechts", "Im Esc-Menü sitzt der Knopf zum Verlassen rechts oben statt unten in der Mitte", "leave disconnect trennen server button escape",
				() -> c.leaveCorner, v -> c.leaveCorner = v,
				option("Banner vom Server", "Das große Bild mit Thanks for playing", () -> c.leaveBanner, v -> c.leaveBanner = v));
		toggle(list, "Menü", "Musik im Esc-Menü", "Cover, Weiter, Zurück, Pause und Lautstärke von Spotify", "spotify song skip lauter leiser volume pause escape", () -> c.pauseMusic, v -> c.pauseMusic = v);
		toggle(list, "Menü", "Mein Spieler im Esc-Menü", "Dein Skin mit Rüstung steht rechts und schaut zur Maus", "skin figur player model escape", () -> c.pauseSkin, v -> c.pauseSkin = v,
				option("Name und Geld", "Stehen über deinem Kopf. Das Geld kommt von der Anzeige des Servers", () -> c.pauseName, v -> c.pauseName = v));
		list.add(new MenuEntry("Menü", "Sprache", "Deutsch oder Englisch", "language english deutsch englisch switch",
				new Action(() -> Lang.NAMES[c.language], () -> c.language = 1 - c.language)));
		list.add(new MenuEntry("Menü", "Aussehen", "Farben, Form und Vorlagen für Menü, HUD und Fenster", "design menü-stil apple glass theme farbe bunt rgb regenbogen rainbow rund eckig hell dunkel muster",
				new Action(() -> c.look == null || c.look.name() == null ? "Eigenes" : c.look.name(), () -> MinecraftClient.getInstance().setScreen(new DesignScreen()))));
		EXTRAS.forEach(extra -> extra.accept(list));
		return list;
	}

	/** Seite eines einzelnen Items, das am Boden markiert wird. */
	static MenuEntry wanted(String id, String name) {
		StyleConfig c = StyleConfig.get();
		return new MenuEntry(ElytraFirst.ITEM + id, name, "Gilt nur für dieses Item, sonst zählt die allgemeine Einstellung", "",
				new Toggle(() -> c.wantedItems.contains(id), on -> {
					if (on) {
						c.wantedItems.add(id);
					} else {
						c.wantedItems.remove(id);
					}
				}), List.of(
						slider("Höhe der Säule", "Wie weit der Strahl nach oben reicht", () -> ElytraFirst.height(id), v -> ElytraFirst.change(id, look -> look.height = v), 1, 30, 1, " m", c.wantedHeight),
						slider("Breite der Säule", "Wie dick der Strahl ist", () -> ElytraFirst.width(id), v -> ElytraFirst.change(id, look -> look.width = v), 20, 500, 10, "%", c.wantedWidth),
						option("Lichtsäule", "Der Strahl, der vom Item nach oben geht", () -> ElytraFirst.beam(id), v -> ElytraFirst.change(id, look -> look.beam = v))));
	}

	private static void skins(String title, Supplier<String> read, Consumer<String> write) {
		MinecraftClient client = MinecraftClient.getInstance();
		client.setScreen(new SkinScreen(client.currentScreen, title, read, write));
	}

	private static MenuEntry outlineStyle(StyleConfig c) {
		return new MenuEntry("", "Stil", "Gilt auch für Spieler", "", new Choice(PostEffects.OUTLINES, () -> c.outlineStyle,
				v -> c.outlineStyle = v));
	}

	private static MenuEntry outlineNeon(StyleConfig c) {
		return option("Neon", "Kräftiger Rand um Spieler und Items. Aus ist ruhig und weich", () -> c.outlineNeon, v -> c.outlineNeon = v);
	}

	private static MenuEntry outlineThickness(StyleConfig c) {
		return slider("Dicke", "Gilt für Spieler und Items", () -> c.outlineThickness, v -> c.outlineThickness = v, 1,
				PostEffects.MAX_THICKNESS, 1, " px", 2);
	}

	private static MenuEntry[] widget(String id) {
		return new MenuEntry[] {tune("hud/" + id + ".size", "Größe", "Geht auch mit dem Mausrad bei HUD verschieben", 50, 200),
				tune("hud/" + id + ".back", "Hintergrund", "Wie dunkel die Fläche dahinter ist, 0% ist unsichtbar", 0, 140)};
	}

	private static MenuEntry[] wings(String module, IntSupplier tips, IntConsumer change) {
		return new MenuEntry[] {new MenuEntry("", "Spitzen", "Zweite Farbe", "", new Action(() -> Wings.TIPS[tips.getAsInt()],
				() -> change.accept((tips.getAsInt() + 1) % Wings.TIPS.length))),
				tune(module + ".size", "Größe", "Wie groß die Flügel sind", 40, 200),
				tune(module + ".spread", "Spannweite", "Wie weit sie aufgehen", 30, 130),
				tune(module + ".aura", "Schein", "Weiches Leuchten hinter den Flügeln", 0, 250),
				tune(module + ".dust", "Teilchen", "Schwebende Federn und Funken", 0, 250),
				tune(module + ".flap", "Schlag", "Wie weit sie schlagen, 0 hält sie still", 0, 250),
				tune(module + ".speed", "Tempo", "Wie schnell sie schlagen", 0, 300)};
	}

	private static MenuEntry secondColor(String description, IntSupplier value, IntConsumer change) {
		return new MenuEntry("", "Zweite Farbe", description, "", new Action(() -> value.getAsInt() == 0 ? "Gleich" : Wings.TIPS[value.getAsInt()],
				() -> change.accept((value.getAsInt() + 1) % Wings.TIPS.length)));
	}

	private static MenuEntry size(String module) {
		return tune(module + ".size", "Größe", "Wie groß der Effekt ist", 40, 250);
	}

	private static MenuEntry speed(String module) {
		return tune(module + ".speed", "Tempo", "Wie schnell sich der Effekt bewegt", 0, 300);
	}

	private static MenuEntry strength(String module) {
		return tune(module + ".strength", "Stärke", "Wie hell der Effekt leuchtet", 10, 200);
	}

	/** Regler in Prozent. Auf 100 verschwindet der Eintrag wieder aus der Datei. */
	static MenuEntry tune(String key, String name, String description, int min, int max) {
		StyleConfig c = StyleConfig.get();
		return slider(name, description, () -> c.tune.getOrDefault(key, 100), v -> {
			if (v == 100) {
				c.tune.remove(key);
			} else {
				c.tune.put(key, v);
			}
		}, min, max, 10, "%", 100);
	}

	static MenuEntry slider(String name, String description, IntSupplier value, IntConsumer change, int min, int max,
			int step, String unit, int standard) {
		return new MenuEntry("", name, description, "", new Slider(value, change, min, max, step, unit, standard));
	}

	private static MenuEntry[] more(MenuEntry[] first, MenuEntry last) {
		MenuEntry[] all = Arrays.copyOf(first, first.length + 1);
		all[first.length] = last;
		return all;
	}

	static MenuEntry option(String name, String description, BooleanSupplier value, Consumer<Boolean> change) {
		return new MenuEntry("", name, description, "", new Toggle(value, change));
	}

	private static String chosen(StyleConfig config, boolean sounds) {
		long count = config.packStyles.keySet().stream().filter(key -> key.startsWith("sound:") == sounds).count();
		return count == 0 ? "" : Long.toString(count);
	}

	private static void toggle(List<MenuEntry> list, String category, String name, String description, String keywords,
			BooleanSupplier value, Consumer<Boolean> change, MenuEntry... settings) {
		list.add(new MenuEntry(category, name, description, keywords, new Toggle(value, change), List.of(settings)));
	}

	private static void key(List<MenuEntry> list, String name, String description, String keywords, KeyBinding binding) {
		list.add(new MenuEntry("Tasten", name, description, keywords + " taste keybind key hotkey", new Key(binding)));
	}
}
