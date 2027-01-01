# Pingu Visuals (Fabric, Minecraft 1.21.11)

Benötigt Fabric Loader und Fabric API.

Menü: `/pingu` oder Shift rechts. Alle Tasten lassen sich dort oder in den Minecraft-Steuerungseinstellungen ändern.

| Taste | Funktion |
| --- | --- |
| Shift rechts | Menü |
| C | Zoom (halten) |
| H | Alles an/aus |
| K | Item in der Hand oder unter der Maus sperren: Droppen geht dann nur noch mit der Maus aus dem Inventar |
| V | Messer-Animation |
| Pfeil rechts, links, runter | Spotify: weiter, zurück, Pause |

Sprache: im Menü unter „Menü“ umschaltbar. Neue Texte kommen auf Deutsch in den Code und auf Englisch in `english.txt`.

Rechtsklick auf ein Modul öffnet seine Seite mit Vorschau, Farbe und Reglern.

Himmelsbilder (PNG, JPG): `config/gedxnkenstyles/skies`. Panoramen im Format 2:1 passen ohne Verzerrung.

Selbst bauen (Java 21, aktuelles Gradle 9): `gradle build`.

Lyrics: Songtexte von lrclib.net, laufender Song aus der Spotify-App. Unter Windows startet die Mod dafür
`config/gedxnkenstyles/spotify.ps1`, unter Linux wird `playerctl` benötigt.

Cover: Bild aus der Spotify-App. Liefert sie keins, sucht die Mod nach Künstler und Titel im iTunes-Katalog von Apple.

Texture und Sound Styles: Die Auswahl landet als eigenes Pack in `resourcepacks/Pingu Styles`. Den Ordner nicht von Hand ändern, er wird bei jeder Änderung neu geschrieben.

Survival-Version: `survival/` enthält Freecam, das Schlagen durch Pflanzen und den Auto-Schildbruch. Beides gehört nicht in die normale Jar, auf HugoSMP ist
Freecam verboten. Alles geht nur in der eigenen Welt oder mit OP. `gradle build` baut die normale Version.
