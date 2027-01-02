package de.gedxnken.styles;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;

import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Was die Vorschau zu jedem Modul zeigt. */
final class Scenes {
	private static final Vec3d ORIGIN = new Vec3d(0, 0, 0);
	private static final int SKY_TOP = 0x0B1024;
	private static final int SKY_BOTTOM = 0x24345C;
	private static final int DAY_TOP = 0x2B3140;
	private static final int DAY_BOTTOM = 0x414A5C;
	/** Fertig verkleinerte Bilder; ein leeres Bild heißt "wird geladen". */
	private static final Map<String, BufferedImage> IMAGES = new ConcurrentHashMap<>();
	/** Motive, die unten aus ihrem Bild ragen. */
	private static final Map<String, Boolean> GROUNDED = new ConcurrentHashMap<>();
	private static final BufferedImage LOADING = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);

	private static BufferedImage wingTexture;
	private static BufferedImage plainSkin;
	private static final BlockFrame FRAME = new BlockFrame();

	private Scenes() {
	}

	static void clear() {
		IMAGES.clear();
	}

	/** variant ist die Nummer der Möglichkeit, bei Himmelsbildern gilt file. */
	static void draw(Raster out, String module, int variant, String file, double time) {
		switch (module) {
			case "aura" -> aura(out, variant, time);
			case "backbling" -> backbling(out, variant, time);
			case Minis.MODULE -> minis(out, variant, time);
			case Wings.PLAIN, Wings.SPECIAL -> wings(out, module, variant, time);
			case CleanFont.MODULE -> font(out, file);
			case Names.MODULE -> {
				out.clear(DAY_TOP, DAY_BOTTOM);
				over(out, Names.sample(variant, out.width, out.height, time));
			}
			case ElytraFirst.MODULE -> wanted(out, null, time);
			case Aim.MODULE -> aim(out, null, time);
			case HitColor.MODULE -> hit(out, time);
			case Crosshair.MODULE -> crosshair(out, variant);
			case "hitboxPlayer", "hitboxMob", "hitboxCrystal", "hitboxItem", "hitboxOther" -> hitbox(out, module, variant, time);
			case Morphs.MODULE -> morph(out, variant, time);
			case TotemPop.GHOST -> ghost(out, variant, time);
			case TotemPop.PARTICLES -> pop(out, variant, time);
			case "halo", "orbs", "trail" -> player(out, module, time);
			case "outline" -> {
				// Ohne Boden: Nur die Figur soll einen Rand bekommen.
				out.clear(DAY_TOP, DAY_BOTTOM);
				out.camera(26, 12, 0);
				out.solid(mesh -> figure(mesh, new Matrix4f().translate(0, -1.92f, -4.6f).rotateY((float) Math.sin(time * 0.7) * 0.5f)));
				out.outline(edge(variant), 100, StyleConfig.get().rgb("outline", 0));
			}
			case "itemOutline" -> {
				out.clear(DAY_TOP, DAY_BOTTOM);
				out.camera(30, 14, 0);
				out.solid(mesh -> item(mesh, new Matrix4f().translate(0, (float) (-0.78 + Math.sin(time * 2) * 0.06), -3)
						.rotateY((float) time)));
				out.outline(edge(StyleConfig.get().outlineStyle), 100, StyleConfig.get().outlineRgb("itemOutline"));
			}
			case "jumpRings" -> {
				ground(out, 32, 48, 2.6, -4.2);
				double age = time % 1.7 / 1.1;

				if (age < 1) {
					out.glow(mesh -> StyleConfig.with("jumpRings", () -> StyleEffects.jumpRing(mesh, 0, -2.57, -4.2, age)));
				}
			}
			case "landingWave" -> {
				ground(out, 28, 55, 2.8, -5);
				double age = time % 1.6 / 0.9;

				if (age < 1) {
					out.glow(mesh -> StyleConfig.with("landingWave", () -> Visuals.wave(mesh, 0, -2.8, -5, 3.2, age)));
				}
			}
			case "jumpBlocks" -> jumpBlocks(out, time);
			case "hitSparks" -> hitSparks(out, time);
			case "blockGlow" -> blockGlow(out, time);
			case "filter" -> filter(out, variant, time);
			case "grid" -> {
				ground(out, 20, 65, 2.5, -7);
				out.glow(mesh -> StyleConfig.with("grid",
						() -> Visuals.grid(mesh, ORIGIN, new Vec3d(0, 0, -7), time, surfaces(-2.5, 14, -22))));
			}
			case "rain" -> {
				ground(out, 4, 65, 2.5, -7);
				out.glow(mesh -> StyleConfig.with("rain", () -> Visuals.rain(mesh, ORIGIN, time, surfaces(-2.5, 10, -18))));
			}
			case "nebula" -> {
				out.clear(SKY_TOP, SKY_BOTTOM);
				out.camera(70, -32, time * 3);
				out.glow(mesh -> StyleConfig.with("nebula", () -> Shapes.mesh(mesh, ORIGIN, time)));
			}
			case "planet" -> {
				out.clear(SKY_TOP, SKY_BOTTOM);
				out.camera(38, -32, 230);
				out.sky(true, SkyEffects::behindPlanet);
				out.sky(false, SkyEffects::sphere);
				out.sky(true, mesh -> SkyEffects.ring(mesh, true));
			}
			case "aurora" -> {
				out.clear(0x04060F, 0x0E1730);
				out.camera(75, -25, 238);
				out.sky(true, mesh -> SkyEffects.aurora(mesh, time * 3));
			}
			case "shootingStars" -> {
				out.clear(SKY_TOP, SKY_BOTTOM);
				stars(out);
				out.camera(62, -8, 0);
				out.glow(mesh -> StyleConfig.with("shootingStars", () -> SkyEffects.star(mesh, time % 1.5 / 0.9)));
			}
			case "butterfly" -> butterfly(out, variant, time);
			case "reflections" -> reflections(out, time);
			case "sky" -> {
				if (SkyRenderer.cut(file)) {
					motif(out, file, time);
				} else if (SkyRenderer.wall(file)) {
					wall(out, load("sky/" + file, () -> readSky(file)), time);
				} else {
					image(out, "sky/" + file, () -> readSky(file));
				}

				double light = Math.min(1, StyleConfig.get().tune("sky.strength"));

				for (int i = 0; i < out.color.length; i++) {
					out.color[i] *= (float) light;
				}
			}
			case "lyrics" -> {
				int color = StyleConfig.get().rgb("lyrics", 0);
				// Beim Regenbogen nicht für jeden Farbton ein neues Bild rechnen.
				String key = "lyrics/" + StyleConfig.get().language + (StyleConfig.get().rainbow("lyrics") ? "rainbow" : color);
				out.clear(SKY_TOP, SKY_BOTTOM);
				stars(out);
				image(out, key, () -> LyricsImage.render(Lang.t("So sieht der Songtext am Himmel aus"), Lang.t("und das ist die nächste Zeile"),
						color, SkyLyrics.font()));
			}
			default -> {
				if (module.startsWith(Aim.GROUP)) {
					aim(out, module.substring(Aim.GROUP.length()), time);
				} else if (module.startsWith(ElytraFirst.ITEM)) {
					wanted(out, module.substring(ElytraFirst.ITEM.length()), time);
				} else {
					out.clear(DAY_TOP, DAY_BOTTOM);
				}
			}
		}
	}

	private static PostEffects.Edge edge(int style) {
		return PostEffects.edge(style, StyleConfig.get().outlineThickness, StyleConfig.get().outlineNeon);
	}

	/** Der umrandete Block steht zum Teil hinter einem anderen, damit man das Durchscheinen sieht. */
	private static void blockGlow(Raster out, double time) {
		out.clear(DAY_TOP, DAY_BOTTOM);
		out.camera(46, 26, 32);
		double x = 1.05;
		double y = -1.9;
		double z = -3;
		out.solid(mesh -> {
			block(mesh, x, y, z, 1, 0x7D7F86);
			block(mesh, x + 1, y, z, 1, 0x5F7F4A);
			block(mesh, x, y, z + 1, 0.999, 0x6B4A33);
		});
		// Wechselt hin und her, damit man das Gleiten sieht.
		boolean moved = time % 3 >= 1.5;
		double[] target = moved ? new double[] {x + 1, y, z, x + 2, y + 1, z + 1} : new double[] {x, y, z, x + 1, y + 1, z + 1};
		FRAME.update(target, System.currentTimeMillis(), StyleConfig.get().blockGlide);
		boolean neon = StyleConfig.get().blockNeon;
		out.sky(neon, mesh -> Visuals.frame(mesh, FRAME, ORIGIN, time, StyleConfig.get().blockGlowThrough / 100.0));
		Consumer<Mesh> frame = mesh -> Visuals.frame(mesh, FRAME, ORIGIN, time, 1);

		if (neon) {
			out.glow(frame);
		} else {
			out.flat(frame);
		}
	}

	/** Kleine Landschaft bei Tag; darauf liegen Filter, Sättigung und Kontrast. */
	private static void filter(Raster out, int variant, double time) {
		out.clear(0x6FA0E8, 0xBFD8F5);
		out.camera(50, 14, 18 + 5 * Math.sin(time * 0.4));
		out.solid(mesh -> {
			for (int x = -14; x < 18; x++) {
				for (int z = -20; z < 2; z++) {
					boolean water = x < -1;
					tile(mesh, x, -2.2, z, water ? (x + z & 1) == 0 ? 0x3C68C8 : 0x3862BE : (x + z & 1) == 0 ? 0x6DA046 : 0x659741);
				}
			}

			for (int i = 0; i < 4; i++) {
				block(mesh, 4, -2.2 + i, -8, 1, 0x6E5433);
			}

			block(mesh, 2.8, 0.9, -9.2, 3.4, 0x4C8A2E);
			block(mesh, 0, -2.2, -6.5, 1, 0xC2413A);
			block(mesh, 1, -2.2, -6.9, 1, 0xE0B23C);
			figure(mesh, new Matrix4f().translate(2.1f, -2.2f, -4.8f).rotateY(0.3f));
		});
		StyleConfig config = StyleConfig.get();
		out.grade(PostEffects.grade(variant));

		if (config.saturation != 100 || config.contrast != 100) {
			out.grade(new PostEffects.Grade(config.saturation / 100.0, 0, config.contrast / 100.0, 1, 0));
		}
	}

	/** Schachbrett aus Gras vor der Kamera, height unter ihr. */
	private static void ground(Raster out, double pitch, double fov, double height, double middle) {
		out.clear(DAY_TOP, DAY_BOTTOM);
		out.camera(fov, pitch, 0);
		out.solid(mesh -> {
			for (int x = -14; x < 14; x++) {
				for (int z = -16; z < 6; z++) {
					tile(mesh, x, -height, middle + z, (x + z & 1) == 0 ? 0x3F5A38 : 0x476340);
				}
			}
		});
	}

	private static void tile(Mesh mesh, double x, double y, double z, int rgb) {
		int color = 0xFF000000 | rgb;
		mesh.add((float) x, (float) y, (float) z, color);
		mesh.add((float) x, (float) y, (float) z + 1, color);
		mesh.add((float) x + 1, (float) y, (float) z + 1, color);
		mesh.add((float) x + 1, (float) y, (float) z, color);
	}

	private static void block(Mesh mesh, double x, double y, double z, double size, int rgb) {
		new ModelPart(mesh, new Matrix4f().translate((float) x, (float) y, (float) z), new Matrix4f(), 1).box(0, 0, 0,
				(float) size, (float) size, (float) size, rgb);
	}

	/** Schlichte Spielerfigur, Ursprung an den Füßen, Blick zur Kamera. */
	private static void figure(Mesh mesh, Matrix4f base) {
		ModelPart part = new ModelPart(mesh, base, new Matrix4f(), 1);
		part.box(-0.235f, 0, -0.12f, 0, 0.70f, 0.12f, 0x3A4668);
		part.box(0, 0, -0.12f, 0.235f, 0.70f, 0.12f, 0x35405F);
		part.box(-0.235f, 0.70f, -0.12f, 0.235f, 1.40f, 0.12f, 0x66789C);
		part.box(-0.47f, 0.70f, -0.12f, -0.235f, 1.40f, 0.12f, 0x5A6B8E);
		part.box(0.235f, 0.70f, -0.12f, 0.47f, 1.40f, 0.12f, 0x5A6B8E);
		part.box(-0.235f, 1.40f, -0.235f, 0.235f, 1.87f, 0.235f, 0xB08468);
		part.box(-0.245f, 1.70f, -0.245f, 0.245f, 1.88f, 0.245f, 0x4A3428);
		part.box(-0.15f, 1.58f, 0.235f, -0.05f, 1.64f, 0.24f, 0x22252C);
		part.box(0.05f, 1.58f, 0.235f, 0.15f, 1.64f, 0.24f, 0x22252C);
	}

	/** Ein liegendes Schwert aus kleinen Würfeln, wie die Item-Bilder im Spiel. */
	private static void item(Mesh mesh, Matrix4f base) {
		ModelPart part = new ModelPart(mesh, base, new Matrix4f().scale(0.075f).translate(-6.5f, -6.5f, -0.5f), 1);

		for (int i = 0; i < 13; i++) {
			int color = i < 3 ? 0x7A5233 : i == 3 ? 0x2C6F69 : 0x6FE3D8;
			part.box(i, i, 0, i + 1, i + 1, 1, color);

			if (i > 3) {
				part.box(i - 1, i, 0, i, i + 1, 1, 0xA8F5EE);
				part.box(i, i - 1, 0, i + 1, i, 1, 0x3FA79E);
			}
		}

		for (int side = 1; side < 3; side++) {
			part.box(3 - side, 3 + side, 0, 4 - side, 4 + side, 1, 0x2C6F69);
			part.box(3 + side, 3 - side, 0, 4 + side, 4 - side, 1, 0x2C6F69);
		}
	}

	/** id ist das einzelne Item oder null für die allgemeine Einstellung. */
	private static void wanted(Raster out, String id, double time) {
		StyleConfig config = StyleConfig.get();
		double x = id == null ? 1.5 : 0;
		double y = -1.15 + Math.sin(time * 2) * 0.05;
		int color = id == null ? config.rgb(ElytraFirst.MODULE, 0) : ElytraFirst.color(id);
		double height = id == null ? config.wantedHeight : ElytraFirst.height(id);
		double width = (id == null ? config.wantedWidth : ElytraFirst.width(id)) / 100.0;
		// Weiter weg und flacher, damit man auch einen hohen Strahl noch als Ganzes sieht.
		ground(out, 4, 50, 1.5, -7);
		out.solid(mesh -> item(mesh, new Matrix4f().translate((float) x, (float) y, -6).rotateY((float) time).scale(0.7f)));

		if (id == null ? config.wantedBeam : ElytraFirst.beam(id)) {
			out.glow(mesh -> ElytraFirst.beam(mesh, x, -1.4, -6, height * 0.55, width, 0.8, color));
		}

		if (config.wantedRing) {
			out.glow(mesh -> StyleConfig.with(id == null ? ElytraFirst.MODULE : ElytraFirst.ITEM + id, () -> StyleEffects.flatRing(mesh, x, -1.48, -6, 0.5, 0.02, 0.18, 1)));
		}
	}

	private static void font(Raster out, String name) {
		out.clear(0x2A2F3B, 0x1B1E26);
		// Der Text steht still, darum reicht ein Bild je Schrift, Größe und Kachel.
		String key = "font/" + name + "/" + out.width + "/" + StyleConfig.get().tune("font.size");
		BufferedImage image = IMAGES.computeIfAbsent(key, id -> CleanFont.sample(name, out.width, out.height));
		over(out, image);
	}

	private static void over(Raster out, BufferedImage image) {
		for (int i = 0; i < out.width * out.height; i++) {
			int argb = image.getRGB(i % out.width, i / out.width);
			float alpha = (argb >>> 24) / 255f;

			for (int channel = 0; channel < 3; channel++) {
				out.color[i * 3 + channel] = out.color[i * 3 + channel] * (1 - alpha) + (argb >> 16 - channel * 8 & 255) / 255f * alpha;
			}
		}
	}

	private static void hitbox(Raster out, String module, int variant, double time) {
		boolean small = module.equals("hitboxItem") || module.equals("hitboxOther");
		double turn = Math.sin(time * 0.6) * 0.7;
		double depth = small ? -2.2 : module.equals("hitboxCrystal") ? -7.5 : module.equals("hitboxMob") ? -3.6 : -4.7;
		double floor = small ? -0.75 : module.equals("hitboxCrystal") ? -2 : module.equals("hitboxMob") ? -0.95 : -1.45;
		out.clear(DAY_TOP, DAY_BOTTOM);
		out.camera(34, small ? 13 : 6, 0);
		out.solid(mesh -> {
			for (int x = -6; x < 6; x++) {
				for (int z = -12; z < 3; z++) {
					tile(mesh, x, floor, z, (x + z & 1) == 0 ? 0x3F5A38 : 0x476340);
				}
			}

			Matrix4f place = new Matrix4f().translate(0, (float) floor, (float) depth).rotateY((float) turn);

			entity(mesh, module, place, time);
		});
		double[] size = switch (module) {
			case "hitboxItem" -> new double[] {0.25, 0.25, 0};
			case "hitboxOther" -> new double[] {0.5, 0.5, 0};
			case "hitboxCrystal" -> new double[] {2, 2, 0};
			case "hitboxMob" -> new double[] {0.9, 0.9, 0.76};
			default -> new double[] {0.6, 1.8, 1.62};
		};
		double grow = module.equals("hitboxItem") ? 1.6 : 1;
		double half = size[0] / 2 * grow;
		double[] low = {-half, floor, depth - half};
		double[] high = {half, floor + size[1] * grow, depth + half};
		Hitboxes.Settings settings = Hitboxes.settings(Hitboxes.group(module));
		Vec3d look = settings.look && size[2] > 0 ? new Vec3d(Math.sin(turn), 0, Math.cos(turn)) : null;
		int color = StyleConfig.get().rgb(module, 0);
		out.flat(mesh -> Hitboxes.box(mesh, low, high, settings, variant, color, settings.eyes && size[2] > 0 ? floor + size[2] : Double.NaN, look, false));
	}

	/** Beispiel für eine Art von Wesen, Ursprung an den Füßen. */
	private static void entity(Mesh mesh, String module, Matrix4f place, double time) {
		switch (module) {
			case "hitboxItem" -> item(mesh, place.translate(0, 0.22f, 0).scale(0.4f));
			case "hitboxCrystal" -> {
				new ModelPart(mesh, new Matrix4f(place), new Matrix4f(), 1).box(-0.5f, 0, -0.5f, 0.5f, 0.2f, 0.5f, 0x3B3745);
				new ModelPart(mesh, place.translate(0, 1.05f, 0).rotateY((float) time).rotateX(0.8f).rotateZ(0.8f), new Matrix4f(), 1).box(-0.35f, -0.35f, -0.35f, 0.35f, 0.35f, 0.35f,
						0xD9A6F0);
			}
			case "hitboxOther" -> {
				ModelPart arrow = new ModelPart(mesh, place.translate(0, 0.25f, 0), new Matrix4f(), 1);
				arrow.box(-0.02f, -0.02f, -0.28f, 0.02f, 0.02f, 0.2f, 0x8A6A45);
				arrow.box(-0.05f, -0.05f, 0.2f, 0.05f, 0.05f, 0.28f, 0xB8BDC6);
				arrow.box(-0.07f, -0.01f, -0.3f, 0.07f, 0.01f, -0.18f, 0xE6E6E6);
			}
			case "hitboxMob" -> pig(mesh, place);
			default -> figure(mesh, place);
		}
	}

	/** Immer kurz ohne und dann mit Farbe, damit man den Unterschied sieht. group ist null, wenn alle Arten reihum drankommen. */
	private static void aim(Raster out, String group, double time) {
		StyleConfig config = StyleConfig.get();
		int turn = (int) (time / 2.4);
		String kind = group != null ? group : List.of("hitboxPlayer", "hitboxMob", "hitboxCrystal").get(turn % 3);
		boolean small = kind.equals("hitboxItem") || kind.equals("hitboxOther");
		out.clear(DAY_TOP, DAY_BOTTOM);
		out.camera(30, 6, 0);
		double depth = small ? -2 : kind.equals("hitboxMob") ? -3.4 : -4.6;
		double floor = small ? -0.45 : kind.equals("hitboxMob") ? -0.85 : kind.equals("hitboxCrystal") ? -1.35 : -1.42;
		out.solid(mesh -> entity(mesh, kind, new Matrix4f().translate(0, (float) floor, (float) depth).rotateY((float) Math.sin(time * 0.7) * 0.6f), time));

		if (time % 2.4 > 0.6) {
			PostEffects.Edge edge = edge(config.outlineStyle);
			out.outline(new PostEffects.Edge(config.aimEdge ? edge.thickness() : -1, config.aimEdge ? edge.glow() : 0, config.aimStrength / (double) Aim.LEVELS, edge.reach(), edge.strength(), edge.softness()), 100,
					config.rgb(Aim.GROUP + kind, 0));
		}
	}

	private static void hit(Raster out, double time) {
		StyleConfig config = StyleConfig.get();
		out.clear(DAY_TOP, DAY_BOTTOM);
		out.camera(30, 6, 0);
		out.solid(mesh -> entity(mesh, "hitboxPlayer", new Matrix4f().translate(0, -1.42f, -4.6f).rotateY((float) Math.sin(time * 0.7) * 0.6f), time));

		// Ein Treffer färbt eine halbe Sekunde lang, wie im Spiel.
		if (time % 1.2 < 0.5) {
			out.outline(new PostEffects.Edge(-1, 0, config.hitStrength / (double) HitColor.LEVELS, 1, 1, 1), 100, config.rgb(HitColor.MODULE, 0));
		}
	}

	private static void crosshair(Raster out, int shape) {
		StyleConfig config = StyleConfig.get();
		out.clear(DAY_TOP, DAY_BOTTOM);
		int rgb = config.rgb(Crosshair.MODULE, 0);

		if (shape == Crosshair.OWN) {
			int scale = config.crosshairScale;
			int half = (Crosshair.GRID * scale) / 2;

			for (int i = 0; i < (Crosshair.GRID + 2) * (Crosshair.GRID + 2); i++) {
				int px = i % (Crosshair.GRID + 2) - 1;
				int py = i / (Crosshair.GRID + 2) - 1;
				int argb = Crosshair.pixel(Crosshair.own(), px, py, config.crosshairEdge, false);

				if (argb != 0) {
					fill(out, new Crosshair.Box(px * scale - half, py * scale - half, (px + 1) * scale - half, (py + 1) * scale - half), 0, argb);
				}
			}

			return;
		}

		List<Crosshair.Box> boxes = Crosshair.boxes(shape, config.crosshairSize, config.crosshairThickness, config.crosshairGap);

		if (config.crosshairEdge) {
			boxes.forEach(box -> fill(out, box, 1, 0x0B0D12));
		}

		boxes.forEach(box -> fill(out, box, 0, rgb));
	}

	private static void fill(Raster out, Crosshair.Box box, int grow, int rgb) {
		for (int y = Math.max(0, out.height / 2 + box.top() - grow); y < Math.min(out.height, out.height / 2 + box.bottom() + grow); y++) {
			for (int x = Math.max(0, out.width / 2 + box.left() - grow); x < Math.min(out.width, out.width / 2 + box.right() + grow); x++) {
				out.set(x, y, (rgb >> 16 & 255) / 255.0, (rgb >> 8 & 255) / 255.0, (rgb & 255) / 255.0);
			}
		}
	}

	private static void pig(Mesh mesh, Matrix4f base) {
		ModelPart part = new ModelPart(mesh, base, new Matrix4f(), 1);

		for (int side = 0; side < 4; side++) {
			float x = side % 2 == 0 ? -0.28f : 0.06f;
			float z = side < 2 ? -0.42f : 0.2f;
			part.box(x, 0, z, x + 0.22f, 0.35f, z + 0.22f, 0xD98C90);
		}

		part.box(-0.3f, 0.33f, -0.48f, 0.3f, 0.82f, 0.48f, 0xEFA3A6);
		part.box(-0.25f, 0.45f, 0.4f, 0.25f, 0.95f, 0.85f, 0xF0ABAE);
		part.box(-0.12f, 0.52f, 0.85f, 0.12f, 0.7f, 0.92f, 0xD98086);
		part.box(-0.2f, 0.74f, 0.85f, -0.1f, 0.81f, 0.86f, 0x22252C);
		part.box(0.1f, 0.74f, 0.85f, 0.2f, 0.81f, 0.86f, 0x22252C);
	}

	private static void aura(Raster out, int variant, double time) {
		ground(out, 18, 34, 2.35, -4.4);
		out.solid(mesh -> figure(mesh, new Matrix4f().translate(0, -2.35f, -4.4f)));
		out.glow(mesh -> StyleConfig.with("aura", () -> Aura.mesh(mesh, 0, -2.35, -4.4, variant, 1.8, time)));
	}

	private static void backbling(Raster out, int variant, double time) {
		ground(out, 9, 36, 1.85, -3.9);
		// Der Rücken zeigt zur Kamera und dreht sich hin und her.
		Matrix4f base = new Matrix4f().translate(0, -1.85f, -3.9f).rotateY((float) Math.sin(time * 0.8) * 0.7f);
		out.solid(mesh -> {
			figure(mesh, new Matrix4f(base).rotateY((float) Math.PI));
			Backbling.mesh(mesh, new Matrix4f(base).translate(0, 1.18f, 0.135f), variant, 1,
					StyleConfig.get().rgb("backbling", 0), time);
		});
	}

	/** Langsamer Rundblick auf die Wand, zwischendurch nach oben. */
	private static void wall(Raster out, BufferedImage image, double time) {
		out.clear(DAY_TOP, DAY_BOTTOM);

		if (image == LOADING) {
			return;
		}

		out.camera(68, -22 - 22 * Math.sin(time * 0.35), Math.sin(time * 0.22) * 50);
		boolean stars = StyleConfig.get().skyTop == 1;

		if (stars) {
			BufferedImage night = load("sky/" + SkyRenderer.BUILT_IN, () -> readSky(SkyRenderer.BUILT_IN));

			if (night != LOADING) {
				out.texture(night);
				out.sky(false, mesh -> SkyMotif.sphere(mesh, 0xFFFFFFFF));
			}
		}

		out.texture(image);
		out.sky(false, mesh -> SkyWall.mesh(mesh, (double) image.getWidth() / image.getHeight(), SkyRenderer.lift(), stars, 0xFFFFFF, 1));
		out.texture(null);
	}

	/** Freigestelltes Motiv vor seinem Hintergrund. */
	private static void motif(Raster out, String file, double time) {
		StyleConfig config = StyleConfig.get();
		int kind = config.skyBack;
		String other = config.skyOther;
		BufferedImage back = kind == SkyMotif.VANILLA ? null : load("back/" + kind + "/" + (kind == SkyMotif.OTHER ? other : "") + "/" + file,
				() -> SkyRenderer.backdrop(readSky(file), ImageIO.read(SkyRenderer.mask(file).toFile()), kind, other));
		BufferedImage image = load("motif/" + file, () -> {
			CutOut.Motif motif = CutOut.motif(readSky(file), ImageIO.read(SkyRenderer.mask(file).toFile()));

			if (motif == null) {
				return null;
			}

			GROUNDED.put(file, motif.grounded());
			return motif.image();
		});
		boolean grounded = GROUNDED.getOrDefault(file, true);
		out.clear(DAY_TOP, DAY_BOTTOM);
		out.camera(78, -22, config.skyTurn - 180 + Math.sin(time * 0.3) * 14);

		if (back != null && back != LOADING) {
			out.texture(back);
			out.sky(false, mesh -> SkyMotif.sphere(mesh, 0xFFFFFFFF));
		}

		if (image != LOADING) {
			out.texture(image);
			out.sky(false, mesh -> SkyMotif.mesh(mesh, (double) image.getWidth() / image.getHeight(), grounded, 0xFFFFFF, 1));
		}

		out.texture(null);
	}

	private static void minis(Raster out, int variant, double time) {
		StyleConfig config = StyleConfig.get();
		out.clear(0x1B1F2A, 0x343B4B);
		out.camera(25, 4, 0);
		Matrix4f body = new Matrix4f().translate(0, -1.62f, -4.3f).rotateY((float) Math.sin(time * 0.6) * 0.5f);
		List<TotemPop.Part> parts = TotemPop.pose(body, (float) time * 7, 0.25f, 0, 0, 0, true, false, false, false);
		out.texture(plainSkin());
		out.pixelated = true;
		out.solid(mesh -> parts.forEach(part -> Minis.box(mesh, part, 1)));

		for (int side = 0; side < 2; side++) {
			boolean right = side == 1;

			if (config.miniSide != 2 && config.miniSide != side) {
				continue;
			}

			// Dieselben Gelenke wie im Spiel: Hals oder Arm.
			Matrix4f joint = new Matrix4f(parts.get(Minis.shoulder() ? 2 : right ? 4 : 6).matrix()).scale(16);

			if (variant == 0) {
				out.solid(mesh -> Minis.skin(mesh, joint, Minis.shoulder(), right, false, 1, time));
			}
		}

		out.texture(null);
		out.pixelated = false;

		for (int side = 0; variant > 0 && side < 2; side++) {
			boolean right = side == 1;

			if (config.miniSide == 2 || config.miniSide == side) {
				Matrix4f joint = new Matrix4f(parts.get(Minis.shoulder() ? 2 : right ? 4 : 6).matrix()).scale(16);
				out.solid(mesh -> Minis.figure(mesh, joint, variant - 1, Minis.shoulder(), right, 1, time));
			}
		}
	}

	private static void morph(Raster out, int variant, double time) {
		ground(out, 9, 36, 1.35, -4.4);
		// Läuft eine Weile, bleibt stehen, schlägt zu und hüpft.
		double phase = time % 8;
		double walk = Math.max(0, Math.min(1, Math.min(phase - 1, 4 - phase) * 3));
		double hand = phase > 4.6 && phase < 5.1 ? (phase - 4.6) * 2 : 0;
		double jump = phase > 6 && phase < 6.7 ? Math.sin((phase - 6) / 0.7 * Math.PI) : 0;
		Morphs.Pose pose = new Morphs.Pose(time * 11, walk * 0.75, Math.sin(time * 0.9) * 0.35, 0.05, hand, false, Math.min(1, jump * 2), time);
		Matrix4f place = new Matrix4f().translate(0, (float) (-1.35 + jump * 0.35), -4.4f).rotateY((float) (0.35 * Math.sin(time * 0.5) + 0.25));
		out.solid(mesh -> Morphs.mesh(mesh, place, variant, pose, 1));
	}

	private static void ghost(Raster out, int variant, double time) {
		StyleConfig config = StyleConfig.get();
		out.clear(0x1B1F2A, 0x343B4B);
		out.camera(34, 8, 0);
		double length = config.totemTime / 1000.0 + 0.35;
		double age = time % length / (length - 0.35);

		if (age >= 1) {
			return;
		}

		Matrix4f place = new Matrix4f().translate(0, -2.05f, -6.0f);
		List<TotemPop.Part> parts = TotemPop.pose(new Matrix4f().rotateY((float) Math.PI + 0.45f), 2.2f, 0.55f, 0.35f, -0.1f, 0.3f, true, false, false, false);

		if (variant == 5) {
			out.texture(plainSkin());
			out.pixelated = true;
		}

		if (variant != 1) {
			out.solid(mesh -> TotemPop.body(mesh, parts, place, variant, age, time, 5));
		}

		out.texture(null);
		out.pixelated = false;
		out.glow(mesh -> TotemPop.lines(mesh, parts, place, variant, age));
	}

	/** Schlichter Skin in den Farben der Vorschaufigur. */
	private static BufferedImage plainSkin() {
		if (plainSkin == null) {
			BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
			int[][] areas = {{0, 0, 32, 16, 0xB08468}, {0, 8, 32, 2, 0x4A3428}, {8, 0, 8, 8, 0x4A3428}, {24, 8, 8, 8, 0x4A3428}, {16, 16, 24, 16, 0x66789C},
					{40, 16, 16, 16, 0x5A6B8E}, {40, 27, 16, 5, 0xB08468}, {32, 48, 16, 16, 0x5A6B8E}, {32, 59, 16, 5, 0xB08468}, {0, 16, 16, 16, 0x3A4668},
					{0, 29, 16, 3, 0x22252C}, {16, 48, 16, 16, 0x3A4668}, {16, 61, 16, 3, 0x22252C}, {9, 12, 2, 1, 0xF4F4F4}, {13, 12, 2, 1, 0xF4F4F4},
					{10, 12, 1, 1, 0x2F5FA8}, {13, 12, 1, 1, 0x2F5FA8}, {11, 14, 2, 1, 0x7A4F3C}};

			for (int[] area : areas) {
				for (int y = area[1]; y < area[1] + area[3]; y++) {
					for (int x = area[0]; x < area[0] + area[2]; x++) {
						skin.setRGB(x, y, 0xFF000000 | area[4]);
					}
				}
			}

			plainSkin = skin;
		}

		return plainSkin;
	}

	private static void pop(Raster out, int variant, double time) {
		ground(out, 12, 46, 2.3, -6);
		out.solid(mesh -> figure(mesh, new Matrix4f().translate(0, -2.3f, -6).rotateY(0.3f)));
		double seconds = time % (1.5 + 1.2 * StyleConfig.get().tune(TotemPop.PARTICLES + ".life"));
		Vec3d at = new Vec3d(0, -2.3, -6);

		if (variant == 0) {
			minecraftPop(out, at, seconds);
		} else {
			float pitch = (float) Math.toRadians(12);
			out.texture(wingTexture());
			TotemPop.particles(at, 1.8, true, variant, seconds, 40, new Vector3f(1, 0, 0), new Vector3f(0, (float) Math.cos(pitch), (float) Math.sin(pitch)),
					out::solid, out::glow);
			out.texture(null);
		}

		if (StyleConfig.get().totemWave && seconds < 0.9) {
			out.glow(mesh -> TotemPop.wave(mesh, at, seconds / 0.9));
		}
	}

	/** Angedeutet: die grün-gelben Würfel, wie sie das Spiel selbst zeichnet. */
	private static void minecraftPop(Raster out, Vec3d at, double seconds) {
		out.solid(mesh -> {
			for (int i = 0; i < 90; i++) {
				double age = seconds - WingBuilder.noise(i) * 1.2;
				double life = 1 + WingBuilder.noise(i + 100);

				if (age > 0 && age < life) {
					double yaw = WingBuilder.noise(i + 200) * Math.PI * 2;
					double way = 1.1 * (1 - Math.exp(-age * 1.5)) * (0.3 + WingBuilder.noise(i + 300));
					double half = 0.045 * (1 - age / life * 0.6);
					block(mesh, at.x + Math.cos(yaw) * way, Math.max(at.y, at.y + 1 + 1.6 * WingBuilder.noise(i + 400) * way * 1.6 - age * age * 0.9),
							at.z + Math.sin(yaw) * way, half * 2, WingBuilder.noise(i + 500) < 0.7 ? 0x5BD23A : 0xE8E23C);
				}
			}
		});
	}

	private static BufferedImage wingTexture() {
		if (wingTexture == null) {
			wingTexture = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);

			try (InputStream in = Scenes.class.getResourceAsStream("/assets/gedxnkenstyles/textures/wings.png")) {
				BufferedImage read = ImageIO.read(in);
				BufferedImage copy = new BufferedImage(read.getWidth(), read.getHeight(), BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = copy.createGraphics();
				g.drawImage(read, 0, 0, null);
				g.dispose();
				wingTexture = copy;
			} catch (IOException | RuntimeException e) {
				GedxnkenStyles.LOGGER.warn("Flügelbild nicht geladen", e);
			}
		}

		return wingTexture;
	}

	private static void wings(Raster out, String module, int variant, double time) {
		out.clear(0x1B1F2A, 0x343B4B);
		out.camera(39, 5, 0);
		WingModels.Model model = (module.equals(Wings.PLAIN) ? WingModels.WINGS : WingModels.ELYTRA).get(variant);
		StyleConfig config = StyleConfig.get();
		Matrix4f base = new Matrix4f().translate(0, -1.62f, -4.85f).rotateY((float) Math.sin(time * 0.6) * 0.45f);
		double phase = time * 1.9 * model.beat() * config.tune(module + ".speed");
		double swing = 0.42 * model.swing() * config.tune(module + ".flap");
		WingBuilder built = Wings.build(new Matrix4f(base).translate(0, 1.18f, 0.135f), 1,
				new WingBuilder.Pose(0.92 * config.tune(module + ".spread"), Math.sin(phase) * swing, Math.sin(phase - 1.1) * swing, false, time), model, module);
		Vector3f eye = new Matrix4f(base).translate(0, 1.18f, 0.135f).invert().transformPosition(new Vector3f());
		out.solid(mesh -> figure(mesh, new Matrix4f(base).rotateY((float) Math.PI)));
		out.texture(wingTexture());
		out.solid(mesh -> built.playSolid(mesh, eye));
		out.glow(mesh -> built.playGlow(mesh, eye));
		out.texture(null);
	}

	private static void player(Raster out, String module, double time) {
		boolean trail = module.equals("trail");
		ground(out, trail ? 22 : 14, trail ? 48 : 40, 2.3, -4.6);
		long now = System.currentTimeMillis();
		Vec3d pos = trail ? walk(time) : new Vec3d(0, -2.3, -4.6);
		out.solid(mesh -> figure(mesh, new Matrix4f().translate((float) pos.x, (float) pos.y, (float) pos.z)
				.rotateY(trail ? (float) (Math.PI - time * 1.8) : 0.35f)));
		out.glow(mesh -> StyleConfig.with(module, () -> {
			switch (module) {
				case "halo" -> StyleEffects.halo(mesh, pos.x, pos.y + 2.08 + Math.sin(time * 2) * 0.02, pos.z);
				case "orbs" -> Visuals.orbs(mesh, pos.x, pos.y, pos.z, time);
				default -> {
					List<Visuals.TrailPoint> points = new ArrayList<>();

					for (long age = Visuals.trailMs(); age >= 0; age -= 50) {
						points.add(new Visuals.TrailPoint(walk(time - age / 1000.0), now - age));
					}

					Visuals.trail(mesh, ORIGIN, points, pos, now);
				}
			}
		}));
	}

	/** Runde im Kreis für die Laufspur. */
	private static Vec3d walk(double time) {
		return new Vec3d(Math.cos(time * 1.8) * 1.5, -2.3, -5 + Math.sin(time * 1.8) * 1.3);
	}

	private static void jumpBlocks(Raster out, double time) {
		double y = -4.2;
		double z = -6.5;
		out.clear(DAY_TOP, DAY_BOTTOM);
		out.camera(58, 34, 0);
		double seconds = time % 1.7;
		out.solid(mesh -> {
			for (int bx = -9; bx <= 9; bx++) {
				for (int bz = -9; bz <= 6; bz++) {
					double lift = BlockWave.lift(Math.hypot(bx, bz), seconds);
					double x = bx - 0.5;
					double back = z + bz - 0.5;
					int grass = (bx + bz & 1) == 0 ? 0x4C7A3E : 0x558546;

					if (lift > 0) {
						ModelPart part = new ModelPart(mesh, new Matrix4f().translate((float) x, (float) (y - 0.4 + lift),
								(float) back), new Matrix4f(), 1);
						part.box(0, 0, 0, 1, 0.22f, 1, 0x6B4A33);
						part.box(0, 0.22f, 0, 1, 0.4f, 1, grass);
					}

					tile(mesh, x, y, back, lift > 0 ? 0x2A1E16 : grass);
				}
			}

			// Die Figur springt im selben Takt.
			double air = seconds < 0.6 ? 1.25 * 4 * seconds / 0.6 * (1 - seconds / 0.6) : 0;
			figure(mesh, new Matrix4f().translate(0, (float) (y + air), (float) z));
		});
	}

	private static void hitSparks(Raster out, double time) {
		ground(out, 10, 42, 2, -4.4);
		out.solid(mesh -> figure(mesh, new Matrix4f().translate(0, -2, -4.4f).rotateY(-0.4f)));
		double cycle = time / 1.1;
		double age = (cycle - Math.floor(cycle)) * 1.1;

		if (age * 1000 < Visuals.SPARK_MS) {
			out.glow(mesh -> StyleConfig.with("hitSparks", () -> {
				for (Visuals.Spark spark : Visuals.sparks(new Vec3d(0, -0.8, -4.1), new Random((long) Math.floor(cycle)), 0)) {
					Visuals.spark(mesh, ORIGIN, spark, age);
				}
			}));
		}
	}

	private static List<Reflections.Surface> surfaces(double y, int side, int back) {
		List<Reflections.Surface> result = new ArrayList<>();

		for (int x = -side; x < side; x++) {
			for (int z = back; z < 0; z++) {
				result.add(new Reflections.Surface(x, y, z, false, true, 14));
			}
		}

		return result;
	}

	private static void stars(Raster out) {
		Random random = new Random(3);

		for (int i = 0; i < 90; i++) {
			double light = 0.35 + 0.65 * random.nextDouble();
			out.set(random.nextInt(out.width), random.nextInt(out.height), light, light, light);
		}
	}

	private static void butterfly(Raster out, int style, double time) {
		out.clear(DAY_TOP, DAY_BOTTOM);
		out.camera(38, 0, 0);
		double[] pose = ButterflyKnife.keyframe(ButterflyKnife.INSPECT, Math.min(1, time % 3.4 / 2.6));
		Matrix4f base = new Matrix4f().translate(0, -0.02f, -1.75f).rotateY(-0.45f)
				.rotateZ((float) Math.toRadians(-28 + pose[2]));
		out.solid(mesh -> ButterflyKnife.mesh(mesh, base, (float) pose[0], (float) pose[1], 0x7DF0E6,
				StyleConfig.get().rgb("butterfly", 0), 1, style));
	}

	/** Rechnet jeden Pixel einzeln: links Wasser, rechts Boden, darüber das gewählte Himmelsbild. */
	private static void reflections(Raster out, double time) {
		String file = StyleConfig.get().skyFile;
		BufferedImage sky = load("mirror/" + file, () -> readSky(file));
		out.clear(DAY_TOP, DAY_BOTTOM);

		if (sky == LOADING) {
			return;
		}

		double strength = StyleConfig.get().reflectionStrength / 100.0;
		Vec3d camera = new Vec3d(0, 2, 0);

		for (int py = 0; py < out.height; py++) {
			for (int px = 0; px < out.width; px++) {
				double x = (px + 0.5 - out.width / 2.0) / out.height * 1.5;
				double y = 0.18 - (py + 0.5 - out.height / 2.0) / out.height * 1.5;
				double length = Math.sqrt(x * x + y * y + 1);

				if (y >= -0.09) {
					int rgb = pixel(sky, Math.atan2(1 / length, x / length) / (2 * Math.PI), Math.acos(y / length) / Math.PI);
					out.set(px, py, (rgb >> 16 & 255) / 255.0, (rgb >> 8 & 255) / 255.0, (rgb & 255) / 255.0);
					continue;
				}

				double far = -1.62 / y;
				double groundX = x * far;
				boolean water = groundX < -0.6;
				double[] sample = Reflections.sample(groundX, -1.62, far, camera, water, time);
				int mirror = pixel(sky, sample[0], sample[1]);
				int base = water ? 0x24407C
						: ((int) Math.floor(groundX) + (int) Math.floor(far) & 1) == 0 ? 0x3F5A38 : 0x476340;
				double alpha = sample[2] * strength;
				out.set(px, py, mix(base >> 16, mirror >> 16, alpha), mix(base >> 8, mirror >> 8, alpha), mix(base, mirror, alpha));
			}
		}
	}

	private static double mix(int from, int to, double part) {
		return ((from & 255) * (1 - part) + (to & 255) * part) / 255;
	}

	private static int pixel(BufferedImage image, double u, double v) {
		int x = Math.floorMod((int) Math.floor(u * image.getWidth()), image.getWidth());
		return image.getRGB(x, Math.max(0, Math.min(image.getHeight() - 1, (int) (v * image.getHeight()))));
	}

	private interface Source {
		BufferedImage read() throws Exception;
	}

	private static BufferedImage load(String key, Source source) {
		BufferedImage image = IMAGES.putIfAbsent(key, LOADING);

		if (image != null) {
			return image;
		}

		GedxnkenStyles.WORKER.execute(() -> {
			try {
				BufferedImage full = source.read();

				if (full != null) {
					int width = Math.min(640, full.getWidth());
					int height = Math.max(1, full.getHeight() * width / full.getWidth());
					BufferedImage small = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
					Graphics2D g = small.createGraphics();
					g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
					g.drawImage(full, 0, 0, width, height, null);
					g.dispose();
					IMAGES.put(key, small);
				}
			} catch (Exception | LinkageError | OutOfMemoryError e) {
				GedxnkenStyles.LOGGER.warn("Vorschau nicht geladen: " + key, e);
			}
		});
		return LOADING;
	}

	private static BufferedImage readSky(String name) throws Exception {
		Path file = StyleConfig.SKIES.resolve(name);
		return ImageIO.read((Files.exists(file) ? file : StyleConfig.SKIES.resolve("nachthimmel.png")).toFile());
	}

	/** Bild mittig über die ganze Breite; bei einem Panorama so groß, dass nichts frei bleibt. */
	private static void image(Raster out, String key, Source source) {
		BufferedImage image = load(key, source);

		if (key.startsWith("sky/")) {
			out.clear(DAY_TOP, DAY_BOTTOM);
		}

		if (image == LOADING) {
			return;
		}

		double scale = (double) out.width / image.getWidth();

		if (key.startsWith("sky/")) {
			scale = Math.max(scale, (double) out.height / image.getHeight());
		}

		for (int y = 0; y < out.height; y++) {
			for (int x = 0; x < out.width; x++) {
				int sx = (int) Math.floor((x + 0.5 - out.width / 2.0) / scale + image.getWidth() / 2.0);
				int sy = (int) Math.floor((y + 0.5 - out.height / 2.0) / scale + image.getHeight() / 2.0);

				if (sx >= 0 && sy >= 0 && sx < image.getWidth() && sy < image.getHeight()) {
					int over = image.getRGB(sx, sy);
					int under = out.argb(x, y);
					double alpha = (over >>> 24) / 255.0;
					out.set(x, y, mix(under >> 16, over >> 16, alpha), mix(under >> 8, over >> 8, alpha), mix(under, over, alpha));
				}
			}
		}
	}
}
