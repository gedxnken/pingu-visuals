package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.Language;

/** Eigene Lautstärke für jeden einzelnen Sound und für ganze Gruppen. */
public final class Muffler {
	static final List<String> GROUPS = List.of("Blöcke", "Wesen", "Items", "Umgebung", "Musik", "Menü", "Sonstige");
	private static final int REMEMBERED = 40;
	private static final LinkedHashSet<String> HEARD = new LinkedHashSet<>();

	record Sound(String id, String name, String group) {
	}

	private static List<Sound> all;
	private static int language = -1;

	private Muffler() {
	}

	/** Sounds können aus jedem Thread kommen. */
	public static void heard(Identifier id) {
		if (id == null) {
			return;
		}

		synchronized (HEARD) {
			String key = id.toString();
			HEARD.remove(key);
			HEARD.add(key);

			if (HEARD.size() > REMEMBERED) {
				HEARD.remove(HEARD.iterator().next());
			}
		}
	}

	/** Der neueste zuerst. */
	static List<String> recent() {
		synchronized (HEARD) {
			return new ArrayList<>(HEARD).reversed();
		}
	}

	public static float factor(Identifier id) {
		StyleConfig config = StyleConfig.get();
		Map<String, Integer> volumes = config.soundVolumes;

		if (id == null || !config.enabled || volumes.isEmpty()) {
			return 1;
		}

		String key = id.toString();
		return volume(key) / 100f * volume("#" + group(key)) / 100f;
	}

	static int volume(String key) {
		return StyleConfig.get().soundVolumes.getOrDefault(key, 100);
	}

	static void set(String key, int volume) {
		if (volume >= 100) {
			StyleConfig.get().soundVolumes.remove(key);
		} else {
			StyleConfig.get().soundVolumes.put(key, Math.max(0, volume));
		}
	}

	static String group(String id) {
		String path = id.substring(id.indexOf(':') + 1);
		String start = path.contains(".") ? path.substring(0, path.indexOf('.')) : path;
		return switch (start) {
			case "block" -> "Blöcke";
			case "entity" -> "Wesen";
			case "item" -> "Items";
			case "ambient", "weather" -> "Umgebung";
			case "music", "music_disc" -> "Musik";
			case "ui" -> "Menü";
			default -> "Sonstige";
		};
	}

	/** Alle Sounds des Spiels nach Namen sortiert. */
	static List<Sound> all() {
		if (all == null || language != StyleConfig.get().language) {
			List<Sound> list = new ArrayList<>();

			for (SoundEvent event : Registries.SOUND_EVENT) {
				Identifier id = Registries.SOUND_EVENT.getId(event);

				if (id != null) {
					list.add(sound(id.toString()));
				}
			}

			list.sort((a, b) -> a.id.compareTo(b.id));
			all = list;
			language = StyleConfig.get().language;
		}

		return all;
	}

	/** Heißt wie der Untertitel im Spiel, sonst lesbar gemacht aus der Kennung. */
	static Sound sound(String id) {
		String path = id.substring(id.indexOf(':') + 1);
		String key = "subtitles." + path;
		Language names = Language.getInstance();
		String name = names.hasTranslation(key) ? names.get(key) : pretty(path);
		return new Sound(id, name, group(id));
	}

	private static String pretty(String path) {
		String[] parts = path.split("\\.");
		String text = (parts.length > 2 ? parts[parts.length - 2] + " " + parts[parts.length - 1] : parts[parts.length - 1]).replace('_', ' ');
		return text.isEmpty() ? path : Character.toUpperCase(text.charAt(0)) + text.substring(1);
	}
}
