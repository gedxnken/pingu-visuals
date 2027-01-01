package de.gedxnken.styles;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.text.object.PlayerTextObjectContents;

/**
 * Der Kopf eines Spielers neben seinem Namen. Gesucht wird beim Zeichnen, darum klappt es auch mit Namensschildern,
 * die ein Server selbst zusammenbaut. Den Kopf selbst zeichnet das Spiel wie einen Buchstaben.
 */
public final class Heads {
	/** So breit sind Kopf und Leerzeichen zusammen in Pixeln der Schrift. */
	private static final int WIDTH = 12;
	private static final int OBJECT = 0xFFFC;
	private static final long REFRESH_MS = 2000;
	private static final int MAX = 4000;

	/** Das Spiel zeichnet gerade die Welt, nicht den Bildschirm. */
	public static boolean world;

	/** Name in Kleinbuchstaben und sein Kopf. Bleibt auch für Spieler, die gegangen sind, damit der Chat sie noch kennt. */
	private static final Map<String, ProfileComponent> KNOWN = new HashMap<>();
	private static long refreshed;

	static final String[] PLACES = {"Ganz vorne", "Vor dem Namen", "Hinter dem Namen", "Ganz hinten"};
	static final int FRONT = 0;
	static final int AFTER = 2;
	static final int BACK = 3;

	/** Stelle des Namens im Text. */
	record Place(int at, String name) {
	}

	private Heads() {
	}

	private static String own() {
		MinecraftClient client = MinecraftClient.getInstance();
		return client.getSession() == null ? "" : client.getSession().getUsername().toLowerCase(Locale.ROOT);
	}

	private static void refresh() {
		MinecraftClient client = MinecraftClient.getInstance();
		long now = System.currentTimeMillis();

		if (now - refreshed < REFRESH_MS || client.getNetworkHandler() == null) {
			return;
		}

		refreshed = now;

		if (KNOWN.size() > MAX) {
			KNOWN.clear();
		}

		for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
			String name = entry.getProfile().name();

			if (name.length() > 2) {
				KNOWN.computeIfAbsent(name.toLowerCase(Locale.ROOT), key -> ProfileComponent.ofStatic(entry.getProfile()));
			}
		}
	}

	/** Der erste bekannte Name als ganzes Wort. own und others sagen, wessen Kopf gezeigt werden darf. */
	static Place find(CharSequence line, Map<String, ?> known, String self, boolean own, boolean others) {
		int start = -1;

		for (int i = 0; i <= line.length(); i++) {
			char c = i < line.length() ? line.charAt(i) : ' ';

			if (c == '_' || c >= '0' && c <= '9' || c >= 'a' && c <= 'z') {
				start = start < 0 ? i : start;
			} else if (start >= 0) {
				int length = i - start;

				if (length > 2 && length < 17) {
					String word = line.subSequence(start, i).toString();

					if ((word.equals(self) ? own : others) && known.containsKey(word)) {
						return new Place(start, word);
					}
				}

				start = -1;
			}
		}

		return null;
	}

	private static Place find(OrderedText text) {
		StyleConfig config = StyleConfig.get();

		if (!world || !config.enabled || !config.heads || !config.headsOwn && !config.headsOthers || text == null) {
			return null;
		}

		refresh();
		StringBuilder line = new StringBuilder(32);
		boolean[] has = {false};
		text.accept((index, style, code) -> {
			has[0] |= code == OBJECT;
			line.append(code < 0xFFFF ? (char) Names.plain(code) : '\uFFFF');
			return true;
		});
		Place place = has[0] ? null : find(line, KNOWN, own(), config.headsOwn, config.headsOthers);
		return place == null ? null : new Place(spot(line, place, config.headsPlace), place.name);
	}

	/** Vor diesen Buchstaben kommt der Kopf; bei den hinteren Plätzen ist es die Stelle dahinter. */
	static int spot(CharSequence line, Place place, int where) {
		if (where == FRONT) {
			int first = 0;

			while (first < place.at && line.charAt(first) == ' ') {
				first++;
			}

			return first;
		} else if (where == AFTER) {
			return place.at + place.name.length();
		} else if (where == BACK) {
			int last = line.length();

			while (last > place.at + place.name.length() && line.charAt(last - 1) == ' ') {
				last--;
			}

			return last;
		}

		return place.at;
	}

	/** Kopf zu einem Namen. Beim eigenen zählt, was im Menü gewählt ist. */
	private static ProfileComponent profile(String name) {
		ProfileComponent chosen = name.equals(own()) ? Skins.profile(StyleConfig.get().headSkin) : Skins.profile(Wardrobe.head(name));
		return chosen == null ? KNOWN.get(name) : chosen;
	}

	/** Namensschilder und Hologramme in der Welt. */
	public static OrderedText add(OrderedText text) {
		Place place = find(text);

		if (place == null) {
			return text;
		}

		Style head = Style.EMPTY.withFont(new StyleSpriteSource.Player(profile(place.name), true));
		boolean behind = StyleConfig.get().headsPlace >= AFTER;
		return visitor -> {
			int[] at = {0};
			boolean all = text.accept((index, style, code) -> {
				if (at[0]++ == place.at && !head(visitor, index, head, behind)) {
					return false;
				}

				return visitor.accept(index, style, code);
			});
			// Ganz am Ende kommt kein Buchstabe mehr, vor den der Kopf könnte.
			return all && (place.at < at[0] || head(visitor, at[0], head, behind));
		};
	}

	private static boolean head(CharacterVisitor visitor, int index, Style head, boolean behind) {
		return behind ? visitor.accept(index, Style.EMPTY, ' ') && visitor.accept(index, head, OBJECT) : visitor.accept(index, head, OBJECT) && visitor.accept(index, Style.EMPTY, ' ');
	}

	/** Um so viel wird der Text breiter, damit er mittig über dem Spieler bleibt. */
	public static int extra(Object text) {
		if (!world) {
			return 0;
		}

		return find(text instanceof Text whole ? whole.asOrderedText() : text instanceof OrderedText ordered ? ordered : null) == null ? 0 : WIDTH;
	}

	/** Im Chat steht der Kopf vor der Zeile. Nur die Anzeige ändert sich, im Log und für andere Mods bleibt alles gleich. */
	public static ChatHudLine chat(ChatHudLine line) {
		StyleConfig config = StyleConfig.get();

		if (!config.enabled || !config.heads || !config.headsChat) {
			return line;
		}

		refresh();
		StringBuilder plain = new StringBuilder();
		line.comp_893().getString().codePoints().forEach(code -> plain.append(code < 0xFFFF ? (char) Names.plain(code) : '\uFFFF'));
		Place place = plain.indexOf("\uFFFC") >= 0 ? null : find(plain, KNOWN, own(), true, true);

		if (place == null) {
			return line;
		}

		Text text = Text.empty().append(Text.object(new PlayerTextObjectContents(profile(place.name), true))).append(" ").append(line.comp_893());
		return new ChatHudLine(line.creationTick(), text, line.comp_915(), line.indicator());
	}

	/** Der eigene Kopf im Menü der Mod. */
	static void menu(DrawContext context, int x, int y, int size) {
		StyleConfig config = StyleConfig.get();
		MinecraftClient client = MinecraftClient.getInstance();

		if (config.heads && config.headsMenu && client.player != null) {
			Theme.colored(context, x - 1, y - 1, x + size + 1, y + size + 1, 3, Theme.accent());
			PlayerSkinDrawer.draw(context, Skins.textures(config.headSkin), x, y, size);
		}
	}
}
