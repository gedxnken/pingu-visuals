package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

/** Kleine Figuren, die sich am Arm festhalten oder auf der Schulter sitzen. Zu sehen mit F5 und im Inventar. */
public final class Minis {
	static final String MODULE = "minis";
	static final String SKIN = "Mini-Ich";
	static final String[] PLACES = {"Am Arm", "Auf der Schulter"};
	static final String[] SIDES = {"Links", "Rechts", "Beide"};
	/** Ein Skin ist 32 Pixel hoch; so groß ist einer davon bei der kleinen Figur, in Blöcken. */
	private static final float PIXEL = 0.31f / 16;
	private static final float FIGURE = 0.3f;

	private Minis() {
	}

	/** Die Figuren zur Auswahl: zuerst das Mini-Ich, danach die aus Verwandlung. */
	static List<String> names() {
		List<String> names = new ArrayList<>(List.of(SKIN));
		Morphs.FIGURES.forEach(figure -> names.add(figure.name()));
		return names;
	}

	/** Gehört an diesen Arm von diesem Spieler eine Figur? */
	public static boolean wanted(int player, boolean right) {
		StyleConfig config = Wardrobe.config(player);
		PlayerEntity wearer = Wardrobe.player(player);
		return config != null && wearer != null && config.enabled && config.minis && !wearer.isInvisible() && (config.miniSide == 2 || config.miniSide == (right ? 1 : 0));
	}

	static boolean shoulder() {
		return StyleConfig.get().miniPlace == 1;
	}

	public static boolean shoulder(int player) {
		StyleConfig config = Wardrobe.config(player);
		return config != null && config.miniPlace == 1;
	}

	/** matrices liegt schon im Gelenk des Arms oder am Hals des Körpers, y zeigt wie bei allen Modellen nach unten. */
	public static void submit(int player, MatrixStack matrices, OrderedRenderCommandQueue queue, boolean right, int light) {
		StyleConfig config = Wardrobe.config(player);
		double brightness = 0.4 + 0.6 * Math.max(light >> 4 & 15, light >> 20 & 15) / 15;
		double time = System.currentTimeMillis() % 1_000_000 / 1000.0;
		boolean sitting = shoulder(player);

		if (config.miniModel > 0) {
			queue.submitCustom(matrices, Draw.SOLID, (entry, consumer) -> StyleConfig.as(config,
					() -> figure((x, y, z, argb) -> consumer.vertex(x, y, z).color(argb), entry.getPositionMatrix(), config.miniModel - 1, sitting, right, brightness, time)));
			return;
		}

		SkinTextures textures = Skins.textures(config.miniSkin, Wardrobe.player(player));

		if (textures == null) {
			return;
		}

		Identifier skin = textures.comp_1626().comp_3627();
		boolean slim = textures.comp_1629().name().equals("SLIM");
		queue.submitCustom(matrices, Draw.skin(skin), (entry, consumer) -> StyleConfig.as(config, () -> skin(new Mesh() {
			@Override
			public void add(float x, float y, float z, int argb) {
				add(x, y, z, argb, 0, 0);
			}

			@Override
			public void add(float x, float y, float z, int argb, float u, float v) {
				consumer.vertex(x, y, z).texture(u, v).color(argb);
			}
		}, entry.getPositionMatrix(), sitting, right, slim, brightness, time)));
	}

	/** Aufrecht stehendes Achsenkreuz: y nach oben, der Spieler schaut nach -z. */
	private static Matrix4f upright(Matrix4f joint) {
		return new Matrix4f(joint).rotateZ((float) Math.PI);
	}

	private static float size() {
		return (float) StyleConfig.get().tune(MODULE + ".size");
	}

	private static double sway(double time, boolean right) {
		return StyleConfig.get().miniMove ? Math.sin(time * 2.1 + (right ? 0 : 1.7)) : 0;
	}

	/** Eine Figur aus Verwandlung, in klein. */
	static void figure(Mesh out, Matrix4f joint, int model, boolean sitting, boolean right, double brightness, double time) {
		int side = right ? 1 : -1;
		float scale = FIGURE * size();
		double sway = sway(time, right);
		Matrix4f place = upright(joint);

		if (sitting) {
			place.translate(side * 0.36f, 0, 0);
		} else {
			// Hängt neben dem Arm, ein Stück schräg nach außen.
			place.translate(side * (3 / 16f + 0.38f * scale), -0.56f, 0).rotateZ(side * -0.12f);
		}

		place.rotateZ((float) (sway * 0.07)).rotateY((float) Math.PI + side * 0.25f).scale(scale);
		Morphs.Figure figure = Morphs.FIGURES.get(model);
		Morphs.Pose pose = new Morphs.Pose(time * 5, StyleConfig.get().miniMove ? 0.12 : 0, sway * 0.35, 0, 0, false, 0, time);
		figure.build().run(new Clay(out, place, brightness), pose, figure.color());
	}

	/** Das Mini-Ich: umarmt den Arm oder sitzt und lässt die Beine baumeln. */
	static void skin(Mesh out, Matrix4f joint, boolean sitting, boolean right, boolean slim, double brightness, double time) {
		int side = right ? 1 : -1;
		float pixel = PIXEL * size();
		float sway = (float) sway(time, right);
		Matrix4f place = upright(joint);

		if (sitting) {
			place.translate(side * 0.36f, -12 * pixel + 2 * pixel, 0).rotateZ(sway * 0.05f);
		} else {
			// Der Bauch liegt außen am Arm an, das Gesicht schaut zum Arm.
			place.translate(side * (3 / 16f + 2.2f * pixel), -0.13f - 24 * pixel + 6 * pixel, 0).rotateY(side * (float) Math.PI / 2).rotateX(sway * 0.05f);
		}

		// Ab hier Pixel wie im Spielermodell: Ursprung am Hals, y nach unten, Blick nach -z.
		Matrix4f base = place.translate(0, 24 * pixel, 0).scale(-pixel, -pixel, pixel);
		List<TotemPop.Part> parts = new ArrayList<>();
		float arm = slim ? 3 : 4;
		float armsPitch = sitting ? 0.15f : -1.45f;
		float armsYaw = sitting ? 0 : 0.18f;
		float legsPitch = sitting ? -1.45f + sway * 0.12f : -1.25f;
		float legsYaw = sitting ? 0.12f : 0.42f;
		TotemPop.add(parts, TotemPop.joint(base, 0, 0, 0, sitting ? sway * 0.05f : 0.1f, sitting ? sway * 0.35f : side * 0.75f + sway * 0.2f, 0), -4, -8, -4, 8, 8, 8, 0, 0, 32, 0, 0.5f);
		TotemPop.add(parts, TotemPop.joint(base, 0, 0, 0, 0, 0, 0), -4, 0, -2, 8, 12, 4, 16, 16, 16, 32, 0.25f);
		TotemPop.add(parts, TotemPop.joint(base, -5, 2, 0, armsPitch, armsYaw, sitting ? 0.12f : 0.1f), slim ? -2 : -3, -2, -2, arm, 12, 4, 40, 16, 40, 32, 0.25f);
		TotemPop.add(parts, TotemPop.joint(base, 5, 2, 0, armsPitch, -armsYaw, sitting ? -0.12f : -0.1f), -1, -2, -2, arm, 12, 4, 32, 48, 48, 48, 0.25f);
		TotemPop.add(parts, TotemPop.joint(base, -1.95f, 12, 0, legsPitch, legsYaw, 0), -2, 0, -2, 4, 12, 4, 0, 16, 0, 32, 0.25f);
		TotemPop.add(parts, TotemPop.joint(base, 1.95f, 12, 0, legsPitch - sway * 0.1f, -legsYaw, 0), -2, 0, -2, 4, 12, 4, 16, 48, 0, 48, 0.25f);

		// Erst die Haut, dann die zweite Schicht mit ihren Löchern.
		for (int coat = 0; coat < 2; coat++) {
			for (TotemPop.Part part : parts) {
				if (part.grow() > 0 == (coat == 1)) {
					box(out, part, brightness);
				}
			}
		}
	}

	static void box(Mesh out, TotemPop.Part p, double brightness) {
		float g = p.grow();
		float x1 = p.x() - g;
		float y1 = p.y() - g;
		float z1 = p.z() - g;
		float x2 = p.x() + p.w() + g;
		float y2 = p.y() + p.h() + g;
		float z2 = p.z() + p.d() + g;
		float w = p.w();
		float h = p.h();
		float d = p.d();
		int u = p.u();
		int v = p.v();
		side(out, p.matrix(), x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1, u + d, v + d, w, h, 0.86 * brightness);
		side(out, p.matrix(), x2, y1, z2, x1, y1, z2, x1, y2, z2, x2, y2, z2, u + d * 2 + w, v + d, w, h, 0.86 * brightness);
		side(out, p.matrix(), x1, y1, z2, x1, y1, z1, x1, y2, z1, x1, y2, z2, u, v + d, d, h, 0.74 * brightness);
		side(out, p.matrix(), x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1, u + d + w, v + d, d, h, 0.74 * brightness);
		side(out, p.matrix(), x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1, u + d, v, w, d, brightness);
		side(out, p.matrix(), x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2, u + d + w, v, w, d, 0.6 * brightness);
	}

	private static void side(Mesh out, Matrix4f matrix, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
			float u, float v, float w, float h, double light) {
		int gray = (int) Math.max(0, Math.min(255, light * 255));
		int argb = 0xFF000000 | gray << 16 | gray << 8 | gray;
		// Ein Hauch nach innen, sonst rutscht an den Kanten die Nachbarfarbe herein.
		float in = 0.02f;
		corner(out, matrix, ax, ay, az, argb, u + in, v + in);
		corner(out, matrix, bx, by, bz, argb, u + w - in, v + in);
		corner(out, matrix, cx, cy, cz, argb, u + w - in, v + h - in);
		corner(out, matrix, dx, dy, dz, argb, u + in, v + h - in);
	}

	private static void corner(Mesh out, Matrix4f matrix, float x, float y, float z, int argb, float u, float v) {
		float px = matrix.m00() * x + matrix.m10() * y + matrix.m20() * z + matrix.m30();
		float py = matrix.m01() * x + matrix.m11() * y + matrix.m21() * z + matrix.m31();
		float pz = matrix.m02() * x + matrix.m12() * y + matrix.m22() * z + matrix.m32();
		out.add(px, py, pz, argb, u / 64, v / 64);
	}
}
