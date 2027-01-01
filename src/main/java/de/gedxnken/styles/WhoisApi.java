package de.gedxnken.styles;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/** Alle Netzwerkzugriffe. Diese Methoden blockieren und laufen deshalb nur auf {@link #EXECUTOR}. */
public final class WhoisApi {
	static String mojang = "https://api.mojang.com";
	static String laby = "https://laby.net/api/v3";

	public static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(4, task -> {
		Thread thread = new Thread(task, "whois-worker");
		thread.setDaemon(true);
		return thread;
	});

	private static final HttpClient HTTP = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(10))
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();

	private WhoisApi() {
	}

	/** Fehler mit einem Text, der direkt angezeigt werden kann. */
	public static final class WhoisException extends Exception {
		public WhoisException(String message) {
			super(message);
		}
	}

	public static PlayerData lookup(String input) throws WhoisException {
		if (!input.matches("[A-Za-z0-9_]{1,25}")) {
			throw new WhoisException("\"" + input + "\" " + Lang.t("ist kein gültiger Minecraft-Name."));
		}

		String name;
		String uuid;

		try {
			HttpResponse<byte[]> response = get(mojang + "/users/profiles/minecraft/" + input);

			if (response.statusCode() == 404 || response.statusCode() == 204) {
				throw new WhoisException(Lang.t("Kein Account heißt aktuell") + " \"" + input + "\".");
			}

			JsonObject profile = json(response, "Mojang").getAsJsonObject();
			name = profile.get("name").getAsString();
			uuid = dashed(profile.get("id").getAsString());
		} catch (IOException | RuntimeException e) {
			throw new WhoisException(Lang.t("Mojang-Abfrage fehlgeschlagen:") + " " + describe(e));
		}

		List<PlayerData.NameEntry> names = List.of();
		String namesError = null;

		try {
			names = parseNames(json(get(laby + "/user/" + uuid + "/names"), "laby.net"));
		} catch (IOException | RuntimeException e) {
			namesError = describe(e);
		}

		List<PlayerData.TextureEntry> skins = List.of();
		List<PlayerData.TextureEntry> capes = new ArrayList<>();
		String texturesError = null;

		try {
			JsonElement textures = json(get(laby + "/user/" + uuid + "/textures"), "laby.net");
			skins = parseTextures(textures, "SKIN");
			capes.addAll(parseTextures(textures, "CAPE"));
			capes.addAll(parseTextures(textures, "CLOAK"));
		} catch (IOException | RuntimeException e) {
			texturesError = describe(e);
		}

		return new PlayerData(name, uuid, names, skins, capes, namesError, texturesError);
	}

	/** Lädt eine gerenderte Vorschau als PNG. */
	public static byte[] renderImage(PlayerData.TextureEntry entry, boolean back, int width, int height)
			throws IOException {
		String url = laby + "/render/" + (entry.isSkin() ? "skin" : "cape") + "/" + entry.hash() + ".png?width="
				+ width + "&height=" + height + "&pose=" + (back ? "back" : "front");
		HttpResponse<byte[]> response = get(url);

		if (response.statusCode() != 200) {
			throw new IOException("HTTP " + response.statusCode());
		}

		return response.body();
	}

	/** Neuester Name zuerst; laby.net liefert den ältesten zuerst. */
	static List<PlayerData.NameEntry> parseNames(JsonElement root) {
		List<PlayerData.NameEntry> result = new ArrayList<>();

		for (JsonElement element : root.getAsJsonArray()) {
			JsonObject object = element.getAsJsonObject();
			String name = string(object, "name");
			result.add(new PlayerData.NameEntry(name == null ? "(versteckt)" : name, date(object, "changed_at"),
					bool(object, "accurate")));
		}

		Collections.reverse(result);
		return result;
	}

	/** Aktive Textur zuerst, danach die zuletzt gesehenen. */
	static List<PlayerData.TextureEntry> parseTextures(JsonElement root, String kind) {
		List<PlayerData.TextureEntry> result = new ArrayList<>();

		// Leere Ergebnisse können als [] statt {} kommen.
		if (!root.isJsonObject() || !(root.getAsJsonObject().get(kind) instanceof JsonArray array)) {
			return result;
		}

		for (JsonElement element : array) {
			JsonObject object = element.getAsJsonObject();
			String hash = string(object, "image_hash");

			if (hash == null || !hash.matches("[0-9a-fA-F]{8,64}")) {
				continue;
			}

			JsonElement uses = object.get("use_count");
			result.add(new PlayerData.TextureEntry(kind, hash.toLowerCase(Locale.ROOT), date(object, "first_seen_at"),
					date(object, "last_seen_at"), uses == null || uses.isJsonNull() ? 0 : uses.getAsLong(),
					bool(object, "slim_skin"), bool(object, "active")));
		}

		result.sort(Comparator.comparing((PlayerData.TextureEntry entry) -> !entry.active())
				.thenComparing(PlayerData.TextureEntry::lastSeen, Comparator.nullsLast(Comparator.reverseOrder())));
		return result;
	}

	static String dashed(String id) {
		return id.replace("-", "").replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5");
	}

	private static HttpResponse<byte[]> get(String url) throws IOException {
		HttpRequest request = HttpRequest.newBuilder(URI.create(url))
				.timeout(Duration.ofSeconds(15))
				.header("User-Agent", "pinguvisuals/2 (Minecraft Fabric mod)")
				.build();

		try {
			return HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("abgebrochen", e);
		}
	}

	private static JsonElement json(HttpResponse<byte[]> response, String service) throws IOException {
		int status = response.statusCode();

		if (status == 429) {
			throw new IOException(Lang.t("Zu viele Anfragen, warte kurz:") + " " + service);
		} else if (status == 404) {
			throw new IOException(service + " " + Lang.t("kennt diesen Spieler nicht."));
		} else if (status != 200) {
			throw new IOException(service + ": HTTP " + status);
		}

		return JsonParser.parseString(new String(response.body(), java.nio.charset.StandardCharsets.UTF_8));
	}

	private static String describe(Exception e) {
		if (e instanceof java.net.http.HttpTimeoutException) {
			return Lang.t("Zeitüberschreitung.");
		} else if (e instanceof java.net.ConnectException) {
			return Lang.t("Keine Verbindung.");
		} else if (e instanceof JsonParseException || e instanceof RuntimeException) {
			return Lang.t("Unerwartete Antwort.");
		}

		return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
	}

	private static String string(JsonObject object, String key) {
		JsonElement value = object.get(key);
		return value == null || value.isJsonNull() ? null : value.getAsString();
	}

	private static boolean bool(JsonObject object, String key) {
		JsonElement value = object.get(key);
		return value != null && !value.isJsonNull() && value.getAsBoolean();
	}

	private static OffsetDateTime date(JsonObject object, String key) {
		String value = string(object, key);

		try {
			return value == null ? null : OffsetDateTime.parse(value);
		} catch (DateTimeParseException e) {
			return null;
		}
	}
}
