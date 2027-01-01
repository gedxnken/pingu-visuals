package de.gedxnken.styles;

import java.time.OffsetDateTime;
import java.util.List;

/** Ergebnis einer Abfrage. Reine Daten, ohne Minecraft-Klassen. */
public record PlayerData(String name, String uuid, List<NameEntry> names, List<TextureEntry> skins,
		List<TextureEntry> capes, String namesError, String texturesError) {

	/** changedAt ist null, wenn es der erste Name ist oder kein Datum bekannt ist. */
	public record NameEntry(String name, OffsetDateTime changedAt, boolean accurate) {
	}

	/** kind ist der Typ laut laby.net: SKIN, CAPE oder CLOAK. */
	public record TextureEntry(String kind, String hash, OffsetDateTime firstSeen, OffsetDateTime lastSeen,
			long useCount, boolean slim, boolean active) {
		public boolean isSkin() {
			return kind.equals("SKIN");
		}
	}
}
