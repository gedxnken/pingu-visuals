package de.gedxnken.styles;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Cover zum laufenden Song. Zuerst das Bild, das die Spotify-App selbst liefert; kommt keins, wird
 * nach Künstler und Titel im iTunes-Katalog gesucht.
 */
final class Cover {
	private static final int SIZE = 300;
	private static final long WAIT_MS = 4000;
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
			.followRedirects(HttpClient.Redirect.NORMAL).build();

	private static SpotifyWatcher.Track song;
	private static long since;
	private static boolean requested;
	private static volatile BufferedImage image;

	/** Das Bild in einer Größe; HUD und Esc-Menü brauchen es gleichzeitig verschieden groß. */
	private static final class Fitted {
		Canvas canvas;
		BufferedImage painted;
	}

	private static final Map<Integer, Fitted> FITTED = new HashMap<>();

	private Cover() {
	}

	/** Bei jeder Meldung von Spotify. url ist leer, wenn das System keine Adresse kennt. */
	static synchronized void update(SpotifyWatcher.Track track, String url) {
		if (track == null || !(StyleConfig.get().hudSpotify || StyleConfig.get().pauseMusic)) {
			return;
		}

		if (!track.sameSong(song)) {
			song = track;
			since = System.currentTimeMillis();
			requested = false;
			image = null;
		}

		// Ältere Spotify-Versionen nennen eine Adresse, die es nicht mehr gibt.
		String address = url.trim().replace("https://open.spotify.com/image/", "https://i.scdn.co/image/");
		boolean known = address.startsWith("https://");

		if (image == null && !requested && (known || System.currentTimeMillis() - since > WAIT_MS)) {
			requested = true;
			GedxnkenStyles.WORKER.execute(() -> load(track, known ? address : ""));
		}
	}

	/** Bild direkt aus der Mediensteuerung von Windows. */
	static void local(String base64) {
		try {
			BufferedImage read = read(Base64.getDecoder().decode(base64.trim()));

			synchronized (Cover.class) {
				if (song != null) {
					image = read;
				}
			}
		} catch (IOException | RuntimeException e) {
			GedxnkenStyles.LOGGER.warn("Cover nicht lesbar", e);
		}
	}

	private static void load(SpotifyWatcher.Track track, String url) {
		BufferedImage result = null;

		if (!url.isEmpty()) {
			result = download(url);
		}

		if (result == null) {
			String found = search(track);
			result = found == null ? null : download(found);
		}

		synchronized (Cover.class) {
			// Das Bild aus der App ist genauer und bleibt, falls es inzwischen da ist.
			if (result != null && image == null && track.sameSong(song)) {
				image = result;
			}
		}
	}

	private static BufferedImage download(String url) {
		try {
			return read(get(url));
		} catch (IOException | RuntimeException e) {
			GedxnkenStyles.LOGGER.warn("Cover nicht geladen", e);
			return null;
		}
	}

	private static byte[] get(String url) throws IOException {
		HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15)).build();

		try {
			HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());

			if (response.statusCode() != 200) {
				throw new IOException("HTTP " + response.statusCode());
			}

			return response.body();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("abgebrochen", e);
		}
	}

	private static String search(SpotifyWatcher.Track track) {
		String artist = track.artist().split("[,;]")[0].trim();
		String title = track.title().replaceAll("(?i)\\s+-\\s+.*$|\\s*[(\\[](feat|ft|with|remaster).*$", "").trim();
		String country = Locale.getDefault().getCountry();
		String url = "https://itunes.apple.com/search?entity=song&limit=10&term="
				+ URLEncoder.encode(artist + " " + title, StandardCharsets.UTF_8)
				+ (country.matches("[A-Z]{2}") ? "&country=" + country : "");

		try {
			String json = new String(get(url), StandardCharsets.UTF_8);
			return best(JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("results"), artist, track.durationMs());
		} catch (IOException | RuntimeException e) {
			GedxnkenStyles.LOGGER.warn("Cover nicht gefunden", e);
			return null;
		}
	}

	/** Adresse des besten Treffers. Lieber kein Cover als das falsche: Künstler und Länge müssen passen. */
	static String best(JsonArray results, String artist, long durationMs) {
		String best = null;
		double bestDifference = 8000;

		for (JsonElement element : results) {
			JsonObject entry = element.getAsJsonObject();

			if (!entry.has("artworkUrl100") || !entry.has("artistName")
					|| !entry.get("artistName").getAsString().toLowerCase(Locale.ROOT).contains(artist.toLowerCase(Locale.ROOT))) {
				continue;
			}

			double difference = durationMs > 0 && entry.has("trackTimeMillis")
					? Math.abs(entry.get("trackTimeMillis").getAsDouble() - durationMs) : 4000;

			if (difference < bestDifference) {
				bestDifference = difference;
				best = entry.get("artworkUrl100").getAsString().replace("100x100", "300x300");
			}
		}

		return best;
	}

	private static BufferedImage read(byte[] bytes) throws IOException {
		BufferedImage source = ImageIO.read(new ByteArrayInputStream(bytes));

		if (source == null) {
			throw new IOException("unbekanntes Bildformat");
		}

		return scaled(trimmed(source), SIZE);
	}

	/** Spotify legt unter Windows einen Rand mit Logo um das Cover. In 300 Pixeln sind davon 234 das Bild. */
	static BufferedImage trimmed(BufferedImage source) {
		int size = source.getWidth();

		if (size != source.getHeight() || size < 100 || !plain(source, 0.01, 0.09) || !plain(source, 0.91, 0.99)) {
			int side = Math.min(source.getWidth(), source.getHeight());
			return source.getSubimage((source.getWidth() - side) / 2, (source.getHeight() - side) / 2, side, side);
		}

		int inner = size * 234 / 300;
		return source.getSubimage(size * 33 / 300, 0, inner, inner);
	}

	/** Ob ein senkrechter Streifen neben dem Cover einfarbig oder durchsichtig ist. */
	private static boolean plain(BufferedImage source, double from, double to) {
		int size = source.getWidth();
		int first = source.getRGB((int) (from * size), size / 100);

		for (int x = (int) (from * size); x < to * size; x++) {
			for (int y = size / 100; y < size * 0.76; y++) {
				int pixel = source.getRGB(x, y);

				if (pixel >>> 24 == 0 && first >>> 24 == 0) {
					continue;
				}

				for (int shift = 0; shift <= 24; shift += 8) {
					if (Math.abs((pixel >>> shift & 255) - (first >>> shift & 255)) > 6) {
						return false;
					}
				}
			}
		}

		return true;
	}

	/** Verkleinert in Halbschritten, sonst flimmern feine Details. */
	static BufferedImage scaled(BufferedImage source, int size) {
		BufferedImage current = source;

		while (current.getWidth() != size || current == source) {
			int next = Math.max(size, current.getWidth() / 2);
			BufferedImage smaller = new BufferedImage(next, next, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = smaller.createGraphics();
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g.drawImage(current, 0, 0, next, next, null);
			g.dispose();
			current = smaller;
		}

		return current;
	}

	private static BufferedImage resized(BufferedImage source, int size) {
		if (size <= source.getWidth()) {
			return scaled(source, size);
		}

		BufferedImage larger = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = larger.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.drawImage(source, 0, 0, size, size, null);
		g.dispose();
		return larger;
	}

	/** Gibt false zurück, solange es kein Cover gibt. Nur auf dem Render-Thread. */
	static boolean draw(DrawContext context, int x, int y, int size, int radius) {
		BufferedImage now = image;

		if (now == null) {
			return false;
		}

		int scale = Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());

		if (FITTED.size() > 6) {
			FITTED.values().forEach(old -> old.canvas.close());
			FITTED.clear();
		}

		Fitted fitted = FITTED.computeIfAbsent(size * scale, key -> new Fitted());

		if (fitted.canvas == null) {
			fitted.canvas = new Canvas(size * scale, size * scale, radius * scale);
		}

		if (fitted.painted != now) {
			BufferedImage ready = resized(now, size * scale);
			fitted.canvas.paint((px, py) -> 0xFF000000 | ready.getRGB(px, py));
			fitted.painted = now;
		}

		fitted.canvas.draw(context, x, y, size, size);
		return true;
	}
}
