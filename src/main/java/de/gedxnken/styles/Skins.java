package de.gedxnken.styles;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;

/**
 * Ein Skin nach Wahl: der eigene, der von irgendeinem Spieler oder eine Datei. Als Text gespeichert: leer, "name:Notch"
 * oder "file:bild.png".
 */
final class Skins {
	static final Path FOLDER = StyleConfig.DIR.resolve("skins");
	private static final String NAME = "name:";
	private static final String FILE = "file:";
	private static final int SIZE = 64;

	private record Loaded(long time, ProfileComponent profile) {
	}

	private static final Map<String, ProfileComponent> NAMED = new HashMap<>();
	private static final Map<String, Loaded> FILES = new HashMap<>();
	private static int created;

	private Skins() {
	}

	static String named(String player) {
		return NAME + player.trim();
	}

	static String file(String file) {
		return FILE + file;
	}

	/** So heißt die Auswahl im Menü. */
	static String label(String source) {
		return source.startsWith(NAME) ? source.substring(NAME.length()) : source.startsWith(FILE) ? source.substring(FILE.length()).replaceAll("(?i)\\.png$", "") : Lang.t("Mein Skin");
	}

	static boolean validName(String name) {
		return name.trim().matches("[A-Za-z0-9_]{2,16}");
	}

	/** null heißt: der eigene Skin, oder die Auswahl ist gerade nicht lesbar. */
	static ProfileComponent profile(String source) {
		if (source.startsWith(NAME)) {
			String name = source.substring(NAME.length());
			// Das Spiel sucht den Skin dann selbst und zeigt bis dahin Steve oder Alex.
			return validName(name) ? NAMED.computeIfAbsent(name, ProfileComponent::ofDynamic) : null;
		}

		return source.startsWith(FILE) ? loaded(source.substring(FILE.length())) : null;
	}

	/** Name des Spielers hinter der Auswahl oder null, wenn es der eigene Skin oder eine Datei ist. */
	static String player(String source) {
		return source.startsWith(NAME) && validName(source.substring(NAME.length())) ? source.substring(NAME.length()) : null;
	}

	/** Bild und Armbreite zur Auswahl, null solange es keinen Spieler gibt. */
	static SkinTextures textures(String source) {
		return textures(source, MinecraftClient.getInstance().player);
	}

	/** Ohne Auswahl gilt der Skin von wearer. */
	static SkinTextures textures(String source, AbstractClientPlayerEntity wearer) {
		MinecraftClient client = MinecraftClient.getInstance();
		ProfileComponent profile = profile(source);

		if (profile != null) {
			return client.getPlayerSkinCache().get(profile).getTextures();
		}

		return wearer == null ? null : wearer.getSkin();
	}

	private static ProfileComponent loaded(String file) {
		Loaded known = FILES.get(file);

		// Ein kaputtes Bild nicht in jedem Bild neu lesen.
		if (known != null) {
			return known.profile;
		}

		ProfileComponent profile = null;

		try {
			profile = read(FOLDER.resolve(file));
		} catch (IOException | RuntimeException | LinkageError e) {
			GedxnkenStyles.LOGGER.warn("Skin nicht lesbar: " + file, e);
		}

		FILES.put(file, new Loaded(System.currentTimeMillis(), profile));
		return profile;
	}

	private static ProfileComponent read(Path path) throws IOException {
		BufferedImage image = modern(ImageIO.read(path.toFile()));
		NativeImage pixels = new NativeImage(SIZE, SIZE, true);

		for (int y = 0; y < SIZE; y++) {
			for (int x = 0; x < SIZE; x++) {
				pixels.setColorArgb(x, y, image.getRGB(x, y));
			}
		}

		// Jedes Mal ein neuer Name, weil sich das Spiel alte Bilder merkt.
		String name = "skins/" + created++;
		SkyRenderer.upload(Identifier.of("gedxnkenstyles", "textures/" + name + ".png"), pixels);
		JsonObject json = new JsonObject();
		json.addProperty("texture", "gedxnkenstyles:" + name);
		json.addProperty("model", slim(image) ? "slim" : "wide");
		return ProfileComponent.CODEC.parse(JsonOps.INSTANCE, json).result().orElseThrow(() -> new IOException("Profil nicht erkannt"));
	}

	/** Bringt alte und hochauflösende Skins auf 64 mal 64. */
	static BufferedImage modern(BufferedImage source) throws IOException {
		if (source == null || source.getWidth() < SIZE || source.getWidth() % SIZE != 0 || source.getHeight() != source.getWidth() && source.getHeight() * 2 != source.getWidth()) {
			throw new IOException("kein Skin");
		}

		boolean old = source.getHeight() * 2 == source.getWidth();
		BufferedImage skin = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = skin.createGraphics();
		g.drawImage(source, 0, 0, SIZE, old ? SIZE / 2 : SIZE, null);

		if (old) {
			// Früher gab es nur ein Bein und einen Arm, der andere war gespiegelt.
			limb(g, skin, 0, 16, 16, 48);
			limb(g, skin, 40, 16, 32, 48);
		}

		g.dispose();
		return skin;
	}

	private static void limb(Graphics2D g, BufferedImage skin, int fromX, int fromY, int toX, int toY) {
		BufferedImage part = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		part.getGraphics().drawImage(skin.getSubimage(fromX, fromY, 16, 16), 0, 0, null);
		// Spalten: außen, vorn, innen, hinten. Gespiegelt tauschen außen und innen den Platz.
		int[][] moves = {{0, 4, 8, 12, 4}, {4, 4, 4, 12, 4}, {8, 4, 0, 12, 4}, {12, 4, 12, 12, 4}, {4, 0, 4, 4, 4}, {8, 0, 8, 4, 4}};

		for (int[] move : moves) {
			g.drawImage(part, toX + move[2] + move[4], toY + move[1], toX + move[2], toY + move[1] + move[3], move[0], move[1], move[0] + move[4], move[1] + move[3], null);
		}
	}

	/** Bei schmalen Armen ist die vierte Spalte des Arms leer. */
	static boolean slim(BufferedImage skin) {
		for (int y = 20; y < 32; y++) {
			if (skin.getRGB(54, y) >>> 24 != 0 || skin.getRGB(55, y) >>> 24 != 0) {
				return false;
			}
		}

		return true;
	}

	static List<String> files() {
		List<String> files = new ArrayList<>();

		try {
			Files.createDirectories(FOLDER);

			try (Stream<Path> stream = Files.list(FOLDER)) {
				stream.map(path -> path.getFileName().toString()).filter(name -> name.toLowerCase(Locale.ROOT).endsWith(".png")).forEach(files::add);
			}
		} catch (IOException e) {
			GedxnkenStyles.LOGGER.warn("Ordner für Skins nicht lesbar", e);
		}

		Collections.sort(files);
		return files;
	}

	/** Beim Öffnen der Auswahl: geänderte Dateien neu lesen. */
	static void refresh() {
		FILES.entrySet().removeIf(entry -> {
			try {
				return entry.getValue().profile == null || Files.getLastModifiedTime(FOLDER.resolve(entry.getKey())).toMillis() > entry.getValue().time;
			} catch (IOException e) {
				return true;
			}
		});
	}
}
