package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerLikeEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Totem-Pops: Eine Figur bleibt in der Haltung des Spielers stehen und verschwindet, dazu eigene Teilchen. */
public final class TotemPop {
	static final String GHOST = "totemPop";
	static final String PARTICLES = "totemParticles";
	static final String[] STYLES = {"Fläche", "Linien", "Fläche + Linien", "Hologramm", "Würfel", "Skin"};
	static final String[] ENDINGS = {"Verblassen", "Zerfallen", "Auflösen", "Einsaugen"};
	static final String[] SHAPES = {"Minecraft", "Funken", "Sterne", "Herzen", "Totems", "Blitze", "Federn", "Blüten"};
	/** Erste Bildstelle und Anzahl der Formen, siehe tools/mkwings.py. */
	private static final int[][] SLOTS = {{13, 1}, {13, 1}, {26, 1}, {27, 1}, {28, 1}, {29, 1}, {0, 6}, {21, 2}};
	private static final int SKIN = 5;
	private static final byte POP = 35;
	private static final int LIMIT = 12;
	private static final long EMIT_MS = 900;

	/** Ein Körperteil: Lage und Kasten in Modell-Pixeln, dazu die Stelle im Skin. */
	record Part(Matrix4f matrix, float x, float y, float z, float w, float h, float d, int u, int v, float grow) {
	}

	private record Ghost(Vec3d pos, List<Part> parts, Identifier skin, long start, int seed) {
	}

	private record Burst(Vec3d pos, double height, boolean ground, long start, int seed) {
	}

	private static final List<Ghost> GHOSTS = new ArrayList<>();
	private static final List<Burst> BURSTS = new ArrayList<>();
	private static final Random RANDOM = new Random();
	/** Gerade verarbeitet das Spiel einen Pop, dessen Teilchen wir ersetzen. */
	private static boolean replacing;

	private TotemPop() {
	}

	static void clear() {
		GHOSTS.clear();
		BURSTS.clear();
	}

	/** Vor der Verarbeitung im Spiel. Das Paket kommt zuerst im Netzwerk-Thread an, da passiert noch nichts. */
	public static void before(EntityStatusS2CPacket packet) {
		MinecraftClient client = MinecraftClient.getInstance();

		if (!client.isOnThread()) {
			return;
		}

		replacing = false;
		StyleConfig config = StyleConfig.get();

		if (packet.getStatus() != POP || client.world == null || !config.enabled) {
			return;
		}

		Entity entity = packet.getEntity(client.world);

		if (!(entity instanceof PlayerEntity player) || !(player == client.player ? config.totemSelf : config.totemOthers)) {
			return;
		}

		replacing = config.totemParticles && config.totemShape > 0;
		pop(player);
	}

	public static void after() {
		if (MinecraftClient.getInstance().isOnThread()) {
			replacing = false;
		}
	}

	public static boolean replacesParticles() {
		return replacing;
	}

	static void pop(PlayerEntity player) {
		StyleConfig config = StyleConfig.get();
		long now = System.currentTimeMillis();
		Vec3d pos = player.getLerpedPos(1);

		// Unsichtbare verrät auch der Geist nicht.
		if (config.totemPop && !player.isInvisible()) {
			boolean slim = false;
			Identifier skin = null;

			if (player instanceof ClientPlayerLikeEntity like) {
				SkinTextures textures = like.getSkin();
				skin = textures.comp_1626().comp_3627();
				slim = textures.comp_1629().name().equals("SLIM");
			}

			GHOSTS.add(new Ghost(pos, pose(player, slim), skin, now, RANDOM.nextInt(10_000)));
		}

		if (config.totemParticles && (config.totemShape > 0 || config.totemWave)) {
			BURSTS.add(new Burst(pos, player.getHeight(), player.isOnGround(), now, RANDOM.nextInt(10_000)));
		}

		while (GHOSTS.size() > LIMIT) {
			GHOSTS.remove(0);
		}

		while (BURSTS.size() > LIMIT) {
			BURSTS.remove(0);
		}
	}

	static void render(Vec3d camera) {
		StyleConfig config = StyleConfig.get();
		long now = System.currentTimeMillis();
		GHOSTS.removeIf(ghost -> now - ghost.start > config.totemTime);
		BURSTS.removeIf(burst -> now - burst.start > Math.max(1200, EMIT_MS + maxLife() * 1000));

		for (Ghost ghost : GHOSTS) {
			double age = (double) (now - ghost.start) / config.totemTime;
			Matrix4f place = new Matrix4f().translate((float) (ghost.pos.x - camera.x), (float) (ghost.pos.y - camera.y),
					(float) (ghost.pos.z - camera.z));
			boolean textured = config.totemStyle == SKIN && ghost.skin != null;

			if (config.totemStyle != 1) {
				if (textured) {
					Draw.paintTextured(Draw.skin(ghost.skin), mesh -> body(mesh, ghost.parts, place, config.totemStyle, age, now / 1000.0 % 1000, ghost.seed));
				} else {
					Draw.paint(Draw.SOLID, mesh -> body(mesh, ghost.parts, place, config.totemStyle, age, now / 1000.0 % 1000, ghost.seed));
				}
			}

			Draw.paint(Draw.GLOW, mesh -> lines(mesh, ghost.parts, place, config.totemStyle, age));
		}

		if (!BURSTS.isEmpty()) {
			float yaw = (float) Math.toRadians(MinecraftClient.getInstance().gameRenderer.getCamera().getYaw());
			float pitch = (float) Math.toRadians(MinecraftClient.getInstance().gameRenderer.getCamera().getPitch());
			Vector3f right = new Vector3f((float) -Math.cos(yaw), 0, (float) -Math.sin(yaw));
			Vector3f up = new Vector3f((float) (-Math.sin(yaw) * Math.sin(pitch)), (float) Math.cos(pitch), (float) (Math.cos(yaw) * Math.sin(pitch)));

			for (Burst burst : BURSTS) {
				Vec3d at = new Vec3d(burst.pos.x - camera.x, burst.pos.y - camera.y, burst.pos.z - camera.z);
				double seconds = (now - burst.start) / 1000.0;
				particles(at, burst.height, burst.ground, config.totemShape, seconds, burst.seed, right, up,
						mesh -> Draw.paintTextured(Draw.WING, mesh), mesh -> Draw.paintTextured(Draw.WING_GLOW, mesh));

				if (config.totemWave && seconds < 0.9) {
					Draw.paint(Draw.GLOW, mesh -> wave(mesh, at, seconds / 0.9));
				}
			}
		}
	}

	// ---------------------------------------------------------------- Haltung

	/** Dieselben Winkel wie beim Spielermodell, eingefroren im Moment des Pops. */
	private static List<Part> pose(PlayerEntity player, boolean slim) {
		float limb = player.limbAnimator.getAnimationProgress(1);
		float swing = Math.min(1, player.limbAnimator.getAmplitude(1));
		float head = (float) Math.toRadians(player.headYaw - player.bodyYaw);
		float pitch = (float) Math.toRadians(player.getPitch(1));
		boolean right = player.getMainArm() == Enum.valueOf(Arm.class, "RIGHT");
		return pose(Wings.body(player, 1), limb, swing, head, pitch, player.getHandSwingProgress(1), right, player.isInSneakingPose(), player.isGliding(), slim);
	}

	static List<Part> pose(Matrix4f body, float limb, float swing, float head, float pitch, float hand, boolean rightHanded, boolean sneaking,
			boolean gliding, boolean slim) {
		// Das Modell steht auf dem Kopf und misst in Pixeln, sein Ursprung liegt am Hals.
		Matrix4f base = new Matrix4f(body).scale(0.9375f).translate(0, sneaking ? 1.376f : 1.501f, 0).scale(-0.0625f, -0.0625f, 0.0625f);
		float power = gliding ? 0.2f : 1;
		float step = limb * 0.6662f;
		float rightArm = (float) (Math.cos(step + Math.PI) * swing * power);
		float leftArm = (float) (Math.cos(step) * swing * power);
		float rightLeg = (float) (Math.cos(step) * 1.4 * swing * power);
		float leftLeg = (float) (Math.cos(step + Math.PI) * 1.4 * swing * power);
		float[] turn = new float[2];
		float[] roll = {0.05f, -0.05f};

		if (hand > 0) {
			float reach = (float) (Math.sin((1 - Math.pow(1 - hand, 4)) * Math.PI) * 1.2 + Math.sin(hand * Math.PI) * (0.7 - pitch) * 0.75);
			float twist = (float) (Math.sin(Math.sqrt(hand) * Math.PI * 2) * 0.4);
			float tilt = (float) (Math.sin(hand * Math.PI) * -0.4);

			if (rightHanded) {
				rightArm -= reach;
				turn[0] = twist;
				roll[0] += tilt;
			} else {
				leftArm -= reach;
				turn[1] = -twist;
				roll[1] -= tilt;
			}
		}

		float down = sneaking ? 3.2f : 0;
		float lean = sneaking ? 0.4f : 0;
		float legs = sneaking ? 4 : 0;
		float arm = slim ? 3 : 4;
		List<Part> parts = new ArrayList<>();
		add(parts, joint(base, 0, sneaking ? 4.2f : 0, 0, gliding ? (float) -Math.PI / 4 : pitch, head, 0), -4, -8, -4, 8, 8, 8, 0, 0, 32, 0, 0.5f);
		add(parts, joint(base, 0, down, 0, sneaking ? 0.5f : 0, 0, 0), -4, 0, -2, 8, 12, 4, 16, 16, 16, 32, 0.25f);
		add(parts, joint(base, -5, 2 + down, 0, rightArm + lean, turn[0], roll[0]), slim ? -2 : -3, -2, -2, arm, 12, 4, 40, 16, 40, 32, 0.25f);
		add(parts, joint(base, 5, 2 + down, 0, leftArm + lean, turn[1], roll[1]), -1, -2, -2, arm, 12, 4, 32, 48, 48, 48, 0.25f);
		add(parts, joint(base, -1.95f, 12, legs, rightLeg, 0, 0), -2, 0, -2, 4, 12, 4, 0, 16, 0, 32, 0.25f);
		add(parts, joint(base, 1.95f, 12, legs, leftLeg, 0, 0), -2, 0, -2, 4, 12, 4, 16, 48, 0, 48, 0.25f);
		return parts;
	}

	static Matrix4f joint(Matrix4f base, float x, float y, float z, float pitch, float yaw, float roll) {
		return new Matrix4f(base).translate(x, y, z).rotateZ(roll).rotateY(yaw).rotateX(pitch);
	}

	static void add(List<Part> parts, Matrix4f matrix, float x, float y, float z, float w, float h, float d, int u, int v, int coatU,
			int coatV, float grow) {
		parts.add(new Part(matrix, x, y, z, w, h, d, u, v, 0));
		parts.add(new Part(matrix, x, y, z, w, h, d, coatU, coatV, grow));
	}

	// ---------------------------------------------------------------- Geist

	/** Wie weit der Geist gerade gestiegen, gedreht und gewachsen ist. */
	private static Matrix4f motion(Matrix4f place, double age) {
		StyleConfig config = StyleConfig.get();
		double ease = 1 - (1 - age) * (1 - age);
		Matrix4f result = new Matrix4f(place).translate(0, (float) (config.totemRise / 100.0 * ease), 0)
				.rotateY((float) Math.toRadians(config.totemTurn * ease));
		float size = (float) (1 + (config.totemGrow / 100.0 - 1) * ease);
		float thin = 1;
		float high = 1;

		if (config.totemEnd == 3) {
			// Zieht sich zu einem Strahl zusammen, der nach oben schießt.
			double end = Math.max(0, (age - 0.55) / 0.45);
			thin = (float) Math.pow(1 - end, 2);
			high = (float) (1 + end * end * 1.5);
		}

		// Wächst um die Körpermitte.
		return result.translate(0, 0.9f, 0).scale(size * thin, size * high, size * thin).translate(0, -0.9f, 0);
	}

	private static double fade(double age) {
		StyleConfig config = StyleConfig.get();
		double in = Math.min(1, age * 12);
		// Beim Auflösen und Zerfallen verschwinden die Stücke einzeln.
		return config.totemEnd == 0 ? in * Math.min(1, (1 - age) * 1.6) : in * Math.min(1, (1 - age) * 6);
	}

	private static int color(double height) {
		StyleConfig config = StyleConfig.get();
		int main = config.rgb(GHOST, height * 0.3);
		return config.totemSecond == 0 ? main : WingBuilder.mix(main, second(config.totemSecond, main, height * 0.3), Math.max(0, Math.min(1, height)));
	}

	/** Zweite Farbe aus derselben Liste wie bei den Flügelspitzen. */
	private static int second(int index, int main, double phase) {
		return switch (index) {
			case 0 -> main;
			case 8 -> 0x17181E;
			case 9 -> StyleConfig.hsv((phase + System.currentTimeMillis() % 6000 / 6000.0) % 1);
			default -> StyleConfig.COLORS[index - 1];
		};
	}

	private record Face(Part part, float[] origin, float[] across, float[] down, int columns, int rows, float u, float v, float mirror, double distance) {
	}

	/** Die sechs Seiten eines Kastens: Ecke, zwei Richtungen in Pixeln und die Stelle im Skin. */
	private static void faces(List<Face> out, Part p, Matrix4f motion) {
		float g = p.grow;
		float x1 = p.x - g;
		float y1 = p.y - g;
		float z1 = p.z - g;
		float x2 = p.x + p.w + g;
		float y2 = p.y + p.h + g;
		float z2 = p.z + p.d + g;
		float sx = (x2 - x1) / p.w;
		float sy = (y2 - y1) / p.h;
		float sz = (z2 - z1) / p.d;
		Object[][] sides = {
				{new float[] {x1, y1, z1}, new float[] {sx, 0, 0}, new float[] {0, sy, 0}, p.w, p.h, p.u + p.d, p.v + p.d},
				{new float[] {x2, y1, z2}, new float[] {-sx, 0, 0}, new float[] {0, sy, 0}, p.w, p.h, p.u + p.d * 2 + p.w, p.v + p.d},
				{new float[] {x1, y1, z2}, new float[] {0, 0, -sz}, new float[] {0, sy, 0}, p.d, p.h, (float) p.u, p.v + p.d},
				{new float[] {x2, y1, z1}, new float[] {0, 0, sz}, new float[] {0, sy, 0}, p.d, p.h, p.u + p.d + p.w, p.v + p.d},
				{new float[] {x1, y1, z2}, new float[] {sx, 0, 0}, new float[] {0, 0, -sz}, p.w, p.d, p.u + p.d, (float) p.v},
				{new float[] {x1, y2, z1}, new float[] {sx, 0, 0}, new float[] {0, 0, sz}, p.w, p.d, p.u + p.d + p.w, (float) p.v}};
		Matrix4f matrix = new Matrix4f(motion).mul(p.matrix);

		for (Object[] side : sides) {
			float[] origin = (float[]) side[0];
			float[] across = (float[]) side[1];
			float[] down = (float[]) side[2];
			int columns = Math.round((float) side[3]);
			int rows = Math.round((float) side[4]);
			Vector3f corner = matrix.transformPosition(new Vector3f(origin));
			Vector3f right = matrix.transformDirection(new Vector3f(across));
			Vector3f below = matrix.transformDirection(new Vector3f(down));
			Vector3f middle = new Vector3f(corner).add(new Vector3f(right).mul(columns / 2f)).add(new Vector3f(below).mul(rows / 2f));
			// Nur Seiten, die zur Kamera zeigen; das Modell ist gespiegelt.
			Vector3f normal = new Vector3f(below).cross(right);

			if (normal.dot(middle) < 0) {
				out.add(new Face(p, origin, across, down, columns, rows, (float) side[5], (float) side[6], 1, middle.lengthSquared()));
			}
		}
	}

	/** Füllung aus kleinen Feldern, damit sie zerfallen kann. Nahe Seiten zuerst, dann scheint nichts von innen durch. */
	static void body(Mesh out, List<Part> parts, Matrix4f place, int style, double age, double time, int seed) {
		StyleConfig config = StyleConfig.get();
		Matrix4f motion = motion(place, age);
		List<Face> faces = new ArrayList<>();

		for (Part part : parts) {
			if (part.grow == 0 || style == SKIN) {
				faces(faces, part, motion);
			}
		}

		faces.sort(Comparator.comparingDouble(Face::distance));
		// Ein Skin ist erst kräftiger gut zu erkennen.
		double opacity = Math.min(1, config.totemAlpha / 100.0 * (style == SKIN ? 1.6 : 1)) * fade(age);
		double loose = config.totemEnd == 1 ? Math.max(0, age - 0.15) / 0.85 : 0;
		int number = 0;

		for (Face face : faces) {
			Matrix4f matrix = new Matrix4f(motion).mul(face.part.matrix);
			Vector3f across = matrix.transformDirection(new Vector3f(face.across));
			Vector3f down = matrix.transformDirection(new Vector3f(face.down));
			Vector3f normal = new Vector3f(down).cross(across).normalize();
			double light = style == SKIN ? 0.80 + 0.20 * Math.abs(normal.y) : 0.82 + 0.18 * normal.y;
			int cellWide = style == 3 ? 4 : 2;
			int cellHigh = style == 3 ? 1 : 2;

			for (int row = 0; row < face.rows; row += cellHigh) {
				for (int column = 0; column < face.columns; column += cellWide) {
					int id = seed + number++ * 7;
					double chance = WingBuilder.noise(id);
					int right = Math.min(face.columns, column + cellWide);
					int bottom = Math.min(face.rows, row + cellHigh);
					Vector3f corner = matrix.transformPosition(new Vector3f(face.origin[0] + face.across[0] * column + face.down[0] * row,
							face.origin[1] + face.across[1] * column + face.down[1] * row, face.origin[2] + face.across[2] * column + face.down[2] * row));
					double height = (corner.y - place.m31()) / 1.9;
					double alpha = opacity;
					double shrink = style == 4 ? 0.16 : 0;

					if (config.totemEnd == 2) {
						// Löst sich von unten nach oben auf.
						double left = height * 0.75 + 0.25 * chance - age * 1.25 + 0.20;
						alpha *= Math.max(0, Math.min(1, left * 7));
					} else if (loose > 0) {
						double gone = Math.max(0, loose * 1.5 - (0.5 * chance));
						double push = gone * gone * (0.5 + chance) * 0.9;
						double yaw = WingBuilder.noise(id + 3) * Math.PI * 2;
						corner.add((float) (normal.x * push + Math.cos(yaw) * push * 0.35), (float) (normal.y * push * 0.4 + gone * gone * (0.2 + 0.7 * WingBuilder.noise(id + 5))),
								(float) (normal.z * push + Math.sin(yaw) * push * 0.35));
						shrink = Math.max(shrink, Math.min(0.5, gone * 0.45));
						alpha *= Math.max(0, 1 - gone * 0.8);
					}

					if (style == 3) {
						// Hologramm: Zeilen und ein Streifen, der nach oben läuft.
						double sweep = (time * 0.6) % 1.4 - 0.2;
						alpha *= 0.35 + 0.75 * Math.floorMod(row + (int) Math.floor(time * 5), 2) + 0.75 * Math.max(0, 1 - Math.abs(height - sweep) * 9);
						alpha *= 0.90 + 0.10 * Math.sin(time * 41);
					} else if (style == 4) {
						alpha *= 0.55 + 0.45 * chance;
					}

					if (alpha < 0.004 || shrink >= 0.5) {
						continue;
					}

					float wide = right - column;
					float tall = bottom - row;
					int rgb = style == SKIN ? WingBuilder.mix(0xFFFFFF, color(height), 0.35) : color(height);
					int argb = StyleConfig.argb(Math.min(1, alpha), WingBuilder.shade(rgb, light));
					float in = (float) shrink;
					cell(out, corner, across, down, wide * in, tall * in, argb, face.u + column + 0.02f, face.v + row + 0.02f);
					cell(out, corner, across, down, wide * in, tall * (1 - in), argb, face.u + column + 0.02f, face.v + bottom - 0.02f);
					cell(out, corner, across, down, wide * (1 - in), tall * (1 - in), argb, face.u + right - 0.02f, face.v + bottom - 0.02f);
					cell(out, corner, across, down, wide * (1 - in), tall * in, argb, face.u + right - 0.02f, face.v + row + 0.02f);
				}
			}
		}
	}

	private static void cell(Mesh out, Vector3f corner, Vector3f across, Vector3f down, float x, float y, int argb, float u, float v) {
		out.add(corner.x + across.x * x + down.x * y, corner.y + across.y * x + down.y * y, corner.z + across.z * x + down.z * y, argb, u / 64, v / 64);
	}

	/** Leuchtende Kanten; bei der Füllung ohne Linien bleibt nur der weiche Schein. */
	static void lines(Mesh out, List<Part> parts, Matrix4f place, int style, double age) {
		StyleConfig config = StyleConfig.get();
		boolean sharp = style == 1 || style == 2 || style == 3;
		double glow = config.tune(GHOST + ".glow");

		if (!sharp && glow <= 0) {
			return;
		}

		double alpha = fade(age);

		if (config.totemEnd == 1) {
			// Die Kanten sind weg, bevor die Stücke fliegen.
			alpha *= Math.max(0, 1 - age * 2.2);
		}

		Matrix4f motion = motion(place, age);

		for (Part part : parts) {
			if (part.grow > 0) {
				continue;
			}

			Matrix4f matrix = new Matrix4f(motion).mul(part.matrix);
			Vector3f[] corners = new Vector3f[8];

			for (int i = 0; i < 8; i++) {
				float x = (i & 1) == 0 ? part.x - 0.08f : part.x + part.w + 0.08f;
				float y = (i & 2) == 0 ? part.y - 0.08f : part.y + part.h + 0.08f;
				float z = (i & 4) == 0 ? part.z - 0.08f : part.z + part.d + 0.08f;
				corners[i] = matrix.transformPosition(new Vector3f(x, y, z));
			}

			for (int i = 0; i < 8; i++) {
				for (int bit = 1; bit < 8; bit <<= 1) {
					if ((i & bit) == 0) {
						edge(out, corners[i], corners[i | bit], place.m31(), age, alpha, sharp, glow);
					}
				}
			}
		}
	}

	/** Zur Kamera gedrehter Streifen: innen hell, nach außen weich. */
	private static void edge(Mesh out, Vector3f from, Vector3f to, float ground, double age, double alpha, boolean sharp, double glow) {
		StyleConfig config = StyleConfig.get();
		Vector3f side = new Vector3f(to).sub(from).cross(new Vector3f(from).add(to).mul(0.5f));

		if (side.lengthSquared() < 1e-12) {
			return;
		}

		side.normalize();
		double low = (from.y - ground) / 1.9;
		double high = (to.y - ground) / 1.9;
		double start = alpha;
		double end = alpha;

		if (config.totemEnd == 2) {
			start *= Math.max(0, Math.min(1, (low * 0.75 + 0.32 - age * 1.25) * 7));
			end *= Math.max(0, Math.min(1, (high * 0.75 + 0.32 - age * 1.25) * 7));
		}

		float width = config.totemLine * 0.004f;

		if (sharp) {
			strip(out, from, to, side, 0, width, color(low), color(high), start, end, 0.85, 0.65);
			strip(out, from, to, side, 0, width * 0.45f, WingBuilder.mix(color(low), 0xFFFFFF, 0.35), WingBuilder.mix(color(high), 0xFFFFFF, 0.35), start, end, 0.45, 0.45);
		}

		if (glow > 0) {
			float reach = (float) (width + 0.05 * Math.sqrt(glow));
			strip(out, from, to, side, 0, reach, color(low), color(high), start * glow, end * glow, sharp ? 0.30 : 0.16, 0);
		}
	}

	private static void strip(Mesh out, Vector3f from, Vector3f to, Vector3f side, float inner, float outer, int low, int high, double start, double end,
			double middle, double rim) {
		for (int s = -1; s <= 1; s += 2) {
			float a = inner * s;
			float b = outer * s;
			out.add(from.x + side.x * a, from.y + side.y * a, from.z + side.z * a, StyleConfig.argb(start * middle, low));
			out.add(to.x + side.x * a, to.y + side.y * a, to.z + side.z * a, StyleConfig.argb(end * middle, high));
			out.add(to.x + side.x * b, to.y + side.y * b, to.z + side.z * b, StyleConfig.argb(end * rim, high));
			out.add(from.x + side.x * b, from.y + side.y * b, from.z + side.z * b, StyleConfig.argb(start * rim, low));
		}
	}

	// ---------------------------------------------------------------- Teilchen

	private static double maxLife() {
		return 2.0 * StyleConfig.get().tune(PARTICLES + ".life");
	}

	static void wave(Mesh out, Vec3d at, double age) {
		StyleConfig config = StyleConfig.get();
		double grow = 1 - Math.pow(1 - age, 3);
		double fade = (1 - age) * (1 - age);
		StyleConfig.with(PARTICLES, () -> StyleEffects.flatRing(out, at.x, at.y + 0.04, at.z, 0.3 + 2.6 * grow * config.tune(PARTICLES + ".spread"), 0.05,
				0.55, fade));
	}

	interface Layer extends java.util.function.Consumer<java.util.function.Consumer<Mesh>> {
	}

	/** Alle Teilchen eines Pops nach seconds Sekunden. right und up spannen die Bildebene auf. */
	static void particles(Vec3d at, double height, boolean ground, int shape, double seconds, int seed, Vector3f right, Vector3f up, Layer solid,
			Layer glowing) {
		StyleConfig config = StyleConfig.get();

		if (shape == 0) {
			return;
		}

		boolean light = shape == 1;
		double glow = config.tune(PARTICLES + ".glow");

		if (!light) {
			solid.accept(mesh -> flight(mesh, at, height, ground, shape, seconds, seed, right, up, 1, 1));
		}

		if (light || glow > 0) {
			glowing.accept(mesh -> {
				if (light) {
					flight(mesh, at, height, ground, shape, seconds, seed, right, up, 1.6, 1);
				}

				if (glow > 0) {
					flight(mesh, at, height, ground, -1, seconds, seed, right, up, 3.4, 0.32 * glow);
				}
			});
		}
	}

	/** shape -1 zeichnet nur den Schein um jedes Teilchen. */
	private static void flight(Mesh out, Vec3d at, double height, boolean ground, int shape, double seconds, int seed, Vector3f right, Vector3f up,
			double scale, double strength) {
		StyleConfig config = StyleConfig.get();
		int count = (int) Math.round(110 * config.tune(PARTICLES + ".count"));
		double speed = config.tune(PARTICLES + ".speed");
		double spread = config.tune(PARTICLES + ".spread");
		double gravity = 5.5 * config.tune(PARTICLES + ".gravity");
		double spin = config.tune(PARTICLES + ".spin");
		double size = config.tune(PARTICLES + ".size");

		for (int i = 0; i < count; i++) {
			int id = seed + i * 13;
			// Die meisten sofort, der Rest sprudelt nach.
			double chance = WingBuilder.noise(id);
			double age = seconds - chance * chance * EMIT_MS / 1000;
			double life = (0.9 + 1.1 * WingBuilder.noise(id + 1)) * config.tune(PARTICLES + ".life");

			if (age < 0 || age > life) {
				continue;
			}

			double part = age / life;
			double yaw = WingBuilder.noise(id + 2) * Math.PI * 2;
			double lift = WingBuilder.noise(id + 3);
			double push = (1.2 + 3.4 * WingBuilder.noise(id + 4)) * speed;
			double drag = 1.6;
			double travel = (1 - Math.exp(-age * drag)) / drag;
			double x = at.x + Math.cos(yaw) * (0.25 + push * travel * spread);
			double z = at.z + Math.sin(yaw) * (0.25 + push * travel * spread);
			double y = at.y + height * (0.25 + 0.6 * WingBuilder.noise(id + 5)) + (1.0 + 4.2 * lift) * speed * travel - gravity * age * age / 2 * 0.55;
			double half = (0.055 + 0.055 * WingBuilder.noise(id + 6)) * size * Math.min(1, age * 14) * (1 - 0.55 * part * part);

			if (ground && y < at.y + half * 0.8) {
				y = at.y + half * 0.8;
			}

			double alpha = Math.min(1, (1 - part) * 3) * strength;

			if (shape == 1 || shape == -1) {
				alpha *= 0.75 + 0.25 * Math.sin(age * 17 + id);
			}

			double turn = (WingBuilder.noise(id + 7) - 0.5) * (shape == 6 ? 6 : 1.2) + (WingBuilder.noise(id + 8) - 0.5) * 9 * age * spin;
			int main = config.rgb(PARTICLES, WingBuilder.noise(id + 9));
			int rgb = WingBuilder.noise(id + 10) < 0.5 ? main : second(config.totemParticleSecond, main, WingBuilder.noise(id + 11));

			if (shape == 4) {
				// Die Totems sind schon bunt und bekommen nur einen Hauch Farbe.
				rgb = WingBuilder.mix(0xFFFFFF, rgb, 0.22);
			}

			int slot = shape == -1 ? 25 : SLOTS[shape][0] + (int) (WingBuilder.noise(id + 12) * SLOTS[shape][1]);
			double narrow = shape == 6 ? 0.42 : 1;
			double tall = shape == 6 ? 1.7 : 1;
			sprite(out, x, y, z, half * scale * narrow, half * scale * tall, turn, right, up, slot, StyleConfig.argb(alpha, rgb));
		}
	}

	private static void sprite(Mesh out, double x, double y, double z, double wide, double tall, double turn, Vector3f right, Vector3f up, int slot, int argb) {
		double cos = Math.cos(turn);
		double sin = Math.sin(turn);

		for (int i = 0; i < 4; i++) {
			double px = (i == 0 || i == 3 ? -1 : 1) * wide;
			double py = (i < 2 ? -1 : 1) * tall;
			double a = px * cos - py * sin;
			double b = px * sin + py * cos;
			out.add((float) (x + right.x * a + up.x * b), (float) (y + right.y * a + up.y * b), (float) (z + right.z * a + up.z * b), argb,
					WingBuilder.slotU(slot, i == 0 || i == 3 ? 0 : 1), WingBuilder.slotV(i < 2 ? 0 : 1));
		}
	}
}
