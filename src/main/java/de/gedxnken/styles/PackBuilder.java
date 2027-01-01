package de.gedxnken.styles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.ResourcePackManager;

/**
 * Kopiert die gewählten Texturen und Sounds in ein eigenes Pack und schaltet es ganz oben ein. So
 * bleiben die Originale unberührt, und es funktioniert mit allem, was normale Packs unterstützt.
 */
final class PackBuilder {
	static final String FOLDER = "Pingu Styles";
	private static final String ID = "file/" + FOLDER;
	/** Kennzeichnet den Ordner als unseren; einen fremden mit diesem Namen fassen wir nicht an. */
	private static final String MARKER = "pingu-visuals.txt";
	private static final String META = """
			{
				"pack": {
					"description": "Deine Auswahl aus Pingu Visuals",
					"pack_format": 75,
					"min_format": 75,
					"max_format": 75
				}
			}
			""";

	private PackBuilder() {
	}

	/** Baut das Pack im Hintergrund und lädt danach die Texturen neu. */
	static void apply(List<PackLibrary.Subject> subjects) {
		Map<String, String> chosen = Map.copyOf(StyleConfig.get().packStyles);
		PackLibrary.IO.execute(() -> {
			try {
				build(PackLibrary.folder().resolve(FOLDER), subjects, chosen);
				GedxnkenStyles.onClientThread(() -> activate(!chosen.isEmpty()));
			} catch (IOException | RuntimeException e) {
				GedxnkenStyles.LOGGER.warn("Styles nicht gespeichert", e);
				GedxnkenStyles.onClientThread(() -> GedxnkenStyles.message("Styles nicht gespeichert, siehe latest.log"));
			}
		});
	}

	static void build(Path target, List<PackLibrary.Subject> subjects, Map<String, String> chosen) throws IOException {
		if (Files.exists(target) && !Files.exists(target.resolve(MARKER))) {
			throw new IOException("Der Ordner " + target + " gehört nicht zu Pingu Visuals");
		}

		Files.createDirectories(target);
		Files.writeString(target.resolve(MARKER), "Von Pingu Visuals erzeugt, wird bei jeder Änderung neu geschrieben.\n");
		Files.writeString(target.resolve("pack.mcmeta"), META);
		delete(target.resolve("assets"));

		for (PackLibrary.Subject subject : subjects) {
			String id = chosen.get(subject.key());

			if (id == null) {
				continue;
			}

			PackLibrary.Pack pack = subject.packs().stream().filter(other -> other.id().equals(id)).findFirst().orElse(null);

			// Ein inzwischen gelöschtes Pack ändert nichts mehr.
			if (pack != null || id.equals(PackLibrary.VANILLA)) {
				copy(target.resolve("assets/minecraft"), subject, pack);
			}
		}
	}

	private static void copy(Path assets, PackLibrary.Subject subject, PackLibrary.Pack pack) throws IOException {
		List<String> own = pack == null ? List.of() : subject.paths().stream().filter(pack.files()::containsKey).toList();
		int next = 0;

		for (String path : subject.paths()) {
			PackLibrary.Pack source = pack;
			String from = path;

			if (pack != null && !own.contains(path)) {
				if (subject.sound()) {
					// Hat das Pack nur einen von vier Sounds, soll nicht dazwischen das Original kommen.
					from = own.get(next++ % own.size());
				} else {
					source = null;
				}
			}

			byte[] data = PackLibrary.read(source, from);

			if (data != null) {
				Path file = assets.resolve(path);
				Files.createDirectories(file.getParent());
				Files.write(file, data);
				byte[] meta = PackLibrary.read(source, from + ".mcmeta");

				if (meta != null) {
					Files.write(assets.resolve(path + ".mcmeta"), meta);
				}
			}
		}
	}

	private static void delete(Path folder) throws IOException {
		if (!Files.exists(folder)) {
			return;
		}

		List<Path> files;

		try (Stream<Path> stream = Files.walk(folder)) {
			files = stream.sorted(Comparator.reverseOrder()).toList();
		}

		for (Path file : files) {
			Files.delete(file);
		}
	}

	private static void activate(boolean on) {
		MinecraftClient client = MinecraftClient.getInstance();
		ResourcePackManager manager = client.getResourcePackManager();
		List<String> before = new ArrayList<>(manager.getEnabledIds());

		if (!on && !before.contains(ID)) {
			return;
		}

		manager.scanPacks();
		List<String> wanted = new ArrayList<>(before);
		wanted.remove(ID);

		if (on) {
			// Das letzte in der Liste liegt ganz oben.
			wanted.add(ID);
		}

		manager.setEnabledProfiles(wanted);

		if (new ArrayList<>(manager.getEnabledIds()).equals(before)) {
			client.reloadResources();
		} else {
			// Speichert die neue Reihenfolge und lädt dabei selbst neu.
			client.options.refreshResourcePacks(manager);
		}
	}
}
