package de.gedxnken.styles;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Synchrone Songtexte von lrclib.net. */
final class LyricsApi {
	static String base = "https://lrclib.net";
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
			.followRedirects(HttpClient.Redirect.NORMAL).build();

	private LyricsApi() {
	}

	/** null, wenn es keinen synchronen Text gibt. Blockiert. */
	static Lrc fetch(String artist, String title, long durationMs) throws IOException {
		// Bei mehreren Künstlern steht der Hauptkünstler vorn.
		String mainArtist = artist.split("[,;]")[0].trim();
		Lrc result = search(mainArtist, title, durationMs);

		if (result == null) {
			// Zusätze wie "- Remastered 2011" oder "(feat. ...)" verhindern oft den Treffer.
			String plain = title.replaceAll("(?i)\\s+-\\s+.*$|\\s*[(\\[](feat|ft|with|remaster).*$", "").trim();

			if (!plain.isEmpty() && !plain.equals(title)) {
				result = search(mainArtist, plain, durationMs);
			}
		}

		return result;
	}

	private static Lrc search(String artist, String title, long durationMs) throws IOException {
		String url = base + "/api/search?track_name=" + encode(title) + "&artist_name=" + encode(artist);
		HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
				.header("User-Agent", "GedxnkenStyles/1.0.0 (Minecraft Fabric mod)").build();
		HttpResponse<String> response;

		try {
			response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("abgebrochen", e);
		}

		if (response.statusCode() != 200) {
			throw new IOException("lrclib.net antwortet mit HTTP " + response.statusCode());
		}

		return best(JsonParser.parseString(response.body()).getAsJsonArray(), durationMs);
	}

	/** Treffer mit der ähnlichsten Länge; bei über 8 Sekunden Abweichung passt das Timing nicht. */
	static Lrc best(JsonArray results, long durationMs) {
		Lrc best = null;
		double bestDifference = durationMs > 0 ? 8 : Double.MAX_VALUE;

		for (JsonElement element : results) {
			JsonObject entry = element.getAsJsonObject();
			JsonElement synced = entry.get("syncedLyrics");
			JsonElement duration = entry.get("duration");

			if (synced == null || synced.isJsonNull() || duration == null || duration.isJsonNull()) {
				continue;
			}

			double difference = Math.abs(duration.getAsDouble() - durationMs / 1000.0);

			if (difference < bestDifference) {
				Lrc parsed = Lrc.parse(synced.getAsString());

				if (!parsed.lines().isEmpty()) {
					best = parsed;
					bestDifference = difference;
				}
			}
		}

		return best;
	}

	private static String encode(String text) {
		return URLEncoder.encode(text, StandardCharsets.UTF_8);
	}
}
