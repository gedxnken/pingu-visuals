package de.gedxnken.styles;

import java.util.List;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Eigene Figuren anstelle des Spielermodells. */
public final class Morphs {
	static final String MODULE = "morph";
	private static final int WHITE = 0xF7F6F2;
	private static final int BLACK = 0x1A1B20;
	private static final int SHOE = 0xE9E6DF;
	private static final int[] SIDES = {-1, 1};
	private static final int[] TOES = {-1, 0, 1};

	/**
	 * Was die Figur gerade tut. swing und limb wie beim Spielermodell, head und pitch im Bogenmaß, hand 0 bis 1,
	 * air 0 am Boden bis 1 in der Luft.
	 */
	record Pose(double limb, double swing, double head, double pitch, double hand, boolean sneaking, double air, double time) {
		double step(double shift) {
			return Math.cos(limb * 0.6662 + shift) * swing;
		}

		/** Schlagbewegung des rechten Arms. */
		double punch() {
			return Math.sin(hand * Math.PI) * 1.9;
		}

		double breath() {
			return Math.sin(time * 2.2) * 0.012;
		}
	}

	interface Build {
		void run(Clay c, Pose p, int main);
	}

	record Figure(String name, int color, Build build) {
	}

	static final List<Figure> FIGURES = List.of(
			new Figure("Kalle Kaktus", 0x4FA64A, Morphs::cactus),
			new Figure("Dönerino", 0xD84A3A, Morphs::doner),
			new Figure("Toni Toaster", 0xE0564B, Morphs::toaster),
			new Figure("Ado Avocado", 0x3F6B2C, Morphs::avocado),
			new Figure("Quietschi", 0xFFD02E, Morphs::duck),
			new Figure("König Quak", 0x57B947, Morphs::frog),
			new Figure("Capy-Tän", 0x9A6B43, Morphs::capybara),
			new Figure("Frosti", 0x2C3A5E, Morphs::penguin),
			new Figure("Gurke Günther", 0x5E8F35, Morphs::pickle),
			new Figure("Disco-Didi", 0xC9D2E0, Morphs::disco),
			new Figure("Bodo Banane", 0xFFD93B, Morphs::banana),
			new Figure("Burger-Bert", 0xD98A3C, Morphs::burger),
			new Figure("Axel Lotl", 0xF7A8C4, Morphs::axolotl),
			new Figure("Summsi", 0xFFC928, Morphs::bee),
			new Figure("Buh-Bert", 0xF2F4FA, Morphs::ghost),
			new Figure("Blechi", 0x9FB2C4, Morphs::robot),
			new Figure("Flocke", 0xF4F8FC, Morphs::snowman),
			new Figure("Minka", 0xE8934A, Morphs::cat),
			new Figure("Pilzbert", 0xD9382F, Morphs::mushroom),
			new Figure("Donny Donut", 0xFF7FB8, Morphs::donut));

	/** Solange das Spiel die Figur im Inventar zeichnet. */
	public static boolean inMenu;

	private Morphs() {
	}

	/** Ob das normale Modell dieses Wesens unsichtbar bleibt. */
	public static boolean replaces(int entityId) {
		StyleConfig config = Wardrobe.config(entityId);
		PlayerEntity player = Wardrobe.player(entityId);
		return config != null && player != null && active(player, config);
	}

	private static boolean active(PlayerEntity player, StyleConfig config) {
		// Bei anderen entscheidet auch, wer zuschaut: Im Kampf will man vielleicht ihre Rüstung sehen.
		return config.enabled && config.morph && (config == StyleConfig.own() || StyleConfig.own().onlineMorphs) && !player.isInvisible() && !player.isSpectator() && !player.isSleeping();
	}

	/** Dieselbe Figur im Inventar und in anderen Fenstern; sie schaut dort zur Maus. */
	public static void submit(PlayerEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue) {
		Pose pose = new Pose(state.limbSwingAnimationProgress, Math.min(1, state.limbSwingAmplitude), -Math.toRadians(state.relativeHeadYaw), Math.toRadians(state.pitch), 0,
				false, 0, System.currentTimeMillis() % 1_000_000 / 1000.0);
		Matrix4f place = new Matrix4f().rotateY((float) -Math.toRadians(state.bodyYaw));
		StyleConfig config = Wardrobe.config(state.id);

		if (config == null) {
			return;
		}

		queue.submitCustom(matrices, Draw.SOLID, (entry, vertices) -> {
			Matrix4f all = new Matrix4f(entry.getPositionMatrix()).mul(place);
			StyleConfig.as(config, () -> mesh((x, y, z, argb) -> vertices.vertex(x, y, z).color(argb), all, config.morphModel, pose, 1));
		});
	}

	static void render(Vec3d camera) {
		inMenu = false;
		Wardrobe.each(wearer -> render(wearer, camera));
	}

	private static void render(Wearer wearer, Vec3d camera) {
		MinecraftClient client = MinecraftClient.getInstance();
		PlayerEntity player = wearer.player();
		Motion motion = wearer.motion();

		if (!active(player, wearer.config()) || wearer.inside()) {
			return;
		}

		float tick = client.getRenderTickCounter().getTickProgress(false);
		long now = System.currentTimeMillis();
		double seconds = Math.min(0.1, (now - motion.airFrame) / 1000.0);
		motion.airFrame = now;
		motion.air += ((player.isOnGround() ? 0 : 1) - motion.air) * (1 - Math.exp(-seconds * 12));
		Vec3d pos = player.getLerpedPos(tick);
		Matrix4f place = new Matrix4f().translate((float) (pos.x - camera.x), (float) (pos.y - camera.y), (float) (pos.z - camera.z))
				.mul(Wings.body(player, tick)).rotateY((float) Math.PI);
		double turn = Math.toRadians(player.headYaw - player.bodyYaw);
		turn -= Math.PI * 2 * Math.round(turn / Math.PI / 2);
		Pose pose = new Pose(player.limbAnimator.getAnimationProgress(tick), Math.min(1, player.limbAnimator.getAmplitude(tick)),
				-turn, Math.toRadians(player.getPitch(tick)), player.getHandSwingProgress(tick), player.isInSneakingPose(), motion.air, now % 1_000_000 / 1000.0);
		double brightness = 0.35 + 0.65 * wearer.light();
		Draw.paint(Draw.SOLID, mesh -> mesh(mesh, place, StyleConfig.get().morphModel, pose, brightness));
	}

	/** Blick nach +z, Füße im Ursprung. */
	static void mesh(Mesh out, Matrix4f place, int model, Pose pose, double brightness) {
		StyleConfig config = StyleConfig.get();
		Figure figure = FIGURES.get(model);
		int main = config.hasOwn(MODULE) ? config.rgb(MODULE, 0) : figure.color;
		double size = config.tune(MODULE + ".size");
		// In der Luft gestreckt, beim Schleichen geduckt.
		double tall = size * (1 + 0.05 * pose.air) * (pose.sneaking ? 0.82 : 1);
		double wide = size * (1 - 0.03 * pose.air) * (pose.sneaking ? 1.06 : 1);
		Clay clay = new Clay(out, new Matrix4f(place).scale((float) wide, (float) tall, (float) wide), brightness);
		figure.build.run(clay, pose, main);
	}

	// ---------------------------------------------------------------- Bauteile

	private static int mix(int from, int to, double part) {
		return WingBuilder.mix(from, to, part) & 0xFFFFFF;
	}

	private static int dark(int rgb, double part) {
		return mix(rgb, 0x101218, part);
	}

	private static int light(int rgb, double part) {
		return mix(rgb, 0xFFFFFF, part);
	}

	/** Beine mit Schuhen; hip ist die Hüfthöhe. */
	private static void legs(Clay c, Pose p, double hip, double wide, double thick, int leg, int shoe) {
		for (int side : SIDES) {
			double swing = p.step(side > 0 ? 0 : Math.PI) * 0.95 + p.air * 0.35 * side;
			c.joint(side * wide, hip, 0, swing, 0, 0, () -> {
				c.limb(0, 0, 0, 0, -hip + 0.10, 0, thick, thick * 0.9, leg);
				c.lump(0, -hip + 0.065, 0.05, thick * 1.35, 0.065, 0.155, 0.75, (u, v) -> v < 0.36 ? dark(shoe, 0.35) : shoe);
			});
		}
	}

	/** Dünne Arme mit weißen Handschuhen. */
	private static void arms(Clay c, Pose p, double shoulder, double wide, double length, double thick, int arm, int glove) {
		for (int side : SIDES) {
			boolean right = side < 0;
			double swing = p.step(side > 0 ? Math.PI : 0) * 0.9 - (right ? p.punch() : 0) - p.air * 0.3;
			c.joint(side * wide, shoulder, 0, swing, 0, side * (0.32 + p.breath() * 3 + p.air * 0.9), () -> {
				c.limb(0, 0, 0, 0, -length * 0.55, 0.02, thick, thick * 0.9, arm);
				c.limb(0, -length * 0.55, 0.02, 0, -length, 0.09, thick * 0.9, thick * 0.85, arm);
				c.ball(0, -length - 0.03, 0.10, thick * 1.75, glove);
				c.ball(-side * thick * 1.3, -length - 0.01, 0.14, thick * 0.75, glove);
			});
		}
	}

	/** Augen, die in Blickrichtung schauen und ab und zu blinzeln. */
	private static void eyes(Clay c, Pose p, double y, double z, double apart, double radius, int lid) {
		double blink = p.time % 3.7 < 0.14 ? 0.12 : 1;
		double lookX = Math.max(-0.4, Math.min(0.4, p.head * 0.5)) * radius;
		double lookY = Math.max(-0.4, Math.min(0.4, -p.pitch * 0.5)) * radius;

		for (int side : SIDES) {
			double x = side * apart;
			c.ball(x, y, z, radius, radius * 1.12 * blink, radius * 0.55, blink < 1 ? lid : WHITE);

			if (blink == 1) {
				c.ball(x + lookX - side * radius * 0.12, y + lookY, z + radius * 0.40, radius * 0.52, radius * 0.60, radius * 0.24, BLACK);
				c.ball(x + lookX - side * radius * 0.12 + radius * 0.20, y + lookY + radius * 0.24, z + radius * 0.60, radius * 0.17, WHITE);
			}
		}
	}

	/** Lächeln aus kleinen Perlen; bend positiv zieht die Winkel hoch. */
	private static void smile(Clay c, double y, double z, double wide, double bend, double thick, double curve) {
		for (int i = 0; i < 8; i++) {
			double a = i / 8.0 * 2 - 1;
			double b = (i + 1) / 8.0 * 2 - 1;
			c.limb(a * wide, y + a * a * bend, z - a * a * curve, b * wide, y + b * b * bend, z - b * b * curve, thick, thick, BLACK);
		}
	}

	private static void cheeks(Clay c, double y, double z, double apart, double radius) {
		c.ball(-apart, y, z, radius, radius * 0.7, radius * 0.3, 0xF58E93);
		c.ball(apart, y, z, radius, radius * 0.7, radius * 0.3, 0xF58E93);
	}

	private static void sunglasses(Clay c, double y, double z, double apart, double radius, double back) {
		for (int side : SIDES) {
			c.lump(side * apart, y, z, radius, radius * 0.72, 0.022, 0.55, (u, v) -> v > 0.62 ? 0x4A5568 : 0x14161C);
			c.limb(side * (apart + radius * 0.9), y + radius * 0.35, z, side * (apart + radius * 1.35), y + radius * 0.35, z - back, 0.011, 0.011, BLACK);
		}

		c.limb(-apart * 0.4, y + radius * 0.35, z, apart * 0.4, y + radius * 0.35, z, 0.013, 0.013, BLACK);
	}

	// ---------------------------------------------------------------- Figuren

	private static void cactus(Clay c, Pose p, int main) {
		int rib = dark(main, 0.22);
		c.shine = 0.10;
		legs(c, p, 0.34, 0.10, 0.045, dark(main, 0.45), 0xE4573D);
		c.joint(0, 0.36, 0, 0, 0, Math.sin(p.time * 1.7) * 0.03 + p.step(0) * 0.05, () -> {
			// Rippen entstehen aus abwechselnden Farbstreifen und einem leicht welligen Umriss.
			c.turned(0, 0, (u, v) -> Math.floorMod((int) Math.round(u * 20), 2) == 0 ? main : rib, 0, 0.10, 0.06, 0.24, 0.35, 0.285, 0.75, 0.285, 1.05, 0.25, 1.24, 0.13,
					1.28, 0);

			for (int side : SIDES) {
				boolean right = side < 0;
				double lift = right ? p.punch() * 0.8 : 0;
				double at = right ? 0.42 : 0.56;
				c.joint(side * 0.22, at, 0, -lift + p.step(right ? 0 : Math.PI) * 0.3, 0, side * -p.air * 0.3, () -> {
					c.limb(0, 0, 0, side * 0.22, 0.02, 0, 0.085, 0.085, main);
					c.limb(side * 0.24, 0.02, 0, side * 0.25, 0.27, 0, 0.085, 0.075, main);
				});
			}

			for (int i = 0; i < 34; i++) {
				// Stacheln überall, nur nicht im Gesicht.
				double angle = i * 2.39996;
				double y = 0.10 + 1.02 * i / 34;
				double radius = y > 1.0 ? 0.24 : 0.285;

				if (Math.sin(angle) > 0.55 && y > 0.55 && y < 1.02) {
					continue;
				}

				double x = Math.cos(angle) * radius;
				double z = Math.sin(angle) * radius;
				c.limb(x, y, z, x * 1.2, y + 0.012, z * 1.2, 0.008, 0.002, 0xF3EFD8);
			}

			for (int i = 0; i < 6; i++) {
				double a = i * Math.PI / 3 + 0.3;
				c.ball(0.09 + Math.cos(a) * 0.062, 1.275 + Math.sin(a) * 0.045, 0.02 + Math.sin(a) * 0.05, 0.048, 0.030, 0.042, 0xF36FA8);
			}

			c.ball(0.09, 1.30, 0.025, 0.036, 0xFFD54A);
			sunglasses(c, 0.86, 0.275, 0.115, 0.105, 0.20);
			smile(c, 0.655, 0.288, 0.085, 0.035, 0.012, 0.012);
		});
	}

	private static void doner(Clay c, Pose p, int main) {
		int bread = 0xE0AD62;
		legs(c, p, 0.40, 0.12, 0.05, 0xC98F4A, main);
		c.joint(0, 0.42, 0, 0, 0, p.step(0) * 0.06, () -> {
			arms(c, p, 0.42, 0.34, 0.34, 0.036, 0xC98F4A, WHITE);
			// Zwei Brothälften, dazwischen quillt die Füllung heraus.
			for (int side : SIDES) {
				c.lump(0, 0.44, side * 0.115, 0.39, 0.45, 0.105, 0.86, (u, v) -> {
					double spot = WingBuilder.noise((int) (u * 18) * 31 + (int) (v * 12) * 7 + side);
					return mix(bread, 0xA9692C, spot > 0.72 ? 0.42 : 0.10 * spot);
				});
			}

			for (int i = 0; i < 26; i++) {
				double t = i / 25.0 * 2 - 1;
				double arch = Math.sqrt(Math.max(0, 1 - t * t * 0.86));
				double noise = WingBuilder.noise(i + 3);
				double y = 0.44 + 0.44 * arch + 0.03 * noise;
				int kind = i % 4;
				int color = kind == 0 ? 0x7CC043 : kind == 1 ? 0x8A4B2A : kind == 2 ? 0xE5493C : 0xA65A33;
				double wobble = Math.sin(p.time * 5 + i) * 0.006 * (1 + p.swing * 3);
				c.ball(t * 0.37, y + wobble, (noise - 0.5) * 0.12, 0.062 + 0.02 * noise, 0.055, 0.075, color);
			}

			for (int i = 0; i < 5; i++) {
				c.limb(-0.22 + i * 0.11, 0.90 - Math.abs(i - 2) * 0.05, 0.07, -0.20 + i * 0.11, 0.76 - Math.abs(i - 2) * 0.05 - 0.05 * WingBuilder.noise(i), 0.19, 0.022, 0.026, 0xFBF7EC);
			}

			// Papier mit Zackenrand und Streifen.
			c.lump(0, 0.16, 0, 0.405, 0.24, 0.245, 0.80, (u, v) -> v > 0.80 ? WHITE : Math.floorMod((int) (u * 18), 2) == 0 ? main : WHITE);
			eyes(c, p, 0.60, 0.205, 0.115, 0.078, bread);
			smile(c, 0.455, 0.222, 0.09, 0.04, 0.013, 0.012);
			cheeks(c, 0.49, 0.205, 0.215, 0.035);
		});
	}

	private static void toaster(Clay c, Pose p, int main) {
		legs(c, p, 0.42, 0.17, 0.045, 0x8A93A0, SHOE);
		double pop = Math.max(p.air, Math.pow(Math.max(0, Math.sin(p.time * 0.9)), 24));
		c.joint(0, 0.44, 0, 0, 0, p.step(0) * 0.07, () -> {
			arms(c, p, 0.34, 0.43, 0.36, 0.034, 0x8A93A0, WHITE);

			for (int side : SIDES) {
				// Zwei Toasts springen beim Hüpfen heraus.
				double up = 0.62 + pop * 0.30 + side * 0.01;
				double turn = pop * side * 0.12;
				c.joint(0, up, side * 0.085, 0, 0, turn, () -> {
					c.lump(0, 0.02, 0, 0.235, 0.20, 0.038, 0.45, (u, v) -> 0xB9743A);
					c.lump(-0.10, 0.17, 0, 0.125, 0.085, 0.038, 0.8, (u, v) -> 0xB9743A);
					c.lump(0.10, 0.17, 0, 0.125, 0.085, 0.038, 0.8, (u, v) -> 0xB9743A);
					c.lump(0, 0.03, 0, 0.205, 0.17, 0.043, 0.5, (u, v) -> 0xF0CC8B);
				});
			}

			c.shine = 0.55;
			c.lump(0, 0.33, 0, 0.42, 0.33, 0.26, 0.42, (u, v) -> v < 0.13 ? 0x3A3F49 : v > 0.90 ? 0xD5DBE3 : main);
			c.shine = 0.18;
			c.lump(0, 0.655, 0.085, 0.27, 0.012, 0.045, 0.5, (u, v) -> 0x23262D);
			c.lump(0, 0.655, -0.085, 0.27, 0.012, 0.045, 0.5, (u, v) -> 0x23262D);
			// Hebel und Drehknopf an der Seite.
			double lever = 0.24 + pop * 0.20;
			c.lump(0.44, 0.36, 0.02, 0.012, 0.18, 0.018, 0.5, (u, v) -> 0x23262D);
			c.lump(0.475, lever, 0.02, 0.05, 0.032, 0.055, 0.6, (u, v) -> 0xE9EDF2);
			eyes(c, p, 0.42, 0.255, 0.14, 0.085, main);
			smile(c, 0.245, 0.268, 0.12, 0.05, 0.015, 0.006);
			cheeks(c, 0.29, 0.258, 0.255, 0.04);
		});
	}

	private static void avocado(Clay c, Pose p, int main) {
		int flesh = 0xD9E37A;
		legs(c, p, 0.34, 0.12, 0.046, dark(main, 0.25), SHOE);
		c.joint(0, 0.34, 0, p.air * 0.08, 0, p.step(0) * 0.07 + Math.sin(p.time * 1.6) * 0.02, () -> {
			arms(c, p, 0.52, 0.33, 0.34, 0.036, dark(main, 0.15), WHITE);
			c.scaled(1, 1, 0.72, () -> c.turned(0, 0, (u, v) -> {
				double bump = WingBuilder.noise((int) (u * 20) * 13 + (int) (v * 21) * 5);
				return mix(main, 0x15240F, bump > 0.7 ? 0.35 : 0.08);
			}, -0.02, 0, 0.03, 0.24, 0.30, 0.40, 0.62, 0.36, 0.95, 0.245, 1.17, 0.17, 1.26, 0));
			// Schnittfläche: gelbgrüner Rand, hellere Mitte.
			c.joint(0, 0, 0.17, 0, 0, 0, () -> {
				c.scaled(0.86, 0.94, 0.36, () -> c.turned(0, 0, (u, v) -> mix(0x9CC04A, flesh, 0.35), 0.02, 0, 0.07, 0.24, 0.32, 0.40, 0.62, 0.36, 0.95, 0.245, 1.15, 0.17, 1.24, 0));
				c.scaled(0.76, 0.87, 0.42, () -> c.turned(0, 0, (u, v) -> light(flesh, 0.25), 0.06, 0, 0.11, 0.24, 0.35, 0.40, 0.66, 0.36, 0.98, 0.245, 1.17, 0.17, 1.26, 0));
			});
			c.shine = 0.5;
			c.ball(0, 0.32, 0.30, 0.175, 0.185, 0.12, 0x8B5129);
			c.shine = 0.18;
			eyes(c, p, 0.88, 0.265, 0.085, 0.062, light(flesh, 0.2));
			smile(c, 0.735, 0.300, 0.075, 0.035, 0.012, 0.012);
			cheeks(c, 0.775, 0.275, 0.165, 0.030);
			c.limb(0, 1.23, 0, 0.03, 1.33, 0, 0.020, 0.014, 0x6B4A2A);
			c.ball(0.10, 1.335, 0, 0.085, 0.018, 0.045, 0x6DBB3C);
		});
	}

	private static void duck(Clay c, Pose p, int main) {
		int beak = 0xFF8A1F;
		c.shine = 0.45;
		double waddle = p.step(0) * 0.16;

		for (int side : SIDES) {
			double swing = p.step(side > 0 ? 0 : Math.PI) * 0.8;
			c.joint(side * 0.15, 0.22, 0, swing, 0, 0, () -> {
				c.limb(0, 0, 0, 0, -0.17, 0, 0.035, 0.032, beak);
				c.lump(0, -0.195, 0.07, 0.085, 0.024, 0.14, 0.8, (u, v) -> beak);
			});
		}

		c.joint(0, 0.24, 0, 0, 0, waddle, () -> {
			c.ball(0, 0.30, -0.02, 0.38, 0.33, 0.43, main);
			c.limb(0, 0.44, -0.36, 0, 0.62, -0.50, 0.12, 0.03, main);

			for (int side : SIDES) {
				double flap = p.air * (0.7 + 0.5 * Math.sin(p.time * 22)) + (side < 0 ? p.punch() * 0.5 : 0) + 0.10;
				c.joint(side * 0.34, 0.42, 0, 0, 0, side * flap, () -> c.ball(side * 0.03, -0.12, -0.05, 0.065, 0.17, 0.25, dark(main, 0.10)));
			}

			c.joint(0, 0.66, 0.12, p.pitch * 0.6, p.head * 0.8, -waddle * 0.8, () -> {
				c.ball(0, 0.20, 0.02, 0.265, 0.255, 0.255, main);
				c.lump(0, 0.155, 0.28, 0.125, 0.036, 0.12, 0.85, (u, v) -> beak);
				c.lump(0, 0.105, 0.255, 0.095, 0.026, 0.09, 0.85, (u, v) -> dark(beak, 0.15));
				eyes(c, p, 0.27, 0.225, 0.105, 0.062, main);
				cheeks(c, 0.15, 0.225, 0.175, 0.034);

				for (int i = -1; i <= 1; i++) {
					c.limb(i * 0.02, 0.43, 0, i * 0.075, 0.55 - Math.abs(i) * 0.03, -0.03, 0.022, 0.010, main);
				}

				// Rote Fliege.
				c.ball(-0.085, -0.055, 0.215, 0.070, 0.050, 0.030, 0xD9343F);
				c.ball(0.085, -0.055, 0.215, 0.070, 0.050, 0.030, 0xD9343F);
				c.ball(0, -0.055, 0.225, 0.030, 0xA8232D);
			});
		});
	}

	private static void frog(Clay c, Pose p, int main) {
		int belly = 0xEAF0B4;
		c.shine = 0.30;
		double hop = p.air;

		for (int side : SIDES) {
			double swing = p.step(side > 0 ? 0 : Math.PI);
			c.joint(side * 0.30, 0.24, -0.06, swing * 0.7 + hop * 0.7, 0, 0, () -> {
				c.ball(0, 0, 0.02, 0.15, 0.17, 0.22, dark(main, 0.08));
				c.limb(0, -0.05, -0.12, side * 0.03, -0.20, 0.10 - hop * 0.2, 0.055, 0.045, dark(main, 0.08));

				for (int toe : TOES) {
					c.limb(side * 0.03, -0.215, 0.10 - hop * 0.2, side * 0.03 + toe * 0.075, -0.222, 0.24 - hop * 0.2, 0.026, 0.030, dark(main, 0.08));
				}
			});
		}

		c.joint(0, 0.16, 0, hop * -0.25, 0, p.step(0) * 0.05, () -> {
			c.lump(0, 0.34, 0, 0.36, 0.36 + p.breath(), 0.32, 1, belly(main, belly, 1.05, 0.08, 0.80));

			for (int side : SIDES) {
				double swing = p.step(side > 0 ? Math.PI : 0) * 0.6 - (side < 0 ? p.punch() : 0) - hop * 0.8;
				c.joint(side * 0.30, 0.42, 0.10, swing, 0, side * 0.25, () -> {
					c.limb(0, 0, 0, side * 0.03, -0.30, 0.10, 0.055, 0.042, main);

					for (int toe : TOES) {
						c.ball(side * 0.03 + toe * 0.05, -0.335, 0.13, 0.030, main);
					}
				});
			}

			c.joint(0, 0.62, 0.02, p.pitch * 0.5, p.head * 0.8, 0, () -> {
				c.lump(0, 0.14, 0.02, 0.40, 0.235, 0.31, 0.92, (u, v) -> v < 0.36 ? belly : main);

				for (int side : SIDES) {
					c.ball(side * 0.205, 0.33, 0.08, 0.125, main);
				}

				eyes(c, p, 0.345, 0.155, 0.205, 0.092, main);
				smile(c, 0.075, 0.335, 0.25, 0.055, 0.013, 0.105);
				c.ball(-0.035, 0.175, 0.325, 0.012, dark(main, 0.5));
				c.ball(0.035, 0.175, 0.325, 0.012, dark(main, 0.5));
				crown(c, 0.36, -0.06);
			});
		});
	}

	/** Heller Bauch: weicher ovaler Fleck vorn auf einer runden Form. */
	private static Clay.Dye belly(int back, int front, double wide, double low, double high) {
		return (u, v) -> {
			double side = Math.abs(u - 0.25) * 2 * Math.PI / wide;
			double up = (v - (low + high) / 2) / ((high - low) / 2);
			double inside = 1 - Math.sqrt(side * side + up * up);
			return mix(back, front, Math.max(0, Math.min(1, inside * 6 + 0.5)));
		};
	}

	private static void crown(Clay c, double y, double z) {
		int gold = 0xF6C341;
		c.shine = 0.7;

		for (int i = 0; i < 12; i++) {
			double a = i * Math.PI / 6;
			double b = a + Math.PI / 6;
			c.limb(Math.cos(a) * 0.135, y + 0.03, z + Math.sin(a) * 0.135, Math.cos(b) * 0.135, y + 0.03, z + Math.sin(b) * 0.135, 0.030, 0.030, gold);

			if (i % 2 == 0) {
				c.limb(Math.cos(a) * 0.135, y + 0.04, z + Math.sin(a) * 0.135, Math.cos(a) * 0.160, y + 0.165, z + Math.sin(a) * 0.160, 0.032, 0.010, gold);
				c.ball(Math.cos(a) * 0.162, y + 0.180, z + Math.sin(a) * 0.162, 0.022, i % 4 == 0 ? 0xE2414F : 0x3FA7E8);
			}
		}

		c.shine = 0.30;
	}

	private static void capybara(Clay c, Pose p, int main) {
		int deep = dark(main, 0.28);
		c.shine = 0.06;

		for (int i = 0; i < 4; i++) {
			int side = i % 2 == 0 ? -1 : 1;
			boolean front = i < 2;
			double swing = p.step((i == 0 || i == 3) ? 0 : Math.PI) * 0.75 - (i == 0 ? p.punch() * 0.7 : 0) + (front ? -1 : 1) * p.air * 0.6;
			c.joint(side * 0.19, 0.36, front ? 0.30 : -0.32, swing, 0, 0, () -> {
				c.limb(0, 0, 0, 0, -0.28, 0, 0.095, 0.065, deep);
				c.lump(0, -0.320, 0.035, 0.075, 0.038, 0.105, 0.8, (u, v) -> dark(main, 0.55));
			});
		}

		c.joint(0, 0.56, 0, 0, 0, p.step(0) * 0.03, () -> {
			c.lump(0, 0, -0.04, 0.325, 0.29 + p.breath(), 0.52, 0.86, (u, v) -> mix(main, deep, v < 0.4 ? 0.4 : 0.12 * WingBuilder.noise((int) (u * 18) + (int) (v * 12) * 19)));
			c.joint(0, 0.20, 0.42, p.pitch * 0.6, p.head * 0.7, 0, () -> {
				c.lump(0, 0.10, 0.10, 0.215, 0.20, 0.26, 0.80, (u, v) -> main);
				c.lump(0, 0.045, 0.33, 0.165, 0.145, 0.15, 0.66, (u, v) -> mix(main, 0x3A2718, 0.30));
				c.ball(-0.065, 0.10, 0.468, 0.024, 0x2A1C14);
				c.ball(0.065, 0.10, 0.468, 0.024, 0x2A1C14);
				smile(c, -0.03, 0.472, 0.065, 0.018, 0.009, 0.02);

				for (int side : SIDES) {
					// Müder, entspannter Blick mit halben Lidern.
					c.ball(side * 0.175, 0.17, 0.215, 0.042, BLACK);
					c.ball(side * 0.190, 0.183, 0.240, 0.010, WHITE);
					c.ball(side * 0.172, 0.200, 0.212, 0.052, 0.030, 0.052, mix(main, deep, 0.35));
					c.ball(side * 0.155, 0.285, -0.02, 0.055, 0.062, 0.035, deep);
				}

				// Kapitänsmütze.
				c.lump(0, 0.335, 0.055, 0.185, 0.045, 0.185, 0.9, (u, v) -> 0x22335C);
				c.lump(0, 0.405, 0.045, 0.225, 0.062, 0.220, 0.95, (u, v) -> WHITE);
				c.lump(0, 0.318, 0.215, 0.135, 0.016, 0.085, 0.9, (u, v) -> BLACK);
				c.shine = 0.7;
				c.ball(0, 0.372, 0.232, 0.032, 0xF6C341);
				c.shine = 0.06;
			});
		});
	}

	private static void penguin(Clay c, Pose p, int main) {
		int scarf = 0xE8503F;
		double waddle = p.step(0) * 0.20;

		for (int side : SIDES) {
			double swing = p.step(side > 0 ? 0 : Math.PI) * 0.6;
			c.joint(side * 0.14, 0.12, 0, swing, 0, 0, () -> c.lump(0, -0.075, 0.09, 0.105, 0.042, 0.17, 0.8, (u, v) -> 0xFFA62B));
		}

		c.joint(0, 0.08, 0, 0, 0, waddle, () -> {
			c.turned(0, 0, belly(main, WHITE, 1.05, 0.16, 0.92), 0, 0, 0.03, 0.24, 0.25, 0.37, 0.60, 0.35, 0.90, 0.265, 1.05, 0.22);

			for (int side : SIDES) {
				double flap = 0.22 + p.air * (0.8 + 0.4 * Math.sin(p.time * 20)) + p.swing * 0.35;
				double hit = side < 0 ? -p.punch() : 0;
				c.joint(side * 0.29, 0.80, 0, hit, 0, side * flap, () -> c.lump(side * 0.03, -0.26, 0, 0.048, 0.28, 0.125, 0.95, (u, v) -> dark(main, 0.12)));
			}

			c.joint(0, 1.02, 0, p.pitch * 0.6, p.head * 0.8, -waddle * 0.7, () -> {
				c.lump(0, 0.20, 0, 0.295, 0.275, 0.280, 1, belly(main, WHITE, 0.98, 0.16, 0.76));
				eyes(c, p, 0.235, 0.265, 0.105, 0.060, main);
				c.limb(0, 0.135, 0.27, 0, 0.115, 0.395, 0.060, 0.018, 0xFFA62B);
				cheeks(c, 0.125, 0.262, 0.165, 0.034);
				// Bommelmütze.
				c.lump(0, 0.400, -0.01, 0.255, 0.125, 0.245, 0.95, (u, v) -> v > 0.45 ? Math.floorMod((int) (u * 18), 2) == 0 ? scarf : light(scarf, 0.75) : scarf);
				c.ball(0, 0.555, -0.01, 0.075, WHITE);
			});

			for (int i = 0; i < 14; i++) {
				double a = i * Math.PI / 7;
				double b = a + Math.PI / 7;
				c.limb(Math.cos(a) * 0.235, 1.00, Math.sin(a) * 0.235, Math.cos(b) * 0.235, 1.00, Math.sin(b) * 0.235, 0.058, 0.058, i % 2 == 0 ? scarf : light(scarf, 0.75));
			}

			c.joint(0.15, 0.97, 0.235, 0.12 + p.swing * 0.5 + Math.sin(p.time * 3) * 0.05, 0, 0.10, () -> c.lump(0, -0.16, 0, 0.060, 0.17, 0.022, 0.6,
					(u, v) -> Math.floorMod((int) (v * 9), 2) == 0 ? scarf : light(scarf, 0.75)));
		});
	}

	private static void pickle(Clay c, Pose p, int main) {
		legs(c, p, 0.38, 0.10, 0.042, dark(main, 0.35), BLACK);
		c.shine = 0.40;
		c.joint(0, 0.38, 0, 0, 0, p.step(0) * 0.08 + Math.sin(p.time * 1.9) * 0.025, () -> {
			arms(c, p, 0.56, 0.24, 0.40, 0.034, dark(main, 0.25), WHITE);
			c.turned(0, 0, (u, v) -> mix(main, Math.floorMod((int) Math.round(u * 20), 4) == 0 ? light(main, 0.35) : dark(main, 0.2), 0.45), -0.02, 0, 0.04, 0.17, 0.30, 0.255, 0.70, 0.265,
					1.02, 0.225, 1.20, 0.12, 1.25, 0);

			for (int i = 0; i < 40; i++) {
				double angle = i * 2.39996;
				double y = 0.08 + 1.02 * i / 40;
				double radius = 0.262 - Math.pow(Math.abs(y - 0.55) / 0.55, 2.4) * 0.055;

				if (Math.sin(angle) > 0.5 && y > 0.50 && y < 1.0) {
					continue;
				}

				c.ball(Math.cos(angle) * radius, y, Math.sin(angle) * radius, 0.021, light(main, 0.12));
			}

			eyes(c, p, 0.86, 0.225, 0.090, 0.070, main);

			for (int side : SIDES) {
				// Zwirbelbart und strenge Brauen.
				c.limb(side * 0.01, 0.700, 0.285, side * 0.105, 0.690, 0.262, 0.034, 0.026, 0x4A2E1C);
				c.limb(side * 0.105, 0.690, 0.262, side * 0.175, 0.745, 0.215, 0.024, 0.008, 0x4A2E1C);
				c.limb(side * 0.045, 0.965, 0.255, side * 0.150, 0.985, 0.215, 0.016, 0.013, 0x4A2E1C);
			}

			// Zylinder mit Band.
			c.shine = 0.25;
			c.joint(0.02, 1.17, 0, -0.06, 0, -0.10, () -> {
				c.lump(0, 0, 0, 0.235, 0.018, 0.235, 0.95, (u, v) -> BLACK);
				c.turned(0, 0, (u, v) -> v > 0.12 && v < 0.36 ? 0xC73540 : BLACK, 0, 0.145, 0.15, 0.142, 0.31, 0.155, 0.312, 0);
			});
			// Fliege.
			c.lump(-0.07, 0.50, 0.268, 0.062, 0.045, 0.022, 0.7, (u, v) -> 0xC73540);
			c.lump(0.07, 0.50, 0.268, 0.062, 0.045, 0.022, 0.7, (u, v) -> 0xC73540);
			c.ball(0, 0.50, 0.280, 0.026, 0x8F2029);
		});
	}

	private static void disco(Clay c, Pose p, int main) {
		int suit = 0x5B2D8C;
		legs(c, p, 0.56, 0.11, 0.075, suit, WHITE);
		double groove = Math.sin(p.time * 4) * 0.05 * (1 - p.swing);
		c.joint(0, 0.56, 0, 0, 0, groove + p.step(0) * 0.05, () -> {
			c.lump(0, 0.27, 0, 0.225, 0.31, 0.145, 0.72, (u, v) -> suit);
			c.lump(0, 0.36, 0.055, 0.085, 0.20, 0.105, 0.8, (u, v) -> WHITE);

			for (int side : SIDES) {
				// Breiter Kragen und Goldkette.
				c.limb(side * 0.04, 0.54, 0.13, side * 0.155, 0.43, 0.15, 0.040, 0.012, light(suit, 0.35));
				c.limb(side * 0.085, 0.53, 0.14, 0, 0.36, 0.170, 0.012, 0.012, 0xF6C341);
				boolean right = side < 0;
				double dance = (1 - p.swing) * (1 - p.air) * Math.max(0, Math.sin(p.time * 2)) * (right ? 1 : 0);
				double swing = p.step(side > 0 ? Math.PI : 0) * 0.9 - (right ? p.punch() : 0);
				c.joint(side * 0.235, 0.50, 0, swing, 0, side * (0.22 + p.air * 0.9 + dance * 2.1), () -> {
					c.limb(0, 0, 0, 0, -0.24, 0.01, 0.070, 0.060, suit);
					c.limb(0, -0.24, 0.01, 0, -0.46, 0.05, 0.060, 0.078, suit);
					c.ball(0, -0.52, 0.06, 0.055, WHITE);
				});
			}

			c.shine = 0.8;
			c.ball(0, 0.345, 0.182, 0.034, 0xF6C341);
			c.limb(0, 0.56, 0, 0, 0.66, 0, 0.060, 0.055, 0x8A93A0);
			c.joint(0, 0.90, 0, p.pitch * 0.6, p.head * 0.8, 0, () -> {
				mirrors(c, p, main);
				sunglasses(c, 0.055, 0.275, 0.115, 0.098, 0.16);
				smile(c, -0.105, 0.278, 0.085, 0.035, 0.013, 0.015);
			});
		});
	}

	/** Kugel aus einzelnen Spiegeln, die reihum aufblitzen. */
	private static void mirrors(Clay c, Pose p, int main) {
		c.ball(0, 0, 0, 0.268, dark(main, 0.55));
		c.shine = 0;

		for (int row = 0; row < 9; row++) {
			double up = (row + 0.5) / 9 * Math.PI - Math.PI / 2;
			int count = Math.max(3, (int) Math.round(18 * Math.cos(up)));

			for (int i = 0; i < count; i++) {
				double angle = i * 2 * Math.PI / count;
				double x = Math.cos(up) * Math.cos(angle);
				double y = Math.sin(up);
				double z = Math.cos(up) * Math.sin(angle);
				double flash = Math.pow(0.5 + 0.5 * Math.sin(p.time * (2 + 2 * WingBuilder.noise(row * 40 + i)) + i * 2.4 + row), 6);
				int tint = StyleConfig.hsv(WingBuilder.noise(row * 50 + i));
				int color = mix(mix(main, tint, 0.28), 0xFFFFFF, flash * 0.9);
				c.joint(x * 0.272, y * 0.272, z * 0.272, -up, Math.PI / 2 - angle, 0, () -> c.tile(0.040, 0.041, color));
			}
		}

		c.shine = 0.18;
	}

	private static void banana(Clay c, Pose p, int main) {
		int tip = 0x5B4224;
		legs(c, p, 0.36, 0.09, 0.042, dark(main, 0.18), SHOE);
		c.shine = 0.30;
		c.joint(0, 0.34, 0, 0, 0, p.step(0) * 0.08 + Math.sin(p.time * 1.8) * 0.03, () -> {
			arms(c, p, 0.58, 0.21, 0.36, 0.034, dark(main, 0.10), WHITE);

			c.bent(1.28, Morphs::bow, Morphs::thick, main);

			// Kanten der Schale und die dunklen Enden.
			for (int side : SIDES) {
				for (int i = 2; i < 10; i++) {
					double from = i / 12.0;
					double to = (i + 1) / 12.0;
					c.limb(side * thick(from) * 0.94, from * 1.28, bow(from) + 0.06, side * thick(to) * 0.94, to * 1.28, bow(to) + 0.06, 0.020, 0.020, dark(main, 0.16));
				}
			}

			c.limb(0, 1.28, bow(1), 0, 1.44, bow(1) - 0.09, 0.060, 0.050, dark(main, 0.25));
			c.ball(0, 1.47, bow(1) - 0.10, 0.056, tip);
			c.ball(0, -0.03, bow(0), 0.085, 0.05, 0.085, tip);
			c.ball(0.13, 0.33, bow(0.26) + 0.165, 0.026, 0.040, 0.018, dark(main, 0.45));
			c.ball(-0.08, 0.24, bow(0.19) + 0.172, 0.020, 0.028, 0.014, dark(main, 0.45));
			eyes(c, p, 0.88, bow(0.69) + 0.185, 0.088, 0.066, main);
			smile(c, 0.70, bow(0.55) + 0.215, 0.090, 0.045, 0.013, 0.020);
			cheeks(c, 0.755, bow(0.59) + 0.190, 0.140, 0.028);
		});
	}

	private static double bow(double t) {
		double out = 2 * t - 1;
		return 0.07 - 0.20 * out * out;
	}

	private static double thick(double t) {
		return 0.075 + 0.155 * Math.sqrt(Math.max(0, Math.sin(Math.PI * (0.06 + 0.86 * t))));
	}

	private static void burger(Clay c, Pose p, int main) {
		legs(c, p, 0.36, 0.16, 0.050, dark(main, 0.20), 0xD8343A);
		c.joint(0, 0.34, 0, 0, 0, p.step(0) * 0.07, () -> {
			arms(c, p, 0.40, 0.46, 0.34, 0.036, dark(main, 0.10), WHITE);
			c.lump(0, 0.11, 0, 0.43, 0.13, 0.43, 0.85, (u, v) -> v > 0.70 ? light(main, 0.45) : main);
			c.lump(0, 0.27, 0, 0.455, 0.085, 0.455, 0.80, (u, v) -> mix(0x5E3520, 0x3B2013, WingBuilder.noise((int) (u * 20) * 17 + (int) (v * 14) * 5)));
			// Käse hängt an vier Ecken herunter.
			c.joint(0, 0.355, 0, 0, Math.PI / 4, 0, () -> c.lump(0, 0, 0, 0.43, 0.022, 0.43, 0.30, (u, v) -> 0xFFB92E));

			for (int i = 0; i < 4; i++) {
				double a = i * Math.PI / 2;
				c.limb(Math.cos(a) * 0.43, 0.35, Math.sin(a) * 0.43, Math.cos(a) * 0.475, 0.25, Math.sin(a) * 0.475, 0.055, 0.012, 0xFFB92E);
			}

			c.lump(0, 0.405, 0, 0.42, 0.040, 0.42, 0.90, (u, v) -> 0xDE3B33);

			for (int i = 0; i < 22; i++) {
				double a = i * Math.PI / 11;
				double wave = Math.sin(i * 2.3) * 0.022 + Math.sin(p.time * 5 + i) * 0.006 * (1 + p.swing * 3);
				c.ball(Math.cos(a) * 0.42, 0.455 + wave, Math.sin(a) * 0.42, 0.085, 0.034, 0.085, i % 2 == 0 ? 0x6CC24A : 0x8BD65C);
			}

			double hop = p.air * 0.10 + p.swing * 0.03 * Math.abs(Math.sin(p.limb * 0.66));
			c.joint(0, 0.48 + hop, 0, 0, 0, 0, () -> {
				c.shine = 0.45;
				c.turned(0, 0, (u, v) -> v < 0.10 ? light(main, 0.45) : main, 0, 0, 0.01, 0.40, 0.09, 0.455, 0.24, 0.40, 0.37, 0.25, 0.43, 0);
				c.shine = 0.18;

				for (int i = 0; i < 26; i++) {
					double angle = i * 2.39996;
					double radius = 0.05 + 0.34 * Math.sqrt(i / 26.0);
					double y = 0.43 - 0.19 * Math.pow(radius / 0.40, 2.2);

					if (Math.sin(angle) > 0.35 && radius > 0.22) {
						continue;
					}

					c.ball(Math.cos(angle) * radius, y, Math.sin(angle) * radius, 0.019, 0.012, 0.024, 0xFFF1CC);
				}

				eyes(c, p, 0.20, 0.405, 0.135, 0.080, main);
				smile(c, 0.065, 0.448, 0.090, 0.035, 0.013, 0.015);
				cheeks(c, 0.095, 0.400, 0.235, 0.034);
			});
		});
	}

	private static void axolotl(Clay c, Pose p, int main) {
		int gill = 0xE2507F;
		c.shine = 0.35;

		for (int side : SIDES) {
			double swing = p.step(side > 0 ? 0 : Math.PI) * 0.8;
			c.joint(side * 0.16, 0.22, 0, swing, 0, 0, () -> {
				c.limb(0, 0, 0, side * 0.02, -0.15, 0.03, 0.085, 0.062, dark(main, 0.08));

				for (int toe : TOES) {
					c.ball(side * 0.02 + toe * 0.045, -0.190, 0.095, 0.030, 0.024, 0.042, dark(main, 0.08));
				}
			});
		}

		c.joint(0, 0.20, 0, p.air * -0.2, 0, p.step(0) * 0.08, () -> {
			c.lump(0, 0.28, 0, 0.245, 0.32 + p.breath(), 0.22, 1, belly(main, light(main, 0.65), 1.10, 0.08, 0.86));
			double wave = Math.sin(p.time * 2.4) * 0.16 + p.step(0) * 0.4;
			double x = 0;
			double z = -0.16;

			for (int i = 0; i < 6; i++) {
				double bend = wave * (i + 1) * 0.45;
				double nextX = x + Math.sin(bend) * 0.11;
				double nextZ = z - Math.cos(bend) * 0.11;
				double y = 0.14 - i * 0.012;
				c.limb(x, y, z, nextX, y - 0.012, nextZ, 0.105 - i * 0.014, 0.091 - i * 0.014, main);
				c.ball((x + nextX) / 2, y + 0.08, (z + nextZ) / 2, 0.018, 0.085 - i * 0.008, 0.075, light(gill, 0.25));
				x = nextX;
				z = nextZ;
			}

			for (int side : SIDES) {
				double swing = p.step(side > 0 ? Math.PI : 0) * 0.7 - (side < 0 ? p.punch() : 0) - p.air * 0.8;
				c.joint(side * 0.20, 0.42, 0.06, swing, 0, side * 0.45, () -> {
					c.limb(0, 0, 0, 0, -0.20, 0.05, 0.055, 0.045, main);

					for (int toe : TOES) {
						c.ball(toe * 0.036, -0.240, 0.075, 0.022, light(main, 0.2));
					}
				});
			}

			c.joint(0, 0.58, 0.03, p.pitch * 0.5, p.head * 0.8, 0, () -> {
				c.lump(0, 0.18, 0, 0.395, 0.255, 0.285, 0.92, (u, v) -> v < 0.34 ? light(main, 0.55) : main);

				for (int side : SIDES) {
					for (int i = 0; i < 3; i++) {
						double lift = 0.62 - i * 0.55 + Math.sin(p.time * 2 + i) * 0.07 + p.air * 0.3;
						double fromY = 0.30 - i * 0.10;
						double endX = side * (0.34 + 0.27 * Math.cos(lift));
						double endY = fromY + 0.27 * Math.sin(lift);
						c.limb(side * 0.33, fromY, -0.05, endX, endY, -0.12, 0.040, 0.020, main);

						for (int k = 1; k < 6; k++) {
							double t = k / 5.0;
							double bx = side * 0.33 + (endX - side * 0.33) * t;
							double by = fromY + (endY - fromY) * t;
							c.ball(bx, by + 0.030, -0.06 - 0.07 * t, 0.030, 0.042, 0.022, gill);
							c.ball(bx, by - 0.026, -0.06 - 0.07 * t, 0.028, 0.034, 0.020, gill);
						}
					}
				}

				eyes(c, p, 0.215, 0.255, 0.225, 0.058, main);
				smile(c, 0.105, 0.292, 0.130, 0.050, 0.012, 0.035);
				cheeks(c, 0.120, 0.250, 0.235, 0.042);
			});
		});
	}

	private static void bee(Clay c, Pose p, int main) {
		double float1 = 0.34 + Math.sin(p.time * 2.6) * 0.045 + p.air * 0.1;
		c.joint(0, float1, 0, p.swing * 0.22, 0, p.step(0) * 0.05, () -> {
			c.lump(0, 0.42, -0.02, 0.36, 0.40, 0.34, 1, (u, v) -> v > 0.16 && v < 0.30 || v > 0.42 && v < 0.55 ? 0x2A2320 : main);
			c.limb(0, 0.04, -0.02, 0, -0.07, -0.04, 0.050, 0.008, 0x2A2320);

			for (int side : SIDES) {
				double beat = Math.sin(p.time * 46) * 0.38;
				c.joint(side * 0.13, 0.68, -0.27, 0, side * 0.45, side * (0.65 + beat), () -> {
					c.shine = 0.7;
					c.ball(side * 0.25, 0.10, 0, 0.27, 0.155, 0.020, 0xDDF1FF);
					c.ball(side * 0.18, -0.09, 0, 0.185, 0.105, 0.018, 0xC9E6FA);
					c.shine = 0.18;
				});
				double swing = p.step(side > 0 ? 0 : Math.PI) * 0.4;
				c.joint(side * 0.14, 0.09, 0.06, swing + 0.25, 0, 0, () -> {
					c.limb(0, 0, 0, 0, -0.14, 0, 0.030, 0.026, 0x2A2320);
					c.ball(0, -0.17, 0.02, 0.045, 0.034, 0.058, 0x2A2320);
				});
				c.joint(side * 0.30, 0.46, 0.14, -0.7 - (side < 0 ? p.punch() : 0), 0, side * 0.3, () -> {
					c.limb(0, 0, 0, 0, -0.17, 0, 0.030, 0.026, 0x2A2320);
					c.ball(0, -0.20, 0, 0.046, WHITE);
				});
			}

			c.joint(0, 0.80, 0.02, p.pitch * 0.6, p.head * 0.8, 0, () -> {
				c.ball(0, 0.20, 0, 0.285, 0.265, 0.265, main);

				for (int side : SIDES) {
					double sway = Math.sin(p.time * 3.1 + side) * 0.02;
					c.limb(side * 0.09, 0.43, 0.03, side * 0.14, 0.57, 0.07 + sway, 0.016, 0.014, 0x2A2320);
					c.limb(side * 0.14, 0.57, 0.07 + sway, side * 0.20, 0.62, 0.13 + sway, 0.014, 0.012, 0x2A2320);
					c.ball(side * 0.205, 0.625, 0.14 + sway, 0.036, 0x2A2320);
				}

				eyes(c, p, 0.235, 0.235, 0.115, 0.076, main);
				smile(c, 0.095, 0.252, 0.080, 0.040, 0.012, 0.020);
				cheeks(c, 0.130, 0.235, 0.180, 0.036);
			});
		});
	}

	private static void ghost(Clay c, Pose p, int main) {
		double up = 0.20 + Math.sin(p.time * 1.9) * 0.05;
		c.shine = 0.12;
		c.joint(0, up, 0, p.swing * 0.25, 0, p.step(0) * 0.05, () -> {
			c.turned(0, 0, (u, v) -> mix(0xAFC0EA, main, Math.min(1, v * 1.7)), 0.10, 0, 0.11, 0.30, 0.13, 0.385, 0.45, 0.345, 0.85, 0.335, 1.14, 0.265, 1.28, 0.14, 1.33, 0);

			for (int i = 0; i < 9; i++) {
				// Der Saum wabert in Wellen.
				double a = i * 2 * Math.PI / 9;
				double wave = Math.sin(p.time * 3.2 + i * 1.4) * 0.035;
				c.ball(Math.cos(a) * 0.275, 0.11 + wave, Math.sin(a) * 0.275, 0.120, 0.135, 0.120, mix(0xAFC0EA, main, 0.15));
			}

			for (int side : SIDES) {
				double lift = Math.sin(p.time * 2.3 + side) * 0.14;
				c.joint(side * 0.29, 0.72, 0.08, -0.95 + lift - (side < 0 ? p.punch() * 0.7 : 0) - p.air * 0.5, 0, side * 0.35, () -> {
					c.limb(0, 0, 0, side * 0.02, -0.22, 0.02, 0.085, 0.070, main);
					c.ball(side * 0.02, -0.26, 0.02, 0.078, main);
				});
			}

			double blink = p.time % 4.1 < 0.14 ? 0.15 : 1;
			double lookX = Math.max(-0.4, Math.min(0.4, p.head * 0.5)) * 0.10;

			for (int side : SIDES) {
				c.ball(side * 0.115 + lookX, 0.95, 0.292, 0.058, 0.088 * blink, 0.040, BLACK);
				c.ball(side * 0.115 + lookX + 0.018, 0.985, 0.328, 0.017, WHITE);
			}

			double mouth = 0.6 + 0.4 * Math.sin(p.time * 1.3);
			c.ball(lookX, 0.765, 0.322, 0.052, 0.030 + 0.035 * mouth, 0.028, 0x3A3550);
			c.ball(lookX, 0.742, 0.338, 0.030, 0.018, 0.020, 0xF0728F);
			cheeks(c, 0.830, 0.305, 0.190, 0.038);
		});
	}

	private static void robot(Clay c, Pose p, int main) {
		int steel = dark(main, 0.45);
		int glow = 0x3CF2FF;
		c.shine = 0.5;

		for (int side : SIDES) {
			double swing = p.step(side > 0 ? 0 : Math.PI) * 0.9 + p.air * 0.3 * side;
			c.joint(side * 0.15, 0.40, 0, swing, 0, 0, () -> {
				c.limb(0, 0, 0, 0, -0.28, 0, 0.055, 0.055, steel);
				c.ball(0, -0.14, 0.01, 0.072, main);
				c.lump(0, -0.335, 0.045, 0.105, 0.062, 0.165, 0.40, (u, v) -> main);
			});
		}

		c.joint(0, 0.40, 0, 0, 0, p.step(0) * 0.04, () -> {
			c.lump(0, 0.26, 0, 0.29, 0.27, 0.20, 0.34, (u, v) -> main);
			c.lump(0, 0.29, 0.185, 0.17, 0.13, 0.030, 0.40, (u, v) -> steel);

			for (int i = 0; i < 3; i++) {
				// Lämpchen laufen der Reihe nach durch.
				boolean lit = (int) (p.time * 2.5) % 3 == i;
				c.ball(-0.09 + i * 0.09, 0.34, 0.212, 0.026, lit ? i == 0 ? 0xFF5A4D : i == 1 ? 0xFFD23D : 0x5BF07A : 0x39424D);
			}

			c.lump(0, 0.235, 0.212, 0.11, 0.018, 0.010, 0.5, (u, v) -> u * 20 % 2 < 1 ? glow : dark(glow, 0.4));

			for (int side : SIDES) {
				double swing = p.step(side > 0 ? Math.PI : 0) * 0.9 - (side < 0 ? p.punch() : 0) - p.air * 0.4;
				c.joint(side * 0.34, 0.43, 0, swing, 0, side * (0.14 + p.air * 0.6), () -> {
					c.ball(0, 0, 0, 0.078, steel);
					c.limb(side * 0.02, -0.03, 0, side * 0.03, -0.22, 0, 0.045, 0.045, steel);
					c.lump(side * 0.03, -0.30, 0.02, 0.070, 0.095, 0.075, 0.40, (u, v) -> main);

					for (int claw : SIDES) {
						c.limb(side * 0.03 + claw * 0.035, -0.38, 0.03, side * 0.03 + claw * 0.050, -0.46, 0.05, 0.022, 0.016, steel);
					}
				});
			}

			c.limb(0, 0.50, 0, 0, 0.60, 0, 0.070, 0.070, steel);
			c.joint(0, 0.60, 0, p.pitch * 0.6, p.head * 0.9, 0, () -> {
				c.lump(0, 0.22, 0, 0.31, 0.215, 0.235, 0.32, (u, v) -> main);
				c.lump(0, 0.225, 0.215, 0.245, 0.155, 0.034, 0.34, (u, v) -> 0x12202B);
				double blink = p.time % 3.3 < 0.12 ? 0.12 : 1;
				double lookX = Math.max(-0.4, Math.min(0.4, p.head * 0.5)) * 0.10;

				for (int side : SIDES) {
					c.lump(side * 0.105 + lookX, 0.255, 0.250, 0.044, 0.056 * blink, 0.012, 0.45, (u, v) -> glow);
					c.limb(side * 0.30, 0.22, 0, side * 0.36, 0.22, 0, 0.075, 0.060, steel);
				}

				for (int i = 0; i < 5; i++) {
					double x = -0.08 + i * 0.04;
					c.ball(x + lookX, 0.145 + Math.abs(i - 2) * 0.011, 0.252, 0.016, 0.014, 0.010, glow);
				}

				c.limb(0, 0.42, 0, 0, 0.56, 0, 0.018, 0.014, steel);
				c.ball(0, 0.59, 0, 0.045, p.time % 1.2 < 0.6 ? 0xFF5A4D : 0x8A2F2A);
			});
		});
	}

	private static void snowman(Clay c, Pose p, int main) {
		int scarf = 0x2F8FD8;
		c.shine = 0.10;
		double roll = p.step(0) * 0.10;
		c.joint(0, 0, 0, 0, 0, roll * 0.5, () -> {
			c.ball(0, 0.33, 0, 0.39, 0.34, 0.39, main);
			c.joint(0, 0.60, 0, 0, 0, -roll, () -> {
				c.ball(0, 0.20, 0, 0.295, 0.275, 0.295, main);

				for (int i = 0; i < 3; i++) {
					c.ball(0, 0.06 + i * 0.115, 0.268 + (i == 1 ? 0.018 : 0), 0.028, BLACK);
				}

				for (int side : SIDES) {
					// Arme aus Ästen.
					double lift = Math.sin(p.time * 2.2 + side) * 0.08 + p.air * 0.7;
					double swing = p.step(side > 0 ? Math.PI : 0) * 0.5 - (side < 0 ? p.punch() : 0);
					c.joint(side * 0.25, 0.26, 0, swing, 0, side * lift, () -> {
						c.limb(0, 0, 0, side * 0.34, 0.12, 0.03, 0.022, 0.016, 0x6B4A2E);
						c.limb(side * 0.24, 0.085, 0.02, side * 0.30, 0.20, 0.03, 0.013, 0.009, 0x6B4A2E);
						c.limb(side * 0.33, 0.115, 0.03, side * 0.43, 0.10, 0.05, 0.013, 0.009, 0x6B4A2E);
						c.limb(side * 0.33, 0.115, 0.03, side * 0.41, 0.19, 0.03, 0.013, 0.009, 0x6B4A2E);
					});
				}

				c.joint(0, 0.43, 0, p.pitch * 0.6, p.head * 0.8, 0, () -> {
					c.ball(0, 0.21, 0, 0.235, 0.225, 0.235, main);
					double blink = p.time % 3.9 < 0.14 ? 0.2 : 1;

					for (int side : SIDES) {
						c.ball(side * 0.085, 0.265, 0.208, 0.030, 0.036 * blink, 0.022, BLACK);
						c.ball(side * 0.085 + 0.010, 0.278, 0.226, 0.009, WHITE);
					}

					c.limb(0, 0.205, 0.22, 0.015, 0.190, 0.42, 0.042, 0.008, 0xFF8B2B);

					for (int i = 0; i < 6; i++) {
						double t = i / 5.0 * 2 - 1;
						c.ball(t * 0.100, 0.115 + t * t * 0.030, 0.214 - t * t * 0.018, 0.014, BLACK);
					}

					// Blecheimer als Hut, etwas schief.
					c.shine = 0.6;
					c.joint(0.02, 0.37, -0.01, -0.06, 0, -0.14, () -> {
						c.turned(0, 0, (u, v) -> v > 0.06 && v < 0.16 ? 0x6F7E8C : 0x95A6B5, 0, 0.215, 0.03, 0.212, 0.25, 0.150, 0.255, 0);
					});
					c.shine = 0.10;
				});

				for (int i = 0; i < 12; i++) {
					double a = i * Math.PI / 6;
					double b = a + Math.PI / 6;
					c.limb(Math.cos(a) * 0.19, 0.455, Math.sin(a) * 0.19, Math.cos(b) * 0.19, 0.455, Math.sin(b) * 0.19, 0.058, 0.058, i % 2 == 0 ? scarf : light(scarf, 0.7));
				}

				c.joint(-0.13, 0.43, 0.20, 0.22 + p.swing * 0.5 + Math.sin(p.time * 2.7) * 0.05, 0, -0.12, () -> c.lump(0, -0.14, 0.03, 0.058, 0.15, 0.022, 0.6,
						(u, v) -> Math.floorMod((int) (v * 8), 2) == 0 ? scarf : light(scarf, 0.7)));
			});
		});
	}

	private static void cat(Clay c, Pose p, int main) {
		int stripe = dark(main, 0.38);
		c.shine = 0.08;

		for (int i = 0; i < 4; i++) {
			int side = i % 2 == 0 ? -1 : 1;
			boolean front = i < 2;
			double swing = p.step((i == 0 || i == 3) ? 0 : Math.PI) * 0.85 - (i == 0 ? p.punch() * 0.8 : 0) + (front ? -1 : 1) * p.air * 0.7;
			c.joint(side * 0.125, 0.38, front ? 0.24 : -0.26, swing, 0, 0, () -> {
				c.limb(0, 0, 0, 0, -0.30, 0, 0.072, 0.054, main);
				c.ball(0, -0.335, 0.025, 0.068, 0.046, 0.085, WHITE);
			});
		}

		c.joint(0, 0.50, 0, 0, 0, p.step(0) * 0.03, () -> {
			c.joint(0, 0, 0, Math.PI / 2, 0, 0, () -> c.lump(0, 0, 0, 0.205, 0.42, 0.195 + p.breath(), 0.88, (u, v) -> {
				boolean top = u > 0.55 && u < 0.95;
				return top && Math.floorMod((int) (v * 15), 3) == 0 ? stripe : u > 0.12 && u < 0.38 ? light(main, 0.55) : main;
			}));
			double x = 0;
			double y = 0.06;
			double z = -0.36;
			double wave = Math.sin(p.time * 1.7);

			for (int i = 0; i < 8; i++) {
				// Schwanz zieht einen Bogen nach oben und schwingt zur Seite.
				double up = 0.25 + i * 0.22;
				double nextX = x + wave * 0.018 * i;
				double nextY = y + Math.sin(up) * 0.085;
				double nextZ = z - Math.cos(up) * 0.085;
				c.limb(x, y, z, nextX, nextY, nextZ, 0.050, 0.048, i == 7 ? WHITE : i % 3 == 1 ? stripe : main);
				x = nextX;
				y = nextY;
				z = nextZ;
			}

			c.joint(0, 0.18, 0.36, p.pitch * 0.6, p.head * 0.8, 0, () -> {
				c.ball(0, 0.14, 0.05, 0.255, 0.225, 0.215, main);
				c.ball(0, 0.065, 0.20, 0.110, 0.075, 0.075, WHITE);

				for (int side : SIDES) {
					double twitch = Math.pow(Math.max(0, Math.sin(p.time * 1.1 + side)), 30) * 0.2;
					c.limb(side * 0.150, 0.285, 0.03, side * (0.205 + twitch * 0.3), 0.460, 0.02, 0.085, 0.014, main);
					c.limb(side * 0.150, 0.295, 0.075, side * (0.195 + twitch * 0.3), 0.410, 0.060, 0.045, 0.010, 0xF2A0A8);

					for (int i = 0; i < 3; i++) {
						c.limb(side * 0.10, 0.075 - i * 0.018, 0.245, side * 0.30, 0.105 - i * 0.045, 0.215, 0.006, 0.004, WHITE);
					}
				}

				for (int i = -1; i <= 1; i++) {
					c.limb(i * 0.060, 0.345 - Math.abs(i) * 0.012, 0.115, i * 0.050, 0.270, 0.205, 0.020, 0.012, stripe);
				}

				eyes(c, p, 0.175, 0.232, 0.100, 0.056, main);
				c.ball(0, 0.100, 0.276, 0.024, 0.017, 0.016, 0xEB6F82);
				smile(c, 0.052, 0.272, 0.045, 0.018, 0.008, 0.014);
				// Halsband mit Glocke.
				for (int i = 0; i < 12; i++) {
					double a = i * Math.PI / 6;
					double b = a + Math.PI / 6;
					c.limb(Math.cos(a) * 0.165, -0.065 - Math.sin(a) * 0.03, Math.sin(a) * 0.145, Math.cos(b) * 0.165, -0.065 - Math.sin(b) * 0.03, Math.sin(b) * 0.145, 0.024, 0.024, 0x3A78E0);
				}

				c.shine = 0.7;
				c.ball(0, -0.125, 0.165, 0.040, 0xF6C341);
				c.shine = 0.08;
			});
		});
	}

	private static void mushroom(Clay c, Pose p, int main) {
		int stem = 0xF6E7CC;
		legs(c, p, 0.28, 0.12, 0.052, dark(stem, 0.18), 0x7A4E2C);
		c.joint(0, 0.26, 0, 0, 0, p.step(0) * 0.08 + Math.sin(p.time * 1.5) * 0.02, () -> {
			arms(c, p, 0.40, 0.27, 0.30, 0.036, dark(stem, 0.10), WHITE);
			c.turned(0, 0, (u, v) -> v < 0.12 ? dark(stem, 0.10) : stem, -0.02, 0, 0.02, 0.24, 0.22, 0.285, 0.50, 0.235, 0.70, 0.215, 0.72, 0);
			eyes(c, p, 0.43, 0.215, 0.095, 0.066, stem);
			smile(c, 0.285, 0.268, 0.080, 0.040, 0.012, 0.016);
			cheeks(c, 0.335, 0.235, 0.165, 0.034);
			double bounce = 1 + p.air * 0.10 + Math.sin(p.time * 2.2) * 0.012;
			c.joint(0, 0.62, 0, 0, 0, 0, () -> c.scaled(1, bounce, 1, () -> {
				c.shine = 0.45;
				c.turned(0, 0, (u, v) -> v < 0.22 ? mix(0xFFF6E4, 0xE6CFA8, Math.floorMod((int) Math.round(u * 20), 2) == 0 ? 0.6 : 0.1) : main, 0.02, 0, 0.00, 0.30, 0.00, 0.50, 0.08, 0.545, 0.26, 0.46, 0.44, 0.27, 0.52, 0);

				for (int i = 0; i < 12; i++) {
					double angle = i * 2.39996 + 0.5;
					double t = 0.10 + 0.84 * i / 12;
					double radius = 0.52 * Math.sqrt(t);
					double y = 0.51 - 0.39 * Math.pow(t, 1.25);
					double size = 0.060 + 0.028 * WingBuilder.noise(i + 2);
					c.ball(Math.cos(angle) * radius, y, Math.sin(angle) * radius, size, size * (0.45 + 0.5 * t), size, WHITE);
				}

				c.shine = 0.18;
			}));
		});
	}

	private static void donut(Clay c, Pose p, int main) {
		int dough = 0xDDA35B;
		int[] sprinkles = {0x5AD1FF, 0xFFE14D, 0x7BE36A, 0xFFFFFF, 0xB07BFF};
		legs(c, p, 0.36, 0.13, 0.046, dark(dough, 0.15), SHOE);
		c.joint(0, 0.80, 0, 0, 0, p.step(0) * 0.10 + Math.sin(p.time * 1.6) * 0.04, () -> {
			arms(c, p, -0.02, 0.46, 0.32, 0.036, dark(dough, 0.05), WHITE);
			int parts = 20;

			for (int i = 0; i < parts; i++) {
				double a = i * 2 * Math.PI / parts;
				double b = a + 2 * Math.PI / parts;
				c.limb(Math.cos(a) * 0.30, Math.sin(a) * 0.30, 0, Math.cos(b) * 0.30, Math.sin(b) * 0.30, 0, 0.175, 0.175, dough);
			}

			c.shine = 0.55;

			for (int i = 0; i < parts; i++) {
				// Glasur nur vorn, am Rand läuft sie ungleich weit herunter.
				double a = i * 2 * Math.PI / parts;
				double b = a + 2 * Math.PI / parts;
				double ra = 0.150 + 0.014 * Math.sin(i * 2.1);
				double rb = 0.150 + 0.014 * Math.sin((i + 1) % parts * 2.1);
				c.limb(Math.cos(a) * 0.30, Math.sin(a) * 0.30, 0.050, Math.cos(b) * 0.30, Math.sin(b) * 0.30, 0.050, ra, rb, main);
			}

			c.shine = 0.18;

			for (int i = 0; i < 34; i++) {
				double angle = i * 2.39996;
				double off = (WingBuilder.noise(i + 5) - 0.5) * 0.19;
				double x = Math.cos(angle) * (0.30 + off);
				double y = Math.sin(angle) * (0.30 + off);

				if (y > 0.12 && Math.abs(x) < 0.24) {
					continue;
				}

				double z = 0.050 + Math.sqrt(Math.max(0, 0.155 * 0.155 - off * off));
				double turn = WingBuilder.noise(i + 40) * Math.PI;
				c.limb(x - Math.cos(turn) * 0.022, y - Math.sin(turn) * 0.022, z, x + Math.cos(turn) * 0.022, y + Math.sin(turn) * 0.022, z, 0.011, 0.011, sprinkles[i % sprinkles.length]);
			}

			eyes(c, p, 0.320, 0.190, 0.095, 0.068, main);
			smile(c, 0.205, 0.168, 0.055, 0.025, 0.011, 0.012);
			cheeks(c, 0.240, 0.178, 0.165, 0.030);
		});
	}
}
