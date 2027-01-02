package de.gedxnken.styles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.TreeSet;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

/** Einstellungen, gespeichert in config/gedxnkenstyles/config.json. */
public final class StyleConfig {
	public static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("gedxnkenstyles");
	public static final Path SKIES = DIR.resolve("skies");
	private static final Path FILE = DIR.resolve("config.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public static final String[] COLOR_NAMES = {"Cyan", "Pink", "Violett", "Grün", "Rot", "Gold", "Weiß", "Regenbogen", "Eigene"};
	static final int[] COLORS = {0x22E6FF, 0xFF3DC8, 0x9A4DFF, 0x3DFF7A, 0xFF3344, 0xFFC23D, 0xF2F4F8};

	static final int RAINBOW = 7;
	static final int CUSTOM = 8;
	/** Steht in colors für ein Modul, das den Regenbogen nutzt. */
	static final int OWN_RAINBOW = -1;

	private static final int VERSION = 5;

	/** 0 in Dateien aus der Zeit, als die Mod noch Neon Sky hieß. */
	private int version;

	/** Hauptschalter für alle Effekte. Die Drop-Sperre und die Tasten laufen weiter. */
	public boolean enabled = true;

	public boolean sky = true;
	public boolean aurora = true;
	public boolean shootingStars = true;
	public boolean planet = false;
	public boolean lyrics = true;

	public boolean reflections = true;
	public boolean nebula = false;
	public boolean grid = false;
	public boolean rain = false;
	/** Beides auch unter der Erde und im Nether. */
	public boolean gridCaves = true;
	public boolean rainCaves = true;
	public boolean blockGlow = false;
	public boolean itemOutline = true;
	/** Linienbreite und wie stark der Rahmen durch andere Blöcke scheint, in Prozent. */
	public int blockGlowThickness = 2;
	/** Schützt Werkzeug mit so wenig Prozent Haltbarkeit. */
	public boolean toolGuard = true;
	public int toolGuardLimit = 5;
	public boolean toolGuardWeapons = true;

	public boolean crosshair = false;
	public int crosshairShape = 0;
	public int crosshairSize = 8;
	public int crosshairScale = 2;
	public int crosshairThickness = 2;
	public int crosshairGap = 4;
	public boolean crosshairEdge = true;
	public boolean crosshairTarget = true;
	public boolean crosshairCooldown = true;

	public boolean hitColor = true;
	public int hitStrength = 5;

	public boolean totemPose = true;
	public int totemPoseStyle = 0;
	public boolean totemPoseSelf = false;

	/** Private Nachrichten merken, zu sehen sind sie nur im eigenen Fenster. */
	public boolean msgHistory = true;

	/** Uhrzeit neben der Chatzeile unter der Maus. */
	public boolean chatTimes = true;
	/** Einstellungsseiten von Minecraft. */
	public boolean settingsStyle = true;
	public boolean settingsSearch = true;
	/** Aus heißt ruhige Linien statt Leuchten, für Block und Umrandung getrennt. */
	public boolean blockNeon = false;
	public boolean outlineNeon = false;
	public int blockGlowThrough = 60;
	public int blockGlowFill = 0;
	/** Millisekunden, bis der Rahmen beim nächsten Block ist; 0 springt. */
	public int blockGlide = 200;
	public boolean blockPulse = true;

	/** 0 Linie, 1 Glühen, 2 Füllung. */
	public int outlineStyle = 0;
	/** Pixel. */
	public int outlineThickness = 2;

	public int filter = 1;
	/** Prozent. */
	public int saturation = 100;
	public int contrast = 100;
	public boolean lowFire = true;
	public boolean noShake = true;
	public boolean noVignette = true;

	public boolean backbling = true;
	public int backblingModel = 0;
	public boolean wings = true;
	public int wingModel = 0;
	/** 0 passend zum Flügel, sonst siehe Wings.TIPS. */
	public int wingTips = 0;
	/** Ersetzen die Elytra, solange sie angezogen ist. */
	public boolean elytraWings = true;
	public int elytraModel = 0;
	public int elytraTips = 0;
	public boolean aura = true;
	public int auraModel = 0;
	public boolean halo = true;
	public boolean trail = false;
	public boolean orbs = false;
	public boolean jumpRings = true;
	public boolean jumpBlocks = true;
	public boolean landingWave = true;
	public boolean outline = true;
	public boolean outlineSelf = true;

	/** Eigene Figur statt des Spielermodells. */
	public boolean stretch = false;
	/** Siehe Stretch.FORMATS; stretchOwn in Prozent gilt nur für das eigene Format. */
	public int stretchFormat = 0;
	public int stretchOwn = 133;

	/** Lautstärke in Prozent je Sound, mit # davor je Gruppe. */
	public TreeMap<String, Integer> soundVolumes = new TreeMap<>();

	public boolean lagWarning = true;
	public boolean lagCrystals = true;
	/** Unter so vielen TPS und über so viel Ping kommt die Warnung. */
	public int lagTps = 15;
	public int lagPing = 250;

	/** Markiert Items am Boden, die man haben will. */
	public boolean elytraFirst = true;
	public TreeSet<String> wantedItems = new TreeSet<>(List.of("minecraft:elytra"));
	public boolean wantedBeam = true;
	public boolean wantedRing = true;
	public boolean wantedOutline = true;
	public boolean wantedHud = true;
	/** Blöcke. */
	public int wantedHeight = 4;
	/** Prozent. */
	public int wantedWidth = 100;
	public TreeMap<String, ElytraFirst.Look> wantedLooks = new TreeMap<>();
	/** Taste zum Platzmachen, steht wie invseeKey nicht in den Steuerungseinstellungen. */
	public String spaceKey;

	/** Der eigene Name mit Farbverlauf und Bewegung. */
	public boolean name = true;
	public int namePalette = 2;
	public int nameEffect = 0;
	public int nameMove = 1;
	public boolean nameWorld = true;
	public boolean nameGui = true;
	public boolean nameOwn = true;
	public boolean nameTitle = true;

	/** Schnelle Spieleinstellungen und was vorher eingestellt war. */
	public boolean fpsBoost = false;
	public TreeMap<String, Double> fpsBefore = new TreeMap<>();

	/** Das Wesen unter dem Fadenkreuz einfärben. */
	public boolean aimTint = true;
	/** Achtel. */
	public int aimStrength = 4;
	public boolean aimEdge = true;
	public int aimRange = 32;
	public TreeSet<String> aimGroups = new TreeSet<>(List.of("hitboxPlayer", "hitboxMob", "hitboxCrystal", "hitboxOther"));

	/** Je Art von Wesen, siehe Hitboxes. */
	public TreeMap<String, Hitboxes.Settings> hitboxes = new TreeMap<>();

	public boolean cleanFont = true;
	/** Name aus CleanFont.FILES oder eine Datei aus dem Ordner fonts. */
	public String fontFile = "inter";
	/** 0 passend zur Schrift, 1 wie bei Minecraft. */
	public int fontWidth = 0;
	public int fontShadow = 1;

	public boolean morph = false;
	public int morphModel = 0;

	public boolean totemPop = true;
	/** Siehe TotemPop.STYLES und TotemPop.ENDINGS. */
	public int totemStyle = 2;
	public int totemEnd = 0;
	public int totemSecond = 0;
	/** Millisekunden, Zentimeter, Grad und Prozent. */
	public int totemTime = 2000;
	public int totemRise = 60;
	public int totemTurn = 0;
	public int totemGrow = 100;
	public int totemAlpha = 45;
	public int totemLine = 3;
	/** Beides gilt für den Geist und die Teilchen. */
	public boolean totemSelf = true;
	public boolean totemOthers = true;
	public boolean totemParticles = true;
	public int totemShape = 1;
	/** Gold, wie bei den Teilchen des Spiels. */
	public int totemParticleSecond = 6;
	public boolean totemWave = true;

	public boolean hitSparks = true;
	public boolean butterfly = true;
	public int butterflyStyle = 0;
	public boolean butterflyThird = true;
	public boolean butterflyOthers = false;
	/** Kopf neben dem Namen. */
	public boolean heads = true;
	public boolean headsOwn = true;
	public boolean headsOthers = true;
	public boolean headsChat = false;
	public boolean headsMenu = true;
	public int headsPlace = 0;
	/** Skin für den eigenen Kopf und für die kleinen Figuren, siehe Skins. */
	public String headSkin = "";
	public String miniSkin = "";
	public ArrayList<String> skinNames = new ArrayList<>();
	public boolean minis = false;
	public int miniModel = 0;
	public int miniPlace = 0;
	public int miniSide = 2;
	public boolean miniMove = true;
	/** Esc-Menü: Musik links, der eigene Spieler rechts. */
	public boolean pauseMusic = true;
	public boolean pauseSkin = true;
	/** /invsee beim Gegner, sobald die RTP-Queue ihn im Chat nennt. */
	public boolean autoInvsee = true;
	/** Knöpfe neben dem Invsee zum Kämpfen oder Abbrechen. */
	public boolean queueButtons = true;
	/** Sekunden. */
	public int invseeDelay = 0;

	public boolean hudFps = true;
	public boolean hudPing = true;
	public boolean hudTps = true;
	public boolean hudCoords = false;
	public boolean hudKeys = true;
	public boolean askF3 = true;
	/** Blendet den Knopf "Zähler" aus, den die FWM-Mod neben jedes /invsee malt. */
	public boolean hideFwmCounter = true;
	/** HugoSMP Market im Design des eigenen Menüs, siehe MarketSkin. */
	public boolean marketSkin = true;
	public boolean marketFont = false;
	/** "Server List" im Esc-Menü. */
	public boolean serverButton = true;
	/** Knopf zum Verlassen rechts oben statt unten in der Mitte. */
	public boolean leaveCorner = true;
	public boolean leaveBanner = false;
	public boolean shuffleCoords = false;
	/** 0 verschoben, 1 ständig wechselnde Ziffern. */
	public int shuffleMode = 0;
	public boolean musicKeys = true;
	public boolean animations = true;
	public boolean hudClock = true;
	public boolean hudDay = true;
	/** 0 Laufzeit der Welt, 1 Kalender wie in F3. */
	public int dayCalendar = 0;
	public boolean hudArmor = true;
	/** 0 senkrecht, 1 waagerecht. */
	public int hudArmorLayout = 0;
	/** 0 Balken, 1 Prozent, 2 beides. */
	public int hudArmorStyle = 2;
	public boolean hudTotems = true;
	public boolean hudCombo = true;
	public boolean hudSpotify = true;
	public boolean hudOpponent = true;
	/** Verschobene Anzeigen: Platz (0..1) im freien Raum, waagerecht und senkrecht. */
	public TreeMap<String, double[]> hudPlaces = new TreeMap<>();
	public int zoomFactor = 4;

	/** 0 Deutsch, 1 Englisch, -1 noch nicht festgelegt. */
	public int language = -1;
	/** Eigene Taste, sie steht absichtlich nicht in den Steuerungseinstellungen des Spiels. */
	public String invseeKey;
	public TreeMap<String, String> extraKeys = new TreeMap<>();
	/** Belegung der normalen Tasten, siehe Keys. */
	public TreeMap<String, String> keys = new TreeMap<>();
	/** 0 dunkel, 1 Glas. */
	/** Nur noch für Einstellungen von früher, heute steht alles in look. */
	public int style = 0;
	Look look;
	/** Module mit Herz, in der Reihenfolge, in der man sie angeklickt hat. */
	public java.util.LinkedHashSet<String> favorites = new java.util.LinkedHashSet<>();
	/** Zuletzt angeklickte Module, das neueste zuerst. */
	public ArrayList<String> recent = new ArrayList<>();
	/** Gemerkte Texte aus dem Rename-Editor. */
	public ArrayList<String> renames = new ArrayList<>();
	/** Farbcodes auch als &x mit genauen Farben, sonst nur &0 bis &f. */
	public boolean exactCodes = true;
	public int skyShape = 0;
	/** Was über der Wand ist, siehe SkyWall.TOPS. */
	public int skyTop = 0;
	/** Freigestellte Bilder nur als Motiv zeigen. */
	public boolean skyCut = true;
	/** Hintergrund hinter dem Motiv, siehe SkyMotif.BACKDROPS. */
	public int skyBack = 0;
	public String skyOther = "";
	public int skyCount = 1;
	/** Blickrichtung zum Motiv wie im Spiel: 0 Süden, 90 Westen. */
	public int skyTurn = 180;
	/** Eigenes Bild je Himmelsrichtung, Reihenfolge wie in SkySides.NAMES. */
	public boolean skySided = false;
	public List<String> skySides = new ArrayList<>();
	/** Freie Seiten bekommen eines der anderen Bilder. */
	public boolean skyFill = true;
	public boolean pauseName = true;
	/** Cosmetics mit anderen teilen, siehe Wardrobe. */
	public boolean online = true;
	public boolean onlineShare = true;
	public boolean onlineOthers = true;
	public boolean onlineMorphs = true;
	/** Was der Server zuletzt bekommen hat und wann. */
	public String sharedLook = "";
	public long sharedAt = 0;
	/** Wohin das Menü gezogen wurde, vom Platz in der Mitte aus. */
	public int menuX = 0;
	public int menuY = 0;
	public int color = 0;
	/** Farbe hinter "Eigene". */
	public int customColor = 0xFF8A3D;
	/** Eigene Farben einzelner Module, sonst gilt color. */
	public TreeMap<String, Integer> colors = new TreeMap<>();
	/** Feineinstellungen in Prozent, zum Beispiel "aura.size". Was fehlt, steht auf 100. */
	public TreeMap<String, Integer> tune = new TreeMap<>();
	/** Prozent. */
	public int auroraStrength = 100;
	/** Prozent. */
	public int reflectionStrength = 80;
	public int lyricsOffsetMs = 0;
	public String skyFile = "nachthimmel.png";
	public TreeSet<String> lockedItems = new TreeSet<>();
	/** Block, Item oder Sound und das Pack, aus dem er kommen soll. */
	public TreeMap<String, String> packStyles = new TreeMap<>();

	private static StyleConfig instance = new StyleConfig();
	private static String module;

	/** Einstellungen eines anderen Spielers, solange seine Cosmetics gezeichnet werden. Gilt nur in dem Thread, der zeichnet. */
	private static volatile StyleConfig worn;
	private static Thread wearing;

	public static StyleConfig get() {
		return worn != null && Thread.currentThread() == wearing ? worn : instance;
	}

	/** Immer die eigenen Einstellungen. */
	static StyleConfig own() {
		return instance;
	}

	/** In run gelten diese Einstellungen statt der eigenen. */
	static void as(StyleConfig config, Runnable run) {
		if (config == get()) {
			run.run();
			return;
		}

		StyleConfig before = worn;
		wearing = Thread.currentThread();
		worn = config == instance ? null : config;

		try {
			run.run();
		} finally {
			worn = before;
		}
	}

	public static void load() {
		try {
			Path old = DIR.resolveSibling("neonsky");

			if (Files.isDirectory(old) && !Files.exists(DIR)) {
				Files.move(old, DIR);
			}

			Files.createDirectories(SKIES);
			Files.createDirectories(CleanFont.FOLDER);

			if (Files.exists(FILE)) {
				StyleConfig loaded = GSON.fromJson(Files.readString(FILE), StyleConfig.class);

				if (loaded != null) {
					instance = loaded.version < 2 ? upgrade(loaded) : loaded;

					if (loaded.version == 2) {
						// Ping steckte vorher mit in der FPS-Anzeige.
						instance.hudPing = loaded.hudFps;
					}
				}
			}
		} catch (IOException | JsonParseException e) {
			GedxnkenStyles.LOGGER.warn("Einstellungen nicht lesbar, nutze Standard", e);
		}

		if (instance.language < 0 || instance.language >= Lang.NAMES.length) {
			// Wer die Mod schon hatte, kennt sie auf Deutsch.
			boolean german = Files.exists(FILE) || Locale.getDefault().getLanguage().equals("de");
			instance.language = german ? 0 : 1;
		}

		instance.color = Math.floorMod(instance.color, COLOR_NAMES.length);

		instance.reflectionStrength = Math.max(10, Math.min(100, instance.reflectionStrength));

		instance.auroraStrength = Math.max(20, Math.min(200, instance.auroraStrength));
		instance.invseeDelay = Math.max(0, Math.min(10, instance.invseeDelay));
		instance.blockGlowFill = Math.max(0, Math.min(60, instance.blockGlowFill));
		instance.blockGlide = Math.max(0, Math.min(1000, instance.blockGlide));
		instance.shuffleMode = Math.floorMod(instance.shuffleMode, CoordShuffler.NAMES.length);

		if (instance.tune == null) {
			instance.tune = new TreeMap<>();
		}

		instance.tune.values().removeIf(value -> value == null || value < 0 || value > 400);
		instance.blockGlowThickness = Math.max(1, Math.min(6, instance.blockGlowThickness));
		instance.blockGlowThrough = Math.max(0, Math.min(100, instance.blockGlowThrough));
		instance.outlineStyle = Math.floorMod(instance.outlineStyle, PostEffects.OUTLINES.length);
		instance.outlineThickness = Math.max(1, Math.min(PostEffects.MAX_THICKNESS, instance.outlineThickness));
		instance.filter = Math.floorMod(instance.filter, PostEffects.FILTERS.length);
		// Nur für diese Stufen gibt es Dateien.
		instance.saturation = Math.max(0, Math.min(200, instance.saturation)) / 10 * 10;
		instance.contrast = Math.max(80, Math.min(140, instance.contrast)) / 5 * 5;
		instance.hudArmorLayout = Math.floorMod(instance.hudArmorLayout, Hud.ARMOR_LAYOUTS.length);
		instance.fontWidth = Math.floorMod(instance.fontWidth, CleanFont.WIDTHS.length);
		instance.fontShadow = Math.floorMod(instance.fontShadow, CleanFont.SHADOWS.length);

		if (instance.fontFile == null || instance.fontFile.contains("/") || instance.fontFile.contains("\\")) {
			instance.fontFile = "inter";
		}

		if (instance.wantedItems == null) {
			instance.wantedItems = new TreeSet<>();
		}

		if (instance.wantedLooks == null) {
			instance.wantedLooks = new TreeMap<>();
		}

		instance.wantedLooks.values().removeIf(look -> look == null || look.empty());
		instance.wantedLooks.values().forEach(look -> {
			look.height = look.height == null ? null : Integer.valueOf(Math.max(1, Math.min(30, look.height)));
			look.width = look.width == null ? null : Integer.valueOf(Math.max(20, Math.min(500, look.width)));
		});
		instance.wantedWidth = Math.max(20, Math.min(500, instance.wantedWidth));
		instance.wantedHeight = Math.max(1, Math.min(30, instance.wantedHeight));

		instance.aimStrength = Math.max(1, Math.min(Aim.LEVELS, instance.aimStrength));
		instance.aimRange = Math.max(3, Math.min(64, instance.aimRange));

		instance.namePalette = Math.max(0, Math.min(Names.PALETTES.length - 1, instance.namePalette));
		instance.nameEffect = Math.max(0, Math.min(Names.EFFECTS.length - 1, instance.nameEffect));
		instance.nameMove = Math.max(0, Math.min(Names.MOVES.length - 1, instance.nameMove));

		if (instance.keys == null) {
			instance.keys = new TreeMap<>();
		}

		if (instance.extraKeys == null) {
			instance.extraKeys = new TreeMap<>();
		}

		if (instance.fpsBefore == null) {
			instance.fpsBefore = new TreeMap<>();
		}

		if (instance.aimGroups == null) {
			instance.aimGroups = new TreeSet<>();
		}

		if (instance.hitboxes == null) {
			instance.hitboxes = new TreeMap<>();
		}

		instance.hitboxes.values().removeIf(value -> value == null);
		instance.hitboxes.values().forEach(Hitboxes.Settings::clamp);
		instance.hudArmorStyle = Math.floorMod(instance.hudArmorStyle, Hud.ARMOR_STYLES.length);
		instance.auraModel = Math.floorMod(instance.auraModel, Aura.NAMES.length);
		instance.backblingModel = Math.floorMod(instance.backblingModel, Backbling.NAMES.length);

		if (instance.version < 4) {
			// Flügel sind neu; am Rücken ist nur für eins von beiden Platz.
			instance.backbling = false;
		} else if (instance.version == 4) {
			// Von 45 Flügeln sind die 15 schönsten geblieben, die Nummern haben sich dadurch verschoben.
			instance.wingModel = Math.max(0, List.of(0, 1, 2, 4, 7, 9, 17, 21, 14, 29).indexOf(instance.wingModel));
			instance.elytraModel = Math.max(0, List.of(0, 1, 3, 2, 11).indexOf(instance.elytraModel));

			// Die alten Vorgaben weichen den Originalfarben, selbst gewählte Farben bleiben.
			if (instance.colors != null) {
				instance.colors.remove(Wings.PLAIN, 0xF2F4F8);
				instance.colors.remove(Wings.SPECIAL, 0xFF7A1F);
			}
		}

		instance.version = VERSION;
		instance.wingModel = Math.floorMod(instance.wingModel, WingModels.WINGS.size());
		instance.elytraModel = Math.floorMod(instance.elytraModel, WingModels.ELYTRA.size());
		instance.stretchFormat = Math.floorMod(instance.stretchFormat, Stretch.FORMATS.length);
		instance.stretchOwn = Math.max(100, Math.min(200, instance.stretchOwn));
		instance.lagTps = Math.max(5, Math.min(19, instance.lagTps));
		instance.lagPing = Math.max(50, Math.min(1000, instance.lagPing));

		if (instance.soundVolumes == null) {
			instance.soundVolumes = new TreeMap<>();
		}

		instance.soundVolumes.values().removeIf(value -> value == null || value < 0 || value >= 100);
		instance.morphModel = Math.floorMod(instance.morphModel, Morphs.FIGURES.size());
		instance.totemStyle = Math.floorMod(instance.totemStyle, TotemPop.STYLES.length);
		instance.totemEnd = Math.floorMod(instance.totemEnd, TotemPop.ENDINGS.length);
		instance.totemShape = Math.floorMod(instance.totemShape, TotemPop.SHAPES.length);
		instance.totemSecond = Math.floorMod(instance.totemSecond, Wings.TIPS.length);
		instance.totemParticleSecond = Math.floorMod(instance.totemParticleSecond, Wings.TIPS.length);
		instance.totemTime = Math.max(500, Math.min(6000, instance.totemTime));
		instance.totemRise = Math.max(0, Math.min(400, instance.totemRise));
		instance.totemTurn = Math.max(0, Math.min(1080, instance.totemTurn));
		instance.totemGrow = Math.max(20, Math.min(250, instance.totemGrow));
		instance.totemAlpha = Math.max(5, Math.min(100, instance.totemAlpha));
		instance.totemLine = Math.max(1, Math.min(10, instance.totemLine));
		instance.wingTips = Math.floorMod(instance.wingTips, Wings.TIPS.length);
		instance.elytraTips = Math.floorMod(instance.elytraTips, Wings.TIPS.length);

		if (instance.skyFile == null) {
			instance.skyFile = "nachthimmel.png";
		}

		if (instance.look == null) {
			// Der alte Stil und seine Farbe ziehen in das neue Aussehen um.
			instance.look = new Look();
			instance.look.wear(Look.PRESETS.get(0).look());
			instance.look.accent = instance.color == RAINBOW ? Look.RAINBOW : instance.color == CUSTOM ? instance.customColor & 0xFFFFFF : COLORS[Math.floorMod(instance.color, COLORS.length)];
			instance.look.round = instance.tune.getOrDefault("style.round", 100);
			instance.tune.remove("style.round");
		}

		instance.look.repair();

		if (instance.favorites == null) {
			instance.favorites = new java.util.LinkedHashSet<>();
		}

		instance.recent = instance.recent == null ? new ArrayList<>() : instance.recent;
		instance.renames = instance.renames == null ? new ArrayList<>() : instance.renames;
		instance.sharedLook = instance.sharedLook == null ? "" : instance.sharedLook;
		List<String> sides = instance.skySides == null ? new ArrayList<>() : new ArrayList<>(instance.skySides);

		while (sides.size() < SkySides.COUNT) {
			sides.add("");
		}

		sides.replaceAll(file -> file == null ? "" : file);
		instance.skySides = new ArrayList<>(sides.subList(0, SkySides.COUNT));
		instance.skyTop = Math.floorMod(instance.skyTop, SkyWall.TOPS.length);
		instance.skyBack = Math.floorMod(instance.skyBack, SkyMotif.BACKDROPS.length);
		instance.skyCount = Math.max(1, Math.min(6, instance.skyCount));
		instance.skyTurn = Math.floorMod(instance.skyTurn, 360);
		instance.skyOther = instance.skyOther == null ? "" : instance.skyOther;
		instance.skyShape = Math.floorMod(instance.skyShape, SkyWall.SHAPES.length);
		instance.zoomFactor = Math.max(2, Math.min(10, instance.zoomFactor));

		instance.customColor &= 0xFFFFFF;

		if (instance.colors == null) {
			instance.colors = new TreeMap<>();
		}

		instance.colors.putIfAbsent(Crosshair.MODULE, 0xFFFFFF);
		instance.colors.putIfAbsent(HitColor.MODULE, 0x8A5CFF);
		instance.toolGuardLimit = Math.max(1, Math.min(25, instance.toolGuardLimit));
		instance.butterflyStyle = Math.max(0, Math.min(ButterflyKnife.STYLES.length - 1, instance.butterflyStyle));
		instance.headsPlace = Math.floorMod(instance.headsPlace, Heads.PLACES.length);
		instance.headSkin = instance.headSkin == null ? "" : instance.headSkin;
		instance.miniSkin = instance.miniSkin == null ? "" : instance.miniSkin;
		instance.skinNames = instance.skinNames == null ? new ArrayList<>() : instance.skinNames;
		instance.miniModel = Math.floorMod(instance.miniModel, Morphs.FIGURES.size() + 1);
		instance.miniPlace = Math.floorMod(instance.miniPlace, Minis.PLACES.length);
		instance.miniSide = Math.floorMod(instance.miniSide, Minis.SIDES.length);
		instance.crosshairShape = Math.max(0, Math.min(Crosshair.SHAPES.length - 1, instance.crosshairShape));
		instance.crosshairScale = Math.max(1, Math.min(8, instance.crosshairScale));
		instance.crosshairSize = Math.max(1, Math.min(40, instance.crosshairSize));
		instance.crosshairThickness = Math.max(1, Math.min(10, instance.crosshairThickness));
		instance.crosshairGap = Math.max(0, Math.min(30, instance.crosshairGap));
		instance.hitStrength = Math.max(1, Math.min(HitColor.LEVELS, instance.hitStrength));
		instance.totemPoseStyle = Math.max(0, Math.min(TotemPose.POSES.length - 1, instance.totemPoseStyle));

		instance.colors.values().removeIf(value -> value == null || value != OWN_RAINBOW && value >>> 24 != 0);

		if (instance.hudPlaces == null) {
			instance.hudPlaces = new TreeMap<>();
		}

		if (instance.packStyles == null) {
			instance.packStyles = new TreeMap<>();
		}

		if (instance.lockedItems == null) {
			instance.lockedItems = new TreeSet<>();
		}
	}

	/** Neue Voreinstellungen, aber Farbe, Bild, Lyrics-Versatz und gesperrte Items bleiben. */
	private static StyleConfig upgrade(StyleConfig old) {
		StyleConfig fresh = new StyleConfig();
		// "Weiß" kam vor dem Regenbogen dazu.
		fresh.color = old.color == 6 ? 7 : old.color;
		fresh.lyricsOffsetMs = old.lyricsOffsetMs;
		fresh.lockedItems = old.lockedItems;

		if (old.skyFile != null && !old.skyFile.equals("nebula.png")) {
			fresh.skyFile = old.skyFile;
		}

		return fresh;
	}

	public boolean lyricsActive() {
		return enabled && lyrics;
	}

	/** Spotify wird für die Lyrics und für die HUD-Anzeige gebraucht. */
	public boolean spotifyNeeded() {
		return enabled && (lyrics || hudSpotify || musicKeys || pauseMusic);
	}

	public void save() {
		if (this != instance) {
			return;
		}

		version = VERSION;
		try {
			Files.createDirectories(DIR);
			Files.writeString(FILE, GSON.toJson(this));
		} catch (IOException e) {
			GedxnkenStyles.LOGGER.warn("Einstellungen nicht gespeichert", e);
		}
	}

	/** Alles, was in run gezeichnet wird, nimmt die Farbe dieses Moduls. Nur auf dem Render-Thread. */
	static void with(String name, Runnable run) {
		String before = module;
		module = name;

		try {
			run.run();
		} finally {
			module = before;
		}
	}

	/** Feineinstellung als Faktor, 1 ist normal. */
	double tune(String key) {
		Integer value = tune.get(key);
		return value == null ? 1 : value / 100.0;
	}

	/** Dieselbe für das Modul, das gerade gezeichnet wird. */
	static double tuned(String property) {
		return module == null ? 1 : get().tune(module + "." + property);
	}

	/** So weit rutscht das Feuer vor dem Bildschirm nach unten. */
	public float fireOffset() {
		return (float) (-0.28 * tune("fire.size"));
	}

	boolean hasOwn(String name) {
		return colors.containsKey(name);
	}

	/** Einzelne Items und Arten von Wesen übernehmen ohne eigene Farbe die ihres Moduls. */
	static String general(String name) {
		return name == null ? null : name.startsWith(ElytraFirst.ITEM) ? ElytraFirst.MODULE : name.startsWith(Aim.GROUP) ? Aim.MODULE : null;
	}

	boolean rainbow(String name) {
		Integer own = colors.get(name);

		if (own == null && general(name) != null) {
			return rainbow(general(name));
		}

		return own == null ? color == RAINBOW && !Wings.owns(name) : own == OWN_RAINBOW;
	}

	/** Ob das Modul, das gerade zeichnet, eine eigene Farbe hat. */
	boolean ownColor() {
		return module != null && colors.containsKey(module);
	}

	static int rainbowNow() {
		return hsv(System.currentTimeMillis() % 6000 / 6000.0);
	}

	/** Neonfarbe als RGB. phase (0..1) verschiebt den Farbton nur beim Regenbogen. */
	public int rgb(double phase) {
		return rgb(module, phase);
	}

	/** Farbe eines Moduls: seine eigene, wenn eine gewählt ist, sonst die allgemeine. */
	public int rgb(String module, double phase) {
		Integer own = module == null ? null : colors.get(module);

		if (own != null && own != OWN_RAINBOW) {
			return own;
		} else if (own == null && general(module) != null) {
			return rgb(general(module), phase);
		} else if (own == null && Wings.owns(module)) {
			return Wings.natural(module);
		} else if (own == null && color == CUSTOM) {
			return customColor;
		} else if (own == null && color < COLORS.length) {
			return COLORS[color];
		}

		double hue = phase + System.currentTimeMillis() % 6000 / 6000.0;
		return hsv(hue - Math.floor(hue));
	}

	static int hsv(double hue) {
		int result = 0;

		for (int channel = 0; channel < 3; channel++) {
			double k = (5 - channel * 2 + hue * 6) % 6;
			double value = 1 - 0.85 * Math.max(0, Math.min(Math.min(k, 4 - k), 1));
			result = result << 8 | (int) (value * 255);
		}

		return result;
	}

	public static int argb(double alpha, int rgb) {
		return (int) (Math.max(0, Math.min(1, alpha)) * 255) << 24 | rgb & 0xFFFFFF;
	}

	/** Gleicher Farbton, aber blasser und etwas dunkler, damit er nicht in den Augen brennt. */
	static int calm(int rgb) {
		int gray = (int) ((rgb >> 16 & 255) * 0.299 + (rgb >> 8 & 255) * 0.587 + (rgb & 255) * 0.114);
		return Names.mix(0, Names.mix(rgb, gray << 16 | gray << 8 | gray, 0.25), 0.95);
	}

	public int outlineRgb(String module) {
		int rgb = rgb(module, 0);
		return outlineNeon ? rgb : calm(rgb);
	}
}
