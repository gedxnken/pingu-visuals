package de.gedxnken.styles;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/** Eigener Himmel aus einem Bild im Ordner config/gedxnkenstyles/skies. */
final class SkyRenderer {
	static final Identifier TEXTURE = Identifier.of("gedxnkenstyles", "sky");
	/** Dasselbe Bild ohne Verzerrung, für die Wand. TEXTURE bleibt für die Spiegelungen nötig. */
	private static final Identifier WALL = Identifier.of("gedxnkenstyles", "sky_wall");
	static final String BUILT_IN = "nachthimmel.png";
	private static final int SEGMENTS = 64;
	private static final int ROWS = 32;
	private static final float RADIUS = 50;

	private static boolean loaded;
	private static RenderLayer layer;
	private static RenderLayer wall;
	private static double aspect;

	private SkyRenderer() {
	}

	static List<String> files() {
		try (Stream<Path> stream = Files.list(StyleConfig.SKIES)) {
			return stream.map(path -> path.getFileName().toString())
					.filter(name -> name.toLowerCase(Locale.ROOT).matches(".*\\.(png|jpe?g|bmp|gif)")).sorted().toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	static void next() {
		List<String> files = files();

		if (!files.isEmpty()) {
			StyleConfig config = StyleConfig.get();
			config.skyFile = files.get((files.indexOf(config.skyFile) + 1) % files.size());
			config.save();
			reload();
		}
	}

	static void reload() {
		String name = StyleConfig.get().skyFile;
		GedxnkenStyles.WORKER.execute(() -> {
			try {
				Path builtIn = StyleConfig.SKIES.resolve(BUILT_IN);

				if (!Files.exists(builtIn)) {
					ImageIO.write(SkyImage.nightSky(3072), "png", builtIn.toFile());
				}

				Path file = StyleConfig.SKIES.resolve(name);
				BufferedImage source = ImageIO.read((Files.exists(file) ? file : builtIn).toFile());

				if (source == null) {
					throw new IOException("Kein lesbares Bild: " + name);
				}

				NativeImage image = toNative(SkyImage.toPanorama(source));
				double ratio = (double) source.getWidth() / source.getHeight();
				NativeImage flat = toNative(SkyImage.flat(source));
				GedxnkenStyles.onClientThread(() -> {
					// Ein inzwischen gewähltes anderes Bild nicht überschreiben.
					if (!name.equals(StyleConfig.get().skyFile)) {
						image.close();
						flat.close();
						return;
					}

					upload(TEXTURE, image);
					upload(WALL, flat);
					aspect = ratio;
					loaded = true;
				});
			} catch (Exception | OutOfMemoryError e) {
				GedxnkenStyles.LOGGER.warn("Himmel {} nicht geladen", name, e);
				GedxnkenStyles.onClientThread(() -> GedxnkenStyles.message(Lang.t("Himmel") + " \"" + name + "\" " + Lang.t("konnte nicht geladen werden.")));
			}
		});
	}

	static NativeImage toNative(BufferedImage image) throws IOException {
		ByteArrayOutputStream png = new ByteArrayOutputStream();
		ImageIO.write(image, "png", png);
		return NativeImage.read(new ByteArrayInputStream(png.toByteArray()));
	}

	static void upload(Identifier id, NativeImage image) {
		MinecraftClient.getInstance().getTextureManager().registerTexture(id,
				new NativeImageBackedTexture(id::toString, image));
	}

	/** Ob gerade ein eigener Himmel zu sehen ist. */
	static boolean visible() {
		MinecraftClient client = MinecraftClient.getInstance();
		return StyleConfig.get().sky && loaded && outdoors(client);
	}


	/** Nicht im Nether und nicht mit dem Kopf in Lava oder Pulverschnee. */
	static boolean outdoors(MinecraftClient client) {
		return client.world != null && client.world.getRegistryKey() != World.NETHER
				&& !submersion(client).equals("LAVA") && !submersion(client).equals("POWDER_SNOW");
	}

	/** Der mitgelieferte Himmel ist schon für rundum gemacht. */
	static boolean wall(String file) {
		return StyleConfig.get().skyShape == 0 && !file.equals(BUILT_IN);
	}

	private static String submersion(MinecraftClient client) {
		return client.gameRenderer.getCamera().getSubmersionType().name();
	}

	static void render() {
		if (!visible()) {
			return;
		}

		if (layer == null) {
			layer = Draw.background("sky", TEXTURE, true);
			wall = Draw.background("sky_wall", WALL, false);
		}

		// Unter Wasser schimmert der Himmel nur durch das Blau.
		double alpha = submersion(MinecraftClient.getInstance()).equals("WATER") ? 0.45 : 1;
		int light = 0x010101 * (int) (255 * Math.min(1, StyleConfig.get().tune("sky.strength")));
		int color = StyleConfig.argb(alpha, light);

		if (wall(StyleConfig.get().skyFile)) {
			Draw.paintTextured(wall, mesh -> SkyWall.mesh(mesh, aspect, lift(), light, alpha));
			return;
		}

		Draw.draw(layer, buffer -> {
			for (int row = 0; row < ROWS; row++) {
				for (int segment = 0; segment < SEGMENTS; segment++) {
					vertex(buffer, segment, row, color);
					vertex(buffer, segment, row + 1, color);
					vertex(buffer, segment + 1, row + 1, color);
					vertex(buffer, segment + 1, row, color);
				}
			}
		});
	}

	/** Wie weit das Bild nach oben geschoben ist, als Teil seiner Höhe. */
	static double lift() {
		return (StyleConfig.get().tune("sky.height") - 1) * 0.6;
	}

	private static void vertex(BufferBuilder buffer, int segment, int row, int color) {
		float u = (float) segment / SEGMENTS;
		float v = (float) row / ROWS;
		double theta = v * Math.PI;
		double phi = u * 2 * Math.PI;
		buffer.vertex((float) (Math.sin(theta) * Math.cos(phi)) * RADIUS, (float) Math.cos(theta) * RADIUS,
				(float) (Math.sin(theta) * Math.sin(phi)) * RADIUS).texture(u, v).color(color);
	}
}
