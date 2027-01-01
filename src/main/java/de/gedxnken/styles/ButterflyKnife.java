package de.gedxnken.styles;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Schwerter als Balisong, in der Ego-Sicht und mit F5. Drehpunkt ist der Ursprung, die Klinge zeigt nach +y,
 * die Griffe nach -y. Der erste Griff liegt in der Hand, Klinge und zweiter Griff drehen sich.
 */
public final class ButterflyKnife {
	private static final long DRAW_MS = 750;
	private static final long INSPECT_MS = 2600;

	/** Zeit (0..1), Klinge, zweiter Griff, Handgelenk; Winkel in Grad. */
	private static final double[][] DRAW = {
			{0, 180, 0, 0}, {0.35, 60, -170, -25}, {0.65, -15, -330, 20}, {0.85, 6, -368, -6}, {1, 0, -360, 0}};
	static final double[][] INSPECT = {
			{0, 0, 0, 0}, {0.14, 90, 200, 20}, {0.26, 180, 360, 35}, {0.36, 180, 360, 10}, {0.5, 40, 150, -25},
			{0.6, 0, 0, 0}, {0.7, 0, 0, 15}, {0.9, 0, 0, -375}, {1, 0, 0, -360}};

	private static long drawStart;
	private static long inspectStart;
	private static String lastItem = "";
	private static int lastSlot = -1;

	private ButterflyKnife() {
	}

	public static boolean replaces(ItemStack stack) {
		return StyleConfig.get().enabled && StyleConfig.get().butterfly && !stack.isEmpty() && DropLock.id(stack).endsWith("_sword");
	}

	static void tick(MinecraftClient client) {
		ItemStack stack = client.player.getInventory().getSelectedStack();
		int slot = client.player.getInventory().getSelectedSlot();
		String item = stack.isEmpty() ? "" : DropLock.id(stack);

		if (slot != lastSlot || !item.equals(lastItem)) {
			lastSlot = slot;
			lastItem = item;
			inspectStart = 0;
			drawStart = System.currentTimeMillis();
		}
	}

	static void inspect() {
		inspectStart = System.currentTimeMillis();
	}

	/** Klinge, zweiter Griff und Handgelenk zum jetzigen Zeitpunkt. */
	private static double[] pose(long now) {
		if (now - drawStart < DRAW_MS) {
			return keyframe(DRAW, (double) (now - drawStart) / DRAW_MS);
		} else if (now - inspectStart < INSPECT_MS) {
			return keyframe(INSPECT, (double) (now - inspectStart) / INSPECT_MS);
		}

		return new double[3];
	}

	static double[] keyframe(double[][] frames, double time) {
		for (int i = 1; i < frames.length; i++) {
			if (time <= frames[i][0]) {
				double t = (time - frames[i - 1][0]) / (frames[i][0] - frames[i - 1][0]);
				t = t * t * (3 - 2 * t);
				double[] result = new double[3];

				for (int k = 0; k < 3; k++) {
					result[k] = frames[i - 1][k + 1] + (frames[i][k + 1] - frames[i - 1][k + 1]) * t;
				}

				return result;
			}
		}

		return new double[3];
	}

	public static void render(MatrixStack matrices, OrderedRenderCommandQueue queue, ItemStack stack, boolean right,
			float swing, float equip, int light) {
		double[] pose = pose(System.currentTimeMillis());
		int side = right ? 1 : -1;
		float root = (float) Math.sqrt(swing);
		float arc = (float) Math.sin(root * Math.PI);
		float push = (float) Math.sin(swing * swing * Math.PI);

		matrices.push();
		// Schlagbewegung und Haltung wie bei normalen Items.
		matrices.translate(side * -0.4f * arc, 0.2f * (float) Math.sin(root * 2 * Math.PI),
				-0.2f * (float) Math.sin(swing * Math.PI));
		matrices.translate(side * 0.40f, -0.20f - equip * 0.6f, -0.72f);
		matrices.multiply(turn(0, 1, 0, side * (push * -20)));
		matrices.multiply(turn(0, 0, 1, side * arc * -20));
		matrices.multiply(turn(1, 0, 0, arc * -50));
		// Grundhaltung: schräg nach innen und leicht vom Betrachter weg.
		matrices.multiply(turn(0, 1, 0, side * -28));
		matrices.multiply(turn(1, 0, 0, -22));
		matrices.multiply(turn(0, 0, 1, side * (24 + pose[2])));

		int metal = metal(DropLock.id(stack));
		int neon = StyleConfig.get().rgb("butterfly", 0);
		double brightness = 0.4 + 0.6 * Math.max(light >> 4 & 15, light >> 20 & 15) / 15;

		queue.submitCustom(matrices, Draw.SOLID, (entry, consumer) -> mesh(
				(x, y, z, argb) -> consumer.vertex(x, y, z).color(argb), entry.getPositionMatrix(),
				(float) (side * pose[0]), (float) (side * pose[1]), metal, neon, brightness));
		matrices.pop();
	}

	private static Quaternionf turn(float x, float y, float z, float degrees) {
		return new Quaternionf().rotationAxis((float) Math.toRadians(degrees), x, y, z);
	}

	private static Quaternionf turn(float x, float y, float z, double degrees) {
		return turn(x, y, z, (float) degrees);
	}

	private static int metal(String id) {
		if (id.contains("netherite")) {
			return 0x5A4B66;
		} else if (id.contains("diamond")) {
			return 0x7DF0E6;
		} else if (id.contains("golden")) {
			return 0xFFD84D;
		} else if (id.contains("copper")) {
			return 0xE08A5A;
		} else if (id.contains("stone")) {
			return 0x9A9A9A;
		} else if (id.contains("wooden")) {
			return 0xB58A55;
		}

		return 0xDCE3EA;
	}

	static final String[] STYLES = {"Neon", "Fade", "Doppler", "Tiger", "Karmesin", "Eis", "Wie das Schwert"};
	/** Farben der Klinge vom Griff zur Spitze. */
	private static final int[][] FADES = {{}, {0xFFC53A, 0xFF5F8E, 0xB04DFF, 0x4D6BFF}, {0x1B2BD8, 0x0B0E2E, 0x6A1BD0, 0x1B2BD8, 0x0A0C22}, {0xFFB300, 0xFFCE3A, 0xFF9A00},
			{0x8E1020, 0xC51A2C, 0x6A0A16}, {0xF2FCFF, 0x9FE3FF, 0x4FA9FF, 0xD9F6FF}, {}};
	/** Von außen so lang wie ein Schwert. */
	private static final float THIRD = 1.3f;
	private static final int STEEL = 0xC9CED6;
	private static final int RAILS = 14;
	private static final float HANDLE = 0.40f;

	static void mesh(Mesh out, Matrix4f place, float bladeAngle, float handleAngle, int metal, int neon,
			double brightness) {
		mesh(out, place, bladeAngle, handleAngle, metal, neon, brightness, StyleConfig.get().butterflyStyle);
	}

	static void mesh(Mesh out, Matrix4f place, float bladeAngle, float handleAngle, int metal, int neon, double brightness, int style) {
		Matrix4f base = new Matrix4f(place).scale((float) StyleConfig.get().tune("butterfly.size"));
		ModelPart held = new ModelPart(out, base, new Matrix4f(), brightness);
		handle(held, -0.027f, metal, neon, style);
		latch(held, -0.027f);
		ModelPart free = new ModelPart(out, base, new Matrix4f().rotateZ((float) Math.toRadians(handleAngle)), brightness);
		handle(free, 0.027f, metal, neon, style);
		blade(new ModelPart(out, base, new Matrix4f().rotateZ((float) Math.toRadians(bladeAngle)), brightness), metal, neon, style);
	}

	/** Halbe Breite des Griffs; die Wellen sind Mulden für die Finger. */
	private static float half(double at) {
		double end = Math.min(1, Math.min(at, 1 - at) * 9);
		return (float) ((0.0215 + 0.0025 * Math.cos(at * Math.PI * 8)) * Math.sqrt(1 - (1 - end) * (1 - end) * 0.75));
	}

	private static int handleColor(int style, int metal) {
		return switch (style) {
			case 1 -> 0xB9BEC9;
			case 2 -> 0x23242E;
			case 3 -> 0x2B2218;
			case 4 -> 0x1F1C20;
			case 5 -> 0xDCE9F2;
			case 6 -> Names.mix(metal, 0x14151A, 0.55);
			default -> 0x2A2C35;
		};
	}

	/** Zwei geschwungene Schienen mit Stegen: durch die Lücken sieht man hindurch. */
	private static void handle(ModelPart part, float x, int metal, int neon, int style) {
		int color = handleColor(style, metal);
		int line = style == 0 ? neon : style == 6 ? metal : FADES[style][1];

		for (int i = 0; i < RAILS; i++) {
			double a = i / (double) RAILS;
			double b = (i + 1) / (double) RAILS;
			float ya = (float) (0.012 - a * (HANDLE + 0.012));
			float yb = (float) (0.012 - b * (HANDLE + 0.012));

			for (int side = -1; side <= 1; side += 2) {
				float outA = x + side * half(a);
				float outB = x + side * half(b);
				float rimA = outA - side * 0.004f;
				float rimB = outB - side * 0.004f;
				float inA = outA - side * 0.0125f;
				float inB = outB - side * 0.0125f;

				for (int face = -1; face <= 1; face += 2) {
					float z = face * 0.016f;
					float low = face * 0.010f;
					// Vorne flach, zur Außenkante hin abgeschrägt.
					plate(part, color, rimA, ya, z, inA, ya, z, inB, yb, z, rimB, yb, z, 0, 0, face);
					plate(part, color, outA, ya, low, rimA, ya, z, rimB, yb, z, outB, yb, low, side, 0, face);
				}

				plate(part, color, outA, ya, -0.010f, outA, ya, 0.010f, outB, yb, 0.010f, outB, yb, -0.010f, side, 0, 0);
				plate(part, color, inA, ya, -0.016f, inA, ya, 0.016f, inB, yb, 0.016f, inB, yb, -0.016f, -side, 0, 0);

				if (i > 0 && i < RAILS - 1) {
					part.glow = style == 0;
					plate(part, line, outA + side * 0.0008f, ya, -0.003f, outA + side * 0.0008f, ya, 0.003f, outB + side * 0.0008f, yb, 0.003f, outB + side * 0.0008f, yb, -0.003f, side, 0, 0);
					part.glow = false;
				}
			}
		}

		for (int i = 0; i < 6; i++) {
			float y = -0.018f - i * (HANDLE - 0.03f) / 5;
			float thick = i == 0 || i == 5 ? 0.016f : 0.009f;
			part.box(x - 0.013f, y - thick / 2 - 0.004f, -0.0125f, x + 0.013f, y + thick / 2, 0.0125f, Names.mix(color, 0xFFFFFF, 0.1));
		}

		screw(part, x, 0, 0.0095f, 0.0195f, style == 3 ? 0xE9B64A : STEEL);
		screw(part, x, -HANDLE + 0.026f, 0.0065f, 0.0175f, style == 3 ? 0xE9B64A : STEEL);
	}

	private static void latch(ModelPart part, float x) {
		part.box(x - 0.006f, -HANDLE - 0.03f, -0.005f, x + 0.006f, -HANDLE + 0.004f, 0.005f, STEEL);
		part.box(x - 0.014f, -HANDLE - 0.038f, -0.007f, x + 0.014f, -HANDLE - 0.026f, 0.007f, STEEL);
	}

	/** Runder Bolzen mit dunkler Mitte. */
	private static void screw(ModelPart part, float x, float y, float radius, float depth, int color) {
		int corners = 10;

		for (int i = 0; i < corners; i++) {
			double a = i * 2 * Math.PI / corners;
			double b = (i + 1) * 2 * Math.PI / corners;
			float ax = (float) Math.cos(a);
			float ay = (float) Math.sin(a);
			float bx = (float) Math.cos(b);
			float by = (float) Math.sin(b);
			plate(part, color, x + ax * radius, y + ay * radius, -depth, x + ax * radius, y + ay * radius, depth, x + bx * radius, y + by * radius, depth,
					x + bx * radius, y + by * radius, -depth, ax + bx, ay + by, 0);

			for (int face = -1; face <= 1; face += 2) {
				float z = face * depth;
				float inner = radius * 0.5f;
				plate(part, color, x + ax * radius, y + ay * radius, z, x + bx * radius, y + by * radius, z, x + bx * inner, y + by * inner, z, x + ax * inner, y + ay * inner, z, 0, 0, face);
				plate(part, 0x3A3D46, x + ax * inner, y + ay * inner, z, x + bx * inner, y + by * inner, z, x, y, z, x, y, z, 0, 0, face);
			}
		}
	}

	/** Fläche, die in die angegebene Richtung zeigt, egal wie herum die Ecken laufen. */
	private static void plate(ModelPart part, int rgb, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
			float outX, float outY, float outZ) {
		float ux = cx - ax, uy = cy - ay, uz = cz - az;
		float vx = dx - bx, vy = dy - by, vz = dz - bz;
		float facing = (uy * vz - uz * vy) * outX + (uz * vx - ux * vz) * outY + (ux * vy - uy * vx) * outZ;
		part.quad(rgb, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, facing < 0 ? -1 : 1);
	}

	/** Umriss der Klinge: Höhe, Rücken, Schneide. Die Spitze ist vom Rücken her angeschliffen. */
	private static final float[][] BLADE = {
			{-0.012f, -0.024f, 0.024f}, {0.028f, -0.026f, 0.026f}, {0.036f, -0.031f, 0.032f}, {0.050f, -0.033f, 0.039f}, {0.20f, -0.033f, 0.041f}, {0.29f, -0.033f, 0.041f},
			{0.325f, -0.025f, 0.039f}, {0.39f, -0.008f, 0.030f}, {0.44f, 0.005f, 0.018f}, {0.465f, 0.012f, 0.012f}};

	private static float[] outline(double y) {
		for (int i = 1; i < BLADE.length; i++) {
			if (y <= BLADE[i][0]) {
				float t = (float) ((y - BLADE[i - 1][0]) / (BLADE[i][0] - BLADE[i - 1][0]));
				return new float[] {(float) y, BLADE[i - 1][1] + (BLADE[i][1] - BLADE[i - 1][1]) * t, BLADE[i - 1][2] + (BLADE[i][2] - BLADE[i - 1][2]) * t};
			}
		}

		return BLADE[BLADE.length - 1].clone();
	}

	/** Anteil von der Rückenkante zur Schneide und wie dick die Klinge dort ist: Rücken, Grat, Hohlkehle, Grat, Schneide. */
	private static final float[][] ACROSS = {{0, 0.75f}, {0.14f, 1}, {0.22f, 0.45f}, {0.38f, 0.45f}, {0.46f, 1}, {0.80f, 0.55f}, {1, 0}};

	private static int bladeColor(int style, int metal, double along, int band) {
		if (style == 0 || style == 6) {
			return band == 2 ? Names.mix(metal, 0, 0.35) : metal;
		}

		int[] colors = FADES[style];
		double spot = Math.max(0, Math.min(0.999, along + (band - 2) * 0.03)) * (colors.length - 1);
		int rgb = Names.mix(colors[(int) spot], colors[(int) spot + 1], spot - (int) spot);

		if (style == 3) {
			double across = ACROSS[band][0];
			// Streifen quer über die Klinge, zur Schneide hin versetzt.
			rgb = Math.sin(along * 40 + across * 5 + Math.sin(along * 17) * 0.8) > 0.35 ? 0x3A2206 : rgb;
		} else if (style == 4) {
			double across = ACROSS[band][0];
			rgb = Math.abs(Math.sin(along * 21 + across * 4)) < 0.16 || Math.abs(Math.sin(along * 21 - across * 6 + 1)) < 0.14 ? 0x16060A : rgb;
		}

		return band == 2 ? Names.mix(rgb, 0, 0.3) : rgb;
	}

	private static void blade(ModelPart part, int metal, int neon, int style) {
		float bottom = BLADE[0][0];
		float top = BLADE[BLADE.length - 1][0];

		// Muster brauchen feinere Stücke als ein Verlauf.
		int slices = style == 3 || style == 4 ? 56 : 22;

		for (int i = 0; i < slices; i++) {
			double from = i / (double) slices;
			double to = (i + 1) / (double) slices;
			float[] a = outline(bottom + (top - bottom) * from);
			float[] b = outline(bottom + (top - bottom) * to);
			float thickA = 0.0095f * (float) Math.sqrt(1 - from * from * from);
			float thickB = i == slices - 1 ? 0 : 0.0095f * (float) Math.sqrt(1 - to * to * to);
			// Die Hohlkehle endet vor der Spitze und fängt erst über dem Gelenk an.
			float deepA = from > 0.14 && from < 0.66 ? 0.45f : 1;
			float deepB = to > 0.14 && to < 0.66 ? 0.45f : 1;

			for (int band = 0; band < ACROSS.length - 1; band++) {
				float[] near = ACROSS[band];
				float[] far = ACROSS[band + 1];
				int color = bladeColor(style, metal, from, band);

				for (int face = -1; face <= 1; face += 2) {
					plate(part, color, a[1] + (a[2] - a[1]) * near[0], a[0], face * thickA * (near[1] == 0.45f ? deepA : near[1]),
							a[1] + (a[2] - a[1]) * far[0], a[0], face * thickA * (far[1] == 0.45f ? deepA : far[1]),
							b[1] + (b[2] - b[1]) * far[0], b[0], face * thickB * (far[1] == 0.45f ? deepB : far[1]),
							b[1] + (b[2] - b[1]) * near[0], b[0], face * thickB * (near[1] == 0.45f ? deepB : near[1]), 0, 0, face);
				}
			}

			plate(part, bladeColor(style, metal, from, 0), a[1], a[0], -thickA * 0.75f, a[1], a[0], thickA * 0.75f, b[1], b[0], thickB * 0.75f, b[1], b[0], -thickB * 0.75f, -1, 0, 0);

			if (from > 0.1) {
				// Die Schneide: leuchtet im Neon-Design, sonst blank geschliffen.
				part.glow = style == 0;
				int edge = style == 0 ? neon : 0xF4F7FA;

				for (int face = -1; face <= 1; face += 2) {
					plate(part, edge, a[2] - 0.0045f, a[0], face * 0.0026f, a[2] + 0.001f, a[0], face * 0.0004f, b[2] + 0.001f, b[0], face * 0.0004f, b[2] - 0.0045f, b[0], face * 0.0026f, 0, 0, face);
				}

				part.glow = false;
			}
		}
	}

	/** F5: Gehört dieses Schwert jemandem, bei dem es getauscht werden soll? */
	public static boolean replaces(int player, ItemStack stack) {
		StyleConfig config = StyleConfig.get();
		MinecraftClient client = MinecraftClient.getInstance();
		return replaces(stack) && config.butterflyThird && (config.butterflyOthers || client.player != null && client.player.getId() == player);
	}

	/** matrices steht schon in der Hand, so wie das Spiel sie für ein normales Item ausrichtet. */
	public static void renderThird(MatrixStack matrices, OrderedRenderCommandQueue queue, int player, ItemStack stack, boolean right, boolean mainHand, int light) {
		MinecraftClient client = MinecraftClient.getInstance();
		// Nur das eigene Messer dreht sich mit, von anderen kennt man den Moment des Ziehens nicht.
		boolean own = mainHand && client.player != null && client.player.getId() == player;
		double[] pose = own ? pose(System.currentTimeMillis()) : new double[3];
		int side = right ? 1 : -1;
		matrices.push();
		third(matrices, side, pose[2]);
		int metal = metal(DropLock.id(stack));
		int neon = StyleConfig.get().rgb("butterfly", 0);
		double brightness = 0.4 + 0.6 * Math.max(light >> 4 & 15, light >> 20 & 15) / 15;
		queue.submitCustom(matrices, Draw.SOLID, (entry, consumer) -> mesh((x, y, z, argb) -> consumer.vertex(x, y, z).color(argb), entry.getPositionMatrix(),
				(float) (side * pose[0]), (float) (side * pose[1]), metal, neon, brightness));
		matrices.pop();
	}

	/** Lage in der Hand: Die Faust sitzt in der Mitte des Griffs, die Klinge zeigt nach vorn wie beim Schwert. */
	static void third(MatrixStack matrices, int side, double turn) {
		matrices.translate(0, -0.1f, 0.09f);
		matrices.multiply(turn(0, 1, 0, side * -90));
		matrices.multiply(turn(0, 0, 1, side * (10 + turn)));
		matrices.scale(THIRD, THIRD, THIRD);
		matrices.translate(0, 0.2f * (float) StyleConfig.get().tune("butterfly.size"), 0);
	}
}
