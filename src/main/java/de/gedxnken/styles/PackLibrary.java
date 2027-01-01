package de.gedxnken.styles;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.InputSupplier;
import net.minecraft.resource.ResourceType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Liest alle Texture Packs im Ordner resourcepacks und sortiert ihren Inhalt nach Block, Item, Sound und so weiter. */
final class PackLibrary {
	static final String VANILLA = "vanilla";
	private static final ResourceType CLIENT = Enum.valueOf(ResourceType.class, "CLIENT_RESOURCES");
	static final List<String> CATEGORIES = List.of("Blöcke", "Items", "Rüstung", "Mobs", "Oberfläche", "Rest", "Sounds");
	static final String SOUNDS = "Sounds";

	/** Alle Zugriffe auf Packs laufen hier nacheinander, darum brauchen die offenen Dateien keine Sperre. */
	static final ExecutorService IO = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "gedxnkenstyles-packs");
		thread.setDaemon(true);
		return thread;
	});

	/** files: Pfad ab assets/minecraft, wie ihn das Spiel erwartet, und der Pfad im Pack. */
	record Pack(String id, String name, Path file, Map<String, String> files) {
	}

	/** Alles, was zusammengehört, zum Beispiel Ober- und Seitenfläche eines Blocks. */
	/** paths: was die Packs davon ändern; all: auch die übrigen Dateien des Spiels dazu. */
	record Subject(String key, String category, String name, List<String> paths, List<Pack> packs, List<String> all) {
		boolean sound() {
			return category.equals(SOUNDS);
		}
	}

	private record Place(String category, String key) {
	}

	private static final Pattern ASSET = Pattern.compile("(?:[^/]+/)?assets/minecraft/(textures/.+\\.png|sounds/.+\\.ogg)(\\.mcmeta)?");
	private static final Pattern SAFE = Pattern.compile("[a-z0-9_./-]+");
	/** Endungen, die nur eine Seite oder einen Zustand desselben Dings bezeichnen. */
	private static final Pattern PART = Pattern.compile("_(top|bottom|sides?\\d*|front|back|end|inner|outer|on|off|lit|open|closed|empty"
			+ "|full|still|flow|overlay|snow|stage\\d*|\\d+|pulling|standby|arrow|firework|cast|broken|head|foot|upper|lower"
			+ "|ominous|ejecting|small|tall|up|down|middle|tip|base|frustum|merge)$");
	private static final List<String> POPULAR = List.of("obsidian", "crying_obsidian", "end_crystal", "respawn_anchor", "glowstone",
			"totem_of_undying", "ender_pearl", "golden_apple", "enchanted_golden_apple", "experience_bottle", "netherite_sword",
			"diamond_sword", "netherite_axe", "diamond_axe", "netherite_pickaxe", "diamond_pickaxe", "mace", "trident", "bow",
			"crossbow", "shield", "elytra", "firework_rocket", "wind_charge", "cobweb", "tnt", "chest", "ender_chest", "shulker_box",
			"grass_block", "stone", "diamond_ore", "deepslate_diamond_ore", "ancient_debris", "glass", "water", "lava", "fire",
			"armor/netherite", "armor/diamond", "gui/hotbar", "gui/crosshair", "gui/heart", "gui/food", "gui/armor", "gui/experience",
			"random/orb", "random/levelup", "random/bow", "random/bowhit", "random/successful_hit", "random/explode",
			"item/totem/use_totem", "entity/player/attack/crit", "entity/player/attack/strong", "entity/player/attack/sweep",
			"entity/player/attack/weak", "entity/player/attack/knockback", "damage/hit", "random/eat", "random/drink", "random/burp",
			"random/click", "random/glass", "random/pop", "random/break");
	private static final Map<String, String> SOUND_GROUPS = Map.of("dig", "Abbauen", "step", "Schritte", "damage", "Schaden",
			"records", "Schallplatte", "liquid", "Flüssigkeit", "note", "Notenblock", "random", "Allgemein", "music", "Musik",
			"weather", "Wetter");
	private static final Map<String, String> NAMES = names();

	private static volatile List<Subject> subjects;
	private static volatile int packCount;
	private static final Map<Path, ZipFile> OPEN = new HashMap<>();

	private PackLibrary() {
	}

	private static Map<String, String> names() {
		Map<String, String> map = new HashMap<>();
		String[] pairs = {"gui/hotbar", "Hotbar", "gui/crosshair", "Fadenkreuz", "gui/heart", "Herzen", "gui/food", "Hunger",
				"gui/armor", "Rüstungsleiste", "gui/experience", "XP-Leiste", "gui/air", "Luftblasen", "gui/effect", "Effekt-Rahmen",
				"gui/locator", "Spieler-Leiste", "gui/jump", "Sprungleiste", "gui/boss_bar", "Bossleiste", "gui/widget", "Knöpfe",
				"gui/container/inventory", "Inventar", "gui/title", "Startbildschirm", "gui/toast", "Meldungen",
				"armor/netherite", "Netherit-Rüstung", "armor/diamond", "Diamant-Rüstung", "armor/iron", "Eisen-Rüstung",
				"armor/gold", "Gold-Rüstung", "armor/chainmail", "Ketten-Rüstung", "armor/leather", "Leder-Rüstung",
				"armor/copper", "Kupfer-Rüstung", "armor/turtle_scute", "Schildkröten-Helm", "fire", "Feuer",
				"environment/rain", "Regen", "environment/snow", "Schnee", "environment/clouds", "Wolken",
				"misc/enchanted_glint_item", "Verzauberungs-Glanz (Items)", "misc/enchanted_glint_armor", "Verzauberungs-Glanz (Rüstung)",
				"misc/pumpkinblur", "Kürbis-Sicht", "misc/vignette", "Vignette", "misc/underwater", "Unterwasser-Sicht",
				"colormap/grass", "Grasfarbe", "colormap/foliage", "Blätterfarbe", "random/orb", "XP einsammeln", "random/levelup",
				"Level-Up", "random/bow", "Bogen schießen", "random/bowhit", "Pfeil trifft Block", "random/successful_hit",
				"Pfeil trifft Spieler", "random/explode", "Explosion", "item/totem/use_totem", "Totem", "damage/hit", "Schaden",
				"entity/player/attack/crit", "Treffer: Kritisch", "entity/player/attack/strong", "Treffer: Stark",
				"entity/player/attack/sweep", "Treffer: Schwung", "entity/player/attack/weak", "Treffer: Schwach",
				"entity/player/attack/knockback", "Treffer: Rückstoß", "entity/player/attack/nodamage", "Treffer: Kein Schaden",
				"random/eat", "Essen", "random/drink", "Trinken", "random/burp", "Rülpser", "random/click", "Knopf-Klick",
				"random/glass", "Glas zerbricht", "random/pop", "Item aufheben", "random/break", "Item geht kaputt",
				"random/fizz", "Lava löscht", "random/fuse", "TNT-Zündung", "random/splash", "Platschen", "random/anvil_use",
				"Amboss benutzt", "random/anvil_land", "Amboss landet", "random/anvil_break", "Amboss kaputt"};

		for (int i = 0; i < pairs.length; i += 2) {
			map.put(pairs[i], pairs[i + 1]);
		}

		return map;
	}

	/** null, solange noch gelesen wird. */
	static List<Subject> subjects() {
		return subjects;
	}

	static int packCount() {
		return packCount;
	}

	/** Liest den Ordner neu. */
	static void load() {
		subjects = null;
		IO.execute(() -> {
			try {
				subjects = scan(folder());
			} catch (IOException | RuntimeException e) {
				GedxnkenStyles.LOGGER.warn("Packs nicht gelesen", e);
				subjects = List.of();
			}
		});
	}

	static void close() {
		IO.execute(() -> {
			for (ZipFile zip : OPEN.values()) {
				try {
					zip.close();
				} catch (IOException e) {
					GedxnkenStyles.LOGGER.warn("Pack nicht geschlossen", e);
				}
			}

			OPEN.clear();
		});
	}

	static Path folder() {
		return MinecraftClient.getInstance().getResourcePackDir();
	}

	static List<Subject> scan(Path folder) throws IOException {
		List<Pack> packs = new ArrayList<>();
		collect(folder, "", packs);
		packs.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
		packCount = packs.size();

		if (Files.isDirectory(PixelFiles.FOLDER)) {
			packs.add(0, new Pack(PixelFiles.ID, Lang.t("Eigene"), PixelFiles.FOLDER, pack("", PixelFiles.FOLDER, listFolder(PixelFiles.FOLDER)).files));
		}

		Map<Place, TreeSet<String>> groups = new LinkedHashMap<>();
		Map<String, Boolean> known = new HashMap<>();

		for (Pack pack : packs) {
			// Was das Spiel nicht kennt, kann man auch nicht ersetzen.
			pack.files.keySet().removeIf(path -> !path.endsWith(".mcmeta") && !known.computeIfAbsent(path, PackLibrary::inVanilla));

			for (String path : pack.files.keySet()) {
				Place place = path.endsWith(".mcmeta") ? null : place(path);

				if (place != null) {
					groups.computeIfAbsent(place, key -> new TreeSet<>()).add(path);
				}
			}
		}

		join(groups);
		Map<Place, TreeSet<String>> all = vanillaTextures();
		join(all);
		Map<Place, List<String>> more = new HashMap<>();
		all.forEach((place, paths) -> {
			Place other = new Place(place.category.equals("Items") ? "Blöcke" : "Items", place.key);
			boolean blockOrItem = place.category.equals("Items") || place.category.equals("Blöcke");
			Place target = !groups.containsKey(place) && blockOrItem && groups.containsKey(other) ? other : place;
			groups.computeIfAbsent(target, key -> new TreeSet<>(paths));
			more.put(target, List.copyOf(paths));
		});

		List<Subject> result = new ArrayList<>();
		groups.forEach((place, paths) -> {
			List<Pack> having = packs.stream().filter(pack -> paths.stream().anyMatch(pack.files::containsKey)).toList();
			boolean sound = place.category.equals(SOUNDS);

			if (sound) {
				addSiblings(paths, place.key);
			}

			result.add(new Subject(sound ? "sound:" + place.key : place.key, place.category, name(place), List.copyOf(paths), having,
					sound ? List.copyOf(paths) : union(paths, more.getOrDefault(place, List.of()))));
		});
		result.sort((a, b) -> {
			int order = Integer.compare(rank(a), rank(b));
			// Was kein Pack ändert, kommt zum Schluss.
			order = order != 0 ? order : Boolean.compare(a.packs.isEmpty(), b.packs.isEmpty());
			return order != 0 ? order : a.name.compareToIgnoreCase(b.name);
		});
		return result;
	}

	/** Ein Item mit eigenem Block gehört zum Block. */
	private static void join(Map<Place, TreeSet<String>> groups) {
		for (Place place : List.copyOf(groups.keySet())) {
			Place block = new Place("Blöcke", place.key);

			if (place.category.equals("Items") && groups.containsKey(block)) {
				groups.get(block).addAll(groups.remove(place));
			}
		}
	}

	private static List<String> union(Collection<String> a, Collection<String> b) {
		TreeSet<String> both = new TreeSet<>(a);
		both.addAll(b);
		return List.copyOf(both);
	}

	/** Alle Texturen des Spiels, damit man auch malen kann, was kein Pack ändert. */
	private static Map<Place, TreeSet<String>> vanillaTextures() {
		Map<Place, TreeSet<String>> groups = new LinkedHashMap<>();
		MinecraftClient.getInstance().getDefaultResourcePack().findResources(CLIENT, "minecraft", "textures", (id, supplier) -> {
			Place place = id.getPath().endsWith(".png") ? place(id.getPath()) : null;

			if (place != null) {
				groups.computeIfAbsent(place, key -> new TreeSet<>()).add(id.getPath());
			}
		});
		return groups;
	}

	/** Das Spiel wählt zufällig unter stone1, stone2 und so weiter. Alle gehören dazu, auch wenn kein Pack sie ändert. */
	private static void addSiblings(TreeSet<String> paths, String key) {
		for (int i = 0; i <= 12; i++) {
			for (String name : i == 0 ? List.of(key) : List.of(key + i, key + "_" + i)) {
				String path = "sounds/" + name + ".ogg";

				if (inVanilla(path)) {
					paths.add(path);
				}
			}
		}
	}

	private static int rank(Subject subject) {
		int index = POPULAR.indexOf(subject.sound() ? subject.key.substring(6) : subject.key);
		return index < 0 ? POPULAR.size() : index;
	}

	/** Nimmt auch Packs mit, die eine Ebene tiefer in einem Unterordner liegen. */
	private static void collect(Path folder, String prefix, List<Pack> packs) throws IOException {
		if (!Files.isDirectory(folder)) {
			return;
		}

		List<Path> entries;

		try (Stream<Path> stream = Files.list(folder)) {
			entries = stream.sorted().toList();
		}

		for (Path entry : entries) {
			String name = entry.getFileName().toString();

			if (prefix.isEmpty() && name.equals(PackBuilder.FOLDER)) {
				continue;
			}

			try {
				if (Files.isDirectory(entry)) {
					if (Files.exists(entry.resolve("pack.mcmeta")) || Files.isDirectory(entry.resolve("assets"))) {
						packs.add(pack(prefix + name, entry, listFolder(entry)));
					} else if (prefix.isEmpty()) {
						collect(entry, name + "/", packs);
					}
				} else if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
					packs.add(pack(prefix + name, entry, listZip(entry)));
				}
			} catch (IOException | RuntimeException e) {
				// Ein kaputtes Pack soll die anderen nicht aufhalten.
				GedxnkenStyles.LOGGER.warn("Pack nicht lesbar: " + name, e);
			}
		}
	}

	private static Pack pack(String id, Path file, List<String> entries) {
		Map<String, String> files = new HashMap<>();

		for (String raw : entries) {
			Matcher matcher = ASSET.matcher(raw);

			if (matcher.matches()) {
				String path = modern(matcher.group(1)) + (matcher.group(2) == null ? "" : matcher.group(2));

				if (SAFE.matcher(path).matches() && !path.contains("..")) {
					// Die Datei im Hauptordner geht vor, Overlays füllen nur Lücken.
					files.merge(path, raw, (a, b) -> a.length() <= b.length() ? a : b);
				}
			}
		}

		String name = id.replaceFirst("^.*/", "").replaceAll("(?i)\\.zip$", "").replaceAll("§.", "").replaceFirst("^[!\\s]+", "").trim();
		return new Pack(id, name.isEmpty() ? id : name, file, files);
	}

	private static List<String> listZip(Path file) throws IOException {
		List<String> result = new ArrayList<>();
		Enumeration<? extends ZipEntry> entries = zip(file).entries();

		while (entries.hasMoreElements()) {
			result.add(entries.nextElement().getName());
		}

		return result;
	}

	private static List<String> listFolder(Path folder) throws IOException {
		try (Stream<Path> stream = Files.walk(folder)) {
			return stream.filter(Files::isRegularFile).map(path -> folder.relativize(path).toString().replace('\\', '/')).toList();
		}
	}

	private static ZipFile zip(Path file) throws IOException {
		ZipFile zip = OPEN.get(file);

		if (zip == null) {
			zip = new ZipFile(file.toFile());
			OPEN.put(file, zip);
		}

		return zip;
	}

	/** Übersetzt Pfade aus Packs für alte Minecraft-Versionen. */
	static String modern(String path) {
		Matcher armor = Pattern.compile("textures/models/armor/([a-z_]+)_layer_([12])(_overlay)?\\.png").matcher(path);

		if (armor.matches()) {
			String material = armor.group(1).equals("turtle") ? "turtle_scute" : armor.group(1);
			return "textures/entity/equipment/humanoid" + (armor.group(2).equals("2") ? "_leggings" : "") + "/" + material
					+ (armor.group(3) == null ? "" : armor.group(3)) + ".png";
		} else if (!path.startsWith("textures/blocks/") && !path.startsWith("textures/items/")) {
			return path;
		}

		boolean block = path.startsWith("textures/blocks/");
		String name = path.substring(block ? 16 : 15);

		if (!block) {
			name = name.replaceFirst("^gold_(sword|pickaxe|axe|shovel|hoe|helmet|chestplate|leggings|boots)\\.", "golden_$1.")
					.replaceFirst("^wood_(sword|pickaxe|axe|shovel|hoe)\\.", "wooden_$1.").replaceFirst("^apple_golden\\.", "golden_apple.")
					.replaceFirst("^bow_standby\\.", "bow.").replaceFirst("^(beef|chicken|porkchop|mutton|rabbit)_cooked\\.", "cooked_$1.")
					.replaceFirst("^potion_bottle_drinkable\\.", "potion.").replaceFirst("^fireworks\\.", "firework_rocket.");
		} else {
			name = name.replaceFirst("^web\\.", "cobweb.").replaceFirst("^log_(big_)?([a-z]+?)(_top)?\\.", "$2_log$3.")
					.replaceFirst("^planks_(big_)?([a-z]+)\\.", "$2_planks.").replaceFirst("^grass_(top|side|side_snowed|side_overlay)\\.",
							"grass_block_$1.").replaceFirst("^stonebrick\\.", "stone_bricks.").replaceFirst("^(\\w+)_layer_", "$1_");
		}

		return "textures/" + (block ? "block/" : "item/") + name;
	}

	private static boolean inVanilla(String path) {
		return path.endsWith(".mcmeta") || vanilla(path) != null;
	}

	private static InputSupplier<InputStream> vanilla(String path) {
		return MinecraftClient.getInstance().getDefaultResourcePack().open(CLIENT,
				Identifier.of("minecraft", path));
	}

	/** Inhalt einer Datei oder null, wenn das Pack sie nicht hat. pack null heißt: das Original von Minecraft. */
	static byte[] read(Pack pack, String path) throws IOException {
		if (pack == null) {
			InputSupplier<InputStream> supplier = vanilla(path);

			if (supplier == null) {
				return null;
			}

			try (InputStream in = supplier.get()) {
				return in.readAllBytes();
			}
		}

		String raw = pack.files.get(path);

		if (raw == null) {
			return null;
		} else if (Files.isDirectory(pack.file)) {
			return Files.readAllBytes(pack.file.resolve(raw));
		}

		ZipFile zip = zip(pack.file);

		try (InputStream in = zip.getInputStream(zip.getEntry(raw))) {
			return in.readAllBytes();
		}
	}

	private static String strip(String name) {
		if (name.startsWith("music_disc_")) {
			return name;
		}

		String before;

		do {
			before = name;
			name = PART.matcher(name).replaceFirst("");
		} while (!name.equals(before));

		return name;
	}

	/** Wohin eine Datei gehört oder null, wenn sie allein nichts bewirkt. */
	private static Place place(String path) {
		if (path.startsWith("sounds/")) {
			String key = path.substring(7, path.length() - 4);
			return new Place(SOUNDS, key.startsWith("records/") ? key : key.replaceFirst("_?\\d+$", ""));
		}

		String name = path.substring(9, path.length() - 4);
		String[] parts = name.split("/");
		String last = parts[parts.length - 1];

		return switch (parts[0]) {
			case "block" -> new Place("Blöcke", strip(last));
			case "item" -> new Place("Items", strip(last));
			case "entity" -> entity(name, parts, last);
			case "gui" -> gui(parts, last);
			case "font", "trims", "map" -> null;
			default -> new Place("Rest", name.substring(0, name.length() - last.length()) + strip(last));
		};
	}

	private static Place entity(String name, String[] parts, String last) {
		if (parts.length < 2) {
			return null;
		} else if (name.matches("entity/equipment/humanoid(_leggings)?/.+")) {
			return new Place("Rüstung", "armor/" + last.replaceFirst("_overlay$", ""));
		} else if (name.equals("entity/equipment/wings/elytra")) {
			return new Place("Items", "elytra");
		} else if (parts[1].equals("equipment")) {
			return parts.length < 4 ? null : new Place("Mobs", "entity/" + parts[2]);
		} else if (parts[1].equals("end_crystal")) {
			return new Place("Items", "end_crystal");
		} else if (parts[1].startsWith("trident")) {
			return new Place("Items", "trident");
		} else if (parts[1].startsWith("shield")) {
			return new Place("Items", "shield");
		} else if (parts[1].equals("projectiles")) {
			return new Place("Items", last.contains("arrow") ? "arrow" : last);
		} else if (parts[1].equals("chest")) {
			String kind = last.replaceFirst("_(left|right)$", "");
			return new Place("Blöcke", kind.equals("normal") || kind.equals("christmas") ? "chest" : kind + "_chest");
		} else if (parts[1].equals("bed")) {
			return new Place("Blöcke", last + "_bed");
		} else if (parts[1].equals("enchanting_table_book")) {
			return new Place("Blöcke", "enchanting_table");
		}

		return new Place("Mobs", "entity/" + parts[1]);
	}

	private static Place gui(String[] parts, String last) {
		if (parts.length > 2 && parts[1].equals("sprites")) {
			if (!parts[2].equals("hud")) {
				return new Place("Oberfläche", "gui/" + parts[2]);
			}

			return new Place("Oberfläche", "gui/" + (parts.length > 4 ? parts[3] : last.replaceFirst("_.*$", "")));
		} else if (parts.length > 2 && parts[1].equals("container")) {
			return new Place("Oberfläche", "gui/container/" + parts[2]);
		}

		return parts.length < 2 ? null : new Place("Oberfläche", "gui/" + parts[1]);
	}

	private static String name(Place place) {
		String key = place.key;
		String own = NAMES.get(key);

		if (own != null) {
			return Lang.t(own);
		}

		String[] parts = key.split("/");
		String last = parts[parts.length - 1];

		if (place.category.equals(SOUNDS)) {
			if (parts.length < 2) {
				return pretty(key);
			}

			// mob/zombie/say wird zu "Zombie: Say".
			String of = parts.length > 2 ? parts[1] : parts[0];
			String what = translated("block", last);
			what = what == null ? pretty(last) : what;
			String subject = SOUND_GROUPS.containsKey(of) ? Lang.t(SOUND_GROUPS.get(of)) : translated("entity", of);
			subject = subject == null ? translated("block", of) : subject;
			subject = subject == null ? translated("item", of) : subject;
			return (subject == null ? pretty(of) : subject) + ": " + what;
		}

		String result = switch (place.category) {
			case "Mobs" -> translated("entity", last);
			case "Blöcke", "Items" -> {
				String block = translated("block", last);
				yield block == null ? translated("item", last) : block;
			}
			default -> null;
		};
		return result == null ? pretty(last) : result;
	}

	private static String translated(String kind, String name) {
		String key = kind + ".minecraft." + name;
		String text = Text.translatable(key).getString();
		return text.equals(key) ? null : text;
	}

	private static String pretty(String name) {
		String text = name.replace('_', ' ').trim();
		return text.isEmpty() ? name : Character.toUpperCase(text.charAt(0)) + text.substring(1);
	}

	/** Das oberste gerade aktive Pack mit einer dieser Dateien oder null für das Original. */
	static Pack active(Subject subject) {
		Collection<String> enabled = MinecraftClient.getInstance().getResourcePackManager().getEnabledIds();
		Pack result = null;

		for (String id : enabled) {
			for (Pack pack : subject.packs) {
				if (id.equals("file/" + pack.id)) {
					result = pack;
				}
			}
		}

		return result;
	}
}
