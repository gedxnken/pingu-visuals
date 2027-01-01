package de.gedxnken.styles;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;
import net.minecraft.client.MinecraftClient;

/** Selbst gemalte Texturen. Sie liegen wie ein normales Pack im Einstellungsordner und tauchen in Texture Styles auf. */
final class PixelFiles {
	static final String ID = "pingu-own";
	static final Path FOLDER = StyleConfig.DIR.resolve("pixel");
	private static final String ASSETS = "assets/minecraft/";

	private PixelFiles() {
	}

	/** Öffnet den Editor mit den Bildern aus diesem Pack. pack null heißt: das Original von Minecraft. */
	static void edit(PackLibrary.Subject subject, PackLibrary.Pack pack) {
		PackLibrary.IO.execute(() -> {
			try {
				List<PixelEditor.Sheet> sheets = sheets(subject, pack);
				GedxnkenStyles.onClientThread(() -> {
					if (!(MinecraftClient.getInstance().currentScreen instanceof PackScreen screen)) {
						return;
					}

					if (sheets.isEmpty()) {
						GedxnkenStyles.message("Diese Textur ist zu groß zum Pixeln");
						return;
					}

					screen.keep();
					MinecraftClient.getInstance().setScreen(new PixelEditor(subject.name(), sheets, false,
							() -> MinecraftClient.getInstance().setScreen(new PackScreen(false)), changed -> save(subject, pack, changed)));
				});
			} catch (IOException | RuntimeException e) {
				GedxnkenStyles.LOGGER.warn("Textur nicht lesbar: " + subject.key(), e);
			}
		});
	}

	static List<PixelEditor.Sheet> sheets(PackLibrary.Subject subject, PackLibrary.Pack pack) throws IOException {
		List<PixelEditor.Sheet> sheets = new ArrayList<>();

		for (String path : subject.all()) {
			byte[] data = PackLibrary.read(pack, path);
			data = data == null ? PackLibrary.read(null, path) : data;
			BufferedImage image = data == null ? null : ImageIO.read(new ByteArrayInputStream(data));

			if (image != null && image.getWidth() <= PixelEditor.MAX_SIZE && image.getHeight() <= PixelEditor.MAX_SIZE) {
				sheets.add(new PixelEditor.Sheet(path.substring("textures/".length(), path.length() - 4), image));
			}
		}

		return sheets;
	}

	static void delete(PackLibrary.Subject subject) {
		PackLibrary.IO.execute(() -> {
			try {
				for (String path : subject.all()) {
					Files.deleteIfExists(FOLDER.resolve(ASSETS + path));
					Files.deleteIfExists(FOLDER.resolve(ASSETS + path + ".mcmeta"));
				}
			} catch (IOException e) {
				GedxnkenStyles.LOGGER.warn("Textur nicht gelöscht: " + subject.key(), e);
			}
		});
	}

	private static void save(PackLibrary.Subject subject, PackLibrary.Pack pack, List<PixelEditor.Sheet> changed) {
		StyleConfig.get().packStyles.put(subject.key(), ID);
		StyleConfig.get().save();
		PackScreen.painted = true;
		// Derselbe Thread liest danach die Packs neu ein und findet die Dateien schon vor.
		PackLibrary.IO.execute(() -> {
			try {
				write(FOLDER, subject, pack, changed);
			} catch (IOException | RuntimeException e) {
				GedxnkenStyles.LOGGER.warn("Textur nicht gespeichert: " + subject.key(), e);
				GedxnkenStyles.onClientThread(() -> GedxnkenStyles.message("Textur nicht gespeichert, siehe latest.log"));
			}
		});
	}

	static void write(Path folder, PackLibrary.Subject subject, PackLibrary.Pack pack, List<PixelEditor.Sheet> changed) throws IOException {
		for (String path : subject.all()) {
			PixelEditor.Sheet sheet = changed.stream().filter(other -> path.equals("textures/" + other.name + ".png")).findFirst().orElse(null);
			Path file = folder.resolve(ASSETS + path);
			byte[] data = PackLibrary.read(pack, path);
			PackLibrary.Pack source = data == null ? null : pack;

			if (sheet != null) {
				Files.createDirectories(file.getParent());
				Path next = file.resolveSibling(file.getFileName() + ".neu");
				ImageIO.write(sheet.image(), "png", next.toFile());
				Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
			} else if (data != null && pack != null && !pack.id().equals(ID)) {
				// Wer ein Pack als Vorlage nimmt, behält auch dessen übrige Seiten.
				Files.createDirectories(file.getParent());
				Files.write(file, data);
			} else {
				continue;
			}

			// Die Beschreibung macht aus übereinander liegenden Bildern eine Animation.
			byte[] meta = PackLibrary.read(source, path + ".mcmeta");
			Path metaFile = file.resolveSibling(file.getFileName() + ".mcmeta");

			if (meta == null) {
				Files.deleteIfExists(metaFile);
			} else {
				Files.write(metaFile, meta);
			}
		}
	}
}
