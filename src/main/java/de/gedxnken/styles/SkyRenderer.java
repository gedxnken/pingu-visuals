package de.gedxnken.styles;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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
	/** Was hinter dem Motiv oder über der Wand zu sehen ist. */
	private static final Identifier BACKDROP = Identifier.of("gedxnkenstyles", "sky_backdrop");
	static final String BUILT_IN = "nachthimmel.png";
	private static final int SEGMENTS = 64;
	private static final int ROWS = 32;
	private static final float RADIUS = 50;

	private static boolean loaded;
	private static RenderLayer layer;
	private static RenderLayer wall;
	private static RenderLayer back;
	private static double aspect;
	private static boolean cut;
	private static boolean grounded;
	private static boolean backdrop;
	private static boolean topped;
	private static final RenderLayer[] SIDES = new RenderLayer[SkySides.COUNT];
	/** Je Himmelsrichtung, was dort hängt, oder null; leer, wenn es nur ein Bild gibt. */
	private static Side[] sides = {};
	/** Einstellungen, mit denen zuletzt geladen wurde, und die, die gerade gelten. */
	private static String asked = "";
	private static String seen = "";
	private static long seenAt;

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

	/** Ausgeschnittene Bilder haben hier eine Maske gleichen Namens. */
	static Path mask(String file) {
		return StyleConfig.SKIES.resolve("ausgeschnitten").resolve(file + ".png");
	}

	/** Ob von diesem Bild nur das Motiv zu sehen ist. */
	static boolean cut(String file) {
		return StyleConfig.get().skyCut && Files.exists(mask(file));
	}

	/** Alles, wovon die geladenen Bilder abhängen. */
	private static String stamp() {
		StyleConfig config = StyleConfig.get();
		if (SkySides.active()) {
			StringBuilder stamp = new StringBuilder("vier|" + config.skyBack + "|" + config.skyOther);

			for (String file : SkySides.shown()) {
				stamp.append('|').append(file).append('|').append(!file.isEmpty() && cut(file));
			}

			return config.reflections ? stamp + "|" + config.tune("sky.size") + "|" + config.tune("sky.height") : stamp.toString();
		}

		String stamp = config.skyFile + "|" + cut(config.skyFile) + "|" + config.skyBack + "|" + config.skyOther + "|" + config.skyTop + "|" + config.skyShape;
		// Die Spiegelung am Boden enthält das Motiv fest an seinem Platz.
		return config.reflections ? stamp + "|" + config.skyCount + "|" + config.skyTurn + "|" + config.tune("sky.size") + "|" + config.tune("sky.height") : stamp;
	}

	/** Lädt neu, sobald sich eine Einstellung geändert hat und der Regler kurz stillsteht. */
	private static void follow() {
		long now = System.currentTimeMillis();

		if (now - seenAt < 250) {
			return;
		}

		String stamp = stamp();

		if (stamp.equals(seen) && !stamp.equals(asked)) {
			reload();
		}

		seen = stamp;
		seenAt = now;
	}

	static BufferedImage read(String name) throws IOException {
		Path builtIn = StyleConfig.SKIES.resolve(BUILT_IN);

		if (!Files.exists(builtIn)) {
			ImageIO.write(SkyImage.nightSky(3072), "png", builtIn.toFile());
		}

		Path file = StyleConfig.SKIES.resolve(name);
		BufferedImage image = ImageIO.read((!name.isEmpty() && Files.exists(file) ? file : builtIn).toFile());

		if (image == null) {
			throw new IOException("Kein lesbares Bild: " + name);
		}

		return image;
	}

	/** Panorama für hinter das Motiv; beim Minecraft-Himmel null. */
	static BufferedImage backdrop(BufferedImage source, BufferedImage mask, int kind, String other) throws IOException {
		return switch (kind) {
			case SkyMotif.COLORS -> CutOut.rest(source, mask, 1024);
			case SkyMotif.COLORS_AND_STARS -> CutOut.topped(CutOut.rest(source, mask, 1024), read(BUILT_IN), 2048);
			case SkyMotif.VANILLA -> null;
			case SkyMotif.OTHER -> SkyImage.toPanorama(read(other));
			default -> read(BUILT_IN);
		};
	}

	/** image zählt die geladenen Bilder durch, mehrere Seiten können dasselbe zeigen. */
	private record Side(int image, double aspect, boolean cut, boolean grounded) {
	}

	private static Identifier sideTexture(int image) {
		return Identifier.of("gedxnkenstyles", "sky_side" + image);
	}

	/** Alles, was für einen Himmel auf die Grafikkarte kommt; backdrop und wall können fehlen. */
	private record Images(NativeImage panorama, NativeImage wall, NativeImage backdrop, double aspect, boolean cut, boolean grounded, boolean topped,
			List<NativeImage> pictures, Side[] sides) {
		void close() {
			panorama.close();
			pictures.forEach(NativeImage::close);

			if (wall != null) {
				wall.close();
			}

			if (backdrop != null) {
				backdrop.close();
			}
		}
	}

	private static Images four(String[] files) throws IOException {
		StyleConfig config = StyleConfig.get();
		List<String> names = Stream.of(files).filter(file -> !file.isEmpty()).distinct().toList();
		List<SkySides.Look> looks = new ArrayList<>();

		for (String name : names) {
			looks.add(SkySides.load(name, 2048));
		}

		BufferedImage source = read(names.get(0));
		BufferedImage mask = cut(names.get(0)) ? ImageIO.read(mask(names.get(0)).toFile()) : null;
		BufferedImage behind = backdrop(source, mask, config.skyBack, config.skyOther);
		BufferedImage panorama = CutOut.limited(behind == null ? CutOut.rest(source, mask, 1024) : behind, 2048);
		Side[] result = new Side[files.length];

		for (int i = 0; i < files.length; i++) {
			int at = names.indexOf(files[i]);

			if (at >= 0) {
				SkySides.Look look = looks.get(at);
				result[i] = new Side(at, look.motif().aspect(), look.cut(), look.motif().grounded());
				SkySides.bake(panorama, look, i);
			}
		}

		List<NativeImage> pictures = new ArrayList<>();

		for (SkySides.Look look : looks) {
			pictures.add(toNative(look.image()));
		}

		return new Images(toNative(panorama), null, behind == null ? null : toNative(behind), 1, false, false, false, pictures, result);
	}

	private static Images build(String name, boolean wanted) throws IOException {
		StyleConfig config = StyleConfig.get();
		BufferedImage source = read(name);
		BufferedImage mask = wanted ? ImageIO.read(mask(name).toFile()) : null;
		CutOut.Motif motif = mask == null ? null : CutOut.motif(source, mask);

		if (motif != null) {
			BufferedImage behind = backdrop(source, mask, config.skyBack, config.skyOther);
			BufferedImage panorama = CutOut.limited(behind == null ? CutOut.rest(source, mask, 1024) : behind, 2048);
			SkyMotif.bake(panorama, motif);
			return new Images(toNative(panorama), toNative(motif.image()), behind == null ? null : toNative(behind), motif.aspect(), true, motif.grounded(), false,
					List.of(), new Side[0]);
		}

		BufferedImage panorama = SkyImage.toPanorama(source);
		boolean stars = config.skyTop == 1 && wall(name);
		BufferedImage night = stars ? read(BUILT_IN) : null;
		return new Images(toNative(stars ? CutOut.topped(panorama, night, 2048) : panorama), toNative(SkyImage.flat(source)), stars ? toNative(night) : null,
				(double) source.getWidth() / source.getHeight(), false, false, stars, List.of(), new Side[0]);
	}

	static void reload() {
		String name = StyleConfig.get().skyFile;
		String stamp = stamp();
		boolean wanted = cut(name);
		String[] four = SkySides.active() ? SkySides.shown() : null;
		asked = stamp;
		GedxnkenStyles.WORKER.execute(() -> {
			try {
				Images images = four == null ? build(name, wanted) : four(four);
				GedxnkenStyles.onClientThread(() -> {
					// Ein inzwischen gewähltes anderes Bild nicht überschreiben.
					if (!stamp.equals(asked)) {
						images.close();
						return;
					}

					upload(TEXTURE, images.panorama);

					if (images.wall != null) {
						upload(WALL, images.wall);
					}

					for (int i = 0; i < images.pictures.size(); i++) {
						upload(sideTexture(i), images.pictures.get(i));
					}

					if (images.backdrop != null) {
						upload(BACKDROP, images.backdrop);
					}

					aspect = images.aspect;
					cut = images.cut;
					grounded = images.grounded;
					backdrop = images.backdrop != null;
					topped = images.topped;
					sides = images.sides;
					loaded = true;
				});
			} catch (Exception | OutOfMemoryError e) {
				GedxnkenStyles.LOGGER.warn("Himmel {} nicht geladen", name, e);
				GedxnkenStyles.onClientThread(() -> GedxnkenStyles.message(Lang.t("Himmel") + " \"" + (four == null ? name : String.join(", ", four)) + "\" " + Lang.t("konnte nicht geladen werden.")));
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

		follow();

		if (layer == null) {
			layer = Draw.background("sky", TEXTURE, true);
			wall = Draw.background("sky_wall", WALL, false);
			back = Draw.background("sky_backdrop", BACKDROP, true);
		}

		// Unter Wasser schimmert der Himmel nur durch das Blau.
		double alpha = submersion(MinecraftClient.getInstance()).equals("WATER") ? 0.45 : 1;
		int light = 0x010101 * (int) (255 * Math.min(1, StyleConfig.get().tune("sky.strength")));
		int color = StyleConfig.argb(alpha, light);

		if (backdrop) {
			Draw.paintTextured(back, mesh -> SkyMotif.sphere(mesh, color));
		}

		if (sides.length > 0) {
			for (int i = 0; i < sides.length; i++) {
				Side side = sides[i];

				if (side != null) {
					int direction = i;
					SIDES[side.image] = SIDES[side.image] == null ? Draw.background("sky_side" + side.image, sideTexture(side.image), false) : SIDES[side.image];
					Draw.paintTextured(SIDES[side.image], mesh -> SkySides.mesh(mesh, side.aspect, side.grounded, side.cut, direction, light, alpha));
				}
			}

			return;
		}

		if (cut) {
			Draw.paintTextured(wall, mesh -> SkyMotif.mesh(mesh, aspect, grounded, light, alpha));
			return;
		}

		if (wall(StyleConfig.get().skyFile)) {
			Draw.paintTextured(wall, mesh -> SkyWall.mesh(mesh, aspect, lift(), topped, light, alpha));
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
