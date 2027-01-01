package de.gedxnken.styles;

import java.io.IOException;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** Zeigt die laufende Zeile des Spotify-Songs am Himmel. */
final class SkyLyrics {
	private static final Identifier TEXTURE = Identifier.of("gedxnkenstyles", "lyrics");
	private static final double RADIUS = 50;
	private static final double ELEVATION = Math.toRadians(27);
	private static final double HALF_WIDTH = 27;
	/** So weit darf man wegschauen, bevor die Schrift mitwandert. */
	private static final double FREE_ANGLE = 25;
	private static final long TITLE_MS = 6000;

	private static PixelFont font;
	private static boolean fontLoaded;
	private static RenderLayer layer;
	private static SpotifyWatcher.Track song;
	private static long songSince;
	private static Lrc lyrics;
	private static String wanted = "";
	private static String shown = "";
	private static long shownSince;
	private static double yaw = Double.NaN;
	private static long lastFrame;

	private SkyLyrics() {
	}

	static void tick() {
		SpotifyWatcher.Track track = StyleConfig.get().lyricsActive() ? SpotifyWatcher.current() : null;

		if (track == null) {
			song = null;
			show("", "");
			return;
		}

		if (!track.sameSong(song)) {
			lyrics = null;
			songSince = System.currentTimeMillis();
			load(track);
		}

		song = track;
		long time = track.now() + StyleConfig.get().lyricsOffsetMs;
		int index = lyrics == null ? -1 : lyrics.indexAt(time);

		if (index >= 0) {
			show(line(index), line(index + 1));
		} else if (lyrics != null || System.currentTimeMillis() - songSince < TITLE_MS) {
			show(track.title(), track.artist());
		} else {
			show("", "");
		}
	}

	private static String line(int index) {
		return index < lyrics.lines().size() ? lyrics.lines().get(index).text() : "";
	}

	private static void load(SpotifyWatcher.Track track) {
		GedxnkenStyles.WORKER.execute(() -> {
			try {
				Lrc result = LyricsApi.fetch(track.artist(), track.title(), track.durationMs());
				GedxnkenStyles.onClientThread(() -> {
					if (track.sameSong(song)) {
						lyrics = result;

						if (result == null) {
							GedxnkenStyles.message(Lang.t("Keine synchronen Lyrics für") + " \"" + track.title() + "\".");
						}
					}
				});
			} catch (Exception e) {
				GedxnkenStyles.LOGGER.warn("Lyrics nicht geladen", e);
			}
		});
	}

	private static void show(String line, String next) {
		StyleConfig config = StyleConfig.get();
		int color = config.rgb("lyrics", 0);
		// Eine neue Farbe zeichnet die Zeile neu, der Regenbogen erst mit der nächsten.
		String key = line.isBlank() ? "" : line + "\n" + next + "\n" + (config.rainbow("lyrics") ? "" : color);

		if (key.equals(wanted)) {
			return;
		}

		wanted = key;

		if (key.isEmpty()) {
			shown = "";
			return;
		}

		GedxnkenStyles.WORKER.execute(() -> {
			try {
				NativeImage image = SkyRenderer.toNative(LyricsImage.render(line, next, color, font()));
				GedxnkenStyles.onClientThread(() -> {
					if (!key.equals(wanted)) {
						image.close();
						return;
					}

					SkyRenderer.upload(TEXTURE, image);
					shown = key;
					shownSince = System.currentTimeMillis();
				});
			} catch (Exception | LinkageError e) {
				GedxnkenStyles.LOGGER.warn("Lyrics nicht gezeichnet", e);
			}
		});
	}

	/** Lädt die Spielschrift einmal; ohne sie zeichnet LyricsImage in der glatten Schrift. */
	static synchronized PixelFont font() {
		if (!fontLoaded) {
			fontLoaded = true;

			try {
				font = PixelFont.load();
			} catch (IOException | RuntimeException e) {
				GedxnkenStyles.LOGGER.warn("Spielschrift nicht geladen", e);
			}
		}

		return font;
	}

	static void render(Vec3d camera) {
		MinecraftClient client = MinecraftClient.getInstance();

		if (shown.isEmpty() || !SkyRenderer.outdoors(client)) {
			return;
		}

		if (layer == null) {
			layer = Draw.background("lyrics", TEXTURE, false);
		}

		follow(client.gameRenderer.getCamera().getYaw());
		double alpha = Math.min(1, (System.currentTimeMillis() - shownSince) / 200.0);
		int color = StyleConfig.argb(alpha, 0xFFFFFF);
		Draw.draw(layer, buffer -> quad(buffer, Math.toRadians(yaw), color));
	}

	/** Zieht die Schrift sanft nach, wenn man sich weit genug wegdreht. */
	private static void follow(double cameraYaw) {
		long now = System.nanoTime();
		double seconds = Math.min(0.1, (now - lastFrame) / 1e9);
		lastFrame = now;

		if (Double.isNaN(yaw)) {
			yaw = cameraYaw;
		}

		double difference = cameraYaw - yaw - 360 * Math.round((cameraYaw - yaw) / 360);
		double excess = Math.abs(difference) - FREE_ANGLE;

		if (excess > 0) {
			yaw += Math.signum(difference) * excess * (1 - Math.exp(-seconds * 4));
		}
	}

	static void quad(BufferBuilder buffer, double yaw, int color) {
		double halfHeight = HALF_WIDTH * LyricsImage.HEIGHT / LyricsImage.WIDTH;
		double sin = Math.sin(yaw);
		double cos = Math.cos(yaw);
		double cx = -sin * Math.cos(ELEVATION) * RADIUS;
		double cy = Math.sin(ELEVATION) * RADIUS;
		double cz = cos * Math.cos(ELEVATION) * RADIUS;

		for (int[] corner : new int[][] {{-1, 1}, {-1, -1}, {1, -1}, {1, 1}}) {
			double right = corner[0] * HALF_WIDTH;
			double up = corner[1] * halfHeight;
			buffer.vertex((float) (cx - cos * right + sin * Math.sin(ELEVATION) * up),
					(float) (cy + Math.cos(ELEVATION) * up),
					(float) (cz - sin * right - cos * Math.sin(ELEVATION) * up))
					.texture(corner[0] < 0 ? 0 : 1, corner[1] > 0 ? 0 : 1).color(color);
		}
	}
}
