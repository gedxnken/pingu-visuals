package de.gedxnken.styles;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

/**
 * Merkt sich die Belegung der eigenen Tasten selbst. Manche Clients laden beim Start ihre eigene, alte Kopie aller Tasten
 * und machen damit Änderungen wieder rückgängig.
 */
final class Keys {
	private static final Map<String, KeyBinding> ALL = new LinkedHashMap<>();
	private static boolean applied;

	private Keys() {
	}

	static KeyBinding add(String name, KeyBinding key) {
		ALL.put(name, key);
		return key;
	}

	/** Jeden Tick: Beim ersten Mal und ohne offene Seite gilt die gemerkte Belegung, auf einer offenen Seite die neue. */
	static void tick(MinecraftClient client) {
		Screen screen = client.currentScreen;
		boolean adopt = applied && screen != null && !(screen instanceof TitleScreen);
		applied = true;

		if (adopt) {
			store();
		} else {
			restore();
		}
	}

	/** Übernimmt, was gerade eingestellt ist. */
	static void store() {
		TreeMap<String, String> saved = StyleConfig.get().keys;
		boolean changed = false;

		for (Map.Entry<String, KeyBinding> entry : ALL.entrySet()) {
			String now = entry.getValue().getBoundKeyTranslationKey();
			changed |= !now.equals(saved.put(entry.getKey(), now));
		}

		if (changed) {
			StyleConfig.get().save();
		}
	}

	private static void restore() {
		TreeMap<String, String> saved = StyleConfig.get().keys;
		boolean changed = false;

		for (Map.Entry<String, KeyBinding> entry : ALL.entrySet()) {
			KeyBinding key = entry.getValue();
			String wanted = saved.putIfAbsent(entry.getKey(), key.getBoundKeyTranslationKey());

			if (wanted != null && !wanted.equals(key.getBoundKeyTranslationKey())) {
				try {
					key.setBoundKey(InputUtil.fromTranslationKey(wanted));
					changed = true;
				} catch (IllegalArgumentException e) {
					GedxnkenStyles.LOGGER.warn("Unbekannte Taste " + wanted, e);
					saved.put(entry.getKey(), key.getBoundKeyTranslationKey());
				}
			}
		}

		if (changed) {
			KeyBinding.updateKeysByCode();
		}
	}
}
