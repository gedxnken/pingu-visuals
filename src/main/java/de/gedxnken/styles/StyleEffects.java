package de.gedxnken.styles;

import java.util.ArrayDeque;
import java.util.Deque;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Halo, Sprungkreise und schwebende Linien-Formen. */
final class StyleEffects {
	private static final int SEGMENTS = 72;
	private static final long RING_MS = 1100;

	private record Ring(Vec3d pos, long start) {
	}

	private static final Deque<Ring> RINGS = new ArrayDeque<>();
	private static boolean wasOnGround;
	private static Vec3d lastGround;

	private StyleEffects() {
	}


	static void clear() {
		RINGS.clear();
		BlockWave.clear();
		wasOnGround = false;
	}

	static void tick(MinecraftClient client) {
		PlayerEntity player = client.player;
		boolean onGround = player.isOnGround();

		if (wasOnGround && !onGround && player.getVelocity().y > 0.05) {
			if (StyleConfig.get().jumpRings) {
				RINGS.add(new Ring(lastGround, System.currentTimeMillis()));
			}

			if (StyleConfig.get().jumpBlocks) {
				BlockWave.start(client.world, lastGround);
			}
		}

		if (onGround) {
			lastGround = player.getLerpedPos(1);
		}

		wasOnGround = onGround;
	}

	static void render(Vec3d camera) {
		MinecraftClient client = MinecraftClient.getInstance();
		StyleConfig config = StyleConfig.get();
		long now = System.currentTimeMillis();
		RINGS.removeIf(ring -> now - ring.start > RING_MS);

		if (client.player == null) {
			return;
		}

		float tick = client.getRenderTickCounter().getTickProgress(false);
		Draw.paint(Draw.GLOW, buffer -> {
			if (config.nebula) {
				StyleConfig.with("nebula", () -> Shapes.mesh(buffer, camera, now % 100_000_000 / 1000.0));
			}

			StyleConfig.with("jumpRings", () -> {
				for (Ring ring : RINGS) {
					jumpRing(buffer, ring.pos.x - camera.x, ring.pos.y - camera.y + 0.03, ring.pos.z - camera.z,
							(double) (now - ring.start) / RING_MS);
				}
			});

			Wardrobe.each(wearer -> {
				// In der Ego-Sicht säße der Halo genau in der Kamera.
				if (StyleConfig.get().halo && !wearer.inside() && !wearer.player().isInvisible()) {
					Vec3d pos = wearer.player().getLerpedPos(tick);
					double bob = Math.sin(now % 100_000 / 500.0) * 0.02;
					StyleConfig.with("halo", () -> halo(buffer, pos.x - camera.x,
							pos.y - camera.y + wearer.player().getHeight() + 0.28 + bob, pos.z - camera.z));
				}
			});
		});
	}

	/** Zwei Kreise, die nach außen laufen. age geht von 0 bis 1. */
	static void jumpRing(Mesh out, double x, double y, double z, double age) {
		Mesh buffer = out.scaled(x, y, z, StyleConfig.tuned("size"));
		double grow = 1 - (1 - age) * (1 - age);
		double fade = (1 - age) * (1 - age);
		flatRing(buffer, x, y, z, 0.25 + 2.1 * grow, 0.04, 0.28, fade);
		flatRing(buffer, x, y, z, 0.15 + 1.3 * grow, 0.025, 0.18, fade * 0.6);
	}

	static void halo(Mesh out, double x, double y, double z) {
		Mesh buffer = out.scaled(x, y, z, StyleConfig.tuned("size"));
		flatRing(buffer, x, y, z, 0.3, 0.025, 0.13, 1);

		// Dazu ein senkrechtes Band, sonst verschwindet der Ring von der Seite gesehen.
		for (int i = 0; i < SEGMENTS; i++) {
			double a = i * 2 * Math.PI / SEGMENTS;
			double b = (i + 1) * 2 * Math.PI / SEGMENTS;
			int rgb = StyleConfig.get().rgb((double) i / SEGMENTS);
			band(buffer, x, y, z, a, b, 0.3, -0.02, 0.02, 1, 1, white(rgb));
			band(buffer, x, y, z, a, b, 0.3, 0.02, 0.12, 0.7, 0, rgb);
			band(buffer, x, y, z, a, b, 0.3, -0.12, -0.02, 0, 0.7, rgb);
		}
	}

	private static void band(Mesh buffer, double x, double y, double z, double a, double b, double radius,
			double low, double high, double alphaLow, double alphaHigh, int rgb) {
		vertex(buffer, x + Math.cos(a) * radius, y + low, z + Math.sin(a) * radius, alphaLow, rgb);
		vertex(buffer, x + Math.cos(b) * radius, y + low, z + Math.sin(b) * radius, alphaLow, rgb);
		vertex(buffer, x + Math.cos(b) * radius, y + high, z + Math.sin(b) * radius, alphaHigh, rgb);
		vertex(buffer, x + Math.cos(a) * radius, y + high, z + Math.sin(a) * radius, alphaHigh, rgb);
	}

	/** Heller Kern der Breite core, beidseitig weicher Schein der Breite glow. */
	static void flatRing(Mesh buffer, double x, double y, double z, double radius, double core, double glow,
			double alpha) {
		double inner = Math.max(0, radius - core - glow);

		for (int i = 0; i < SEGMENTS; i++) {
			double a = i * 2 * Math.PI / SEGMENTS;
			double b = (i + 1) * 2 * Math.PI / SEGMENTS;
			int rgb = StyleConfig.get().rgb((double) i / SEGMENTS);
			strip(buffer, x, y, z, a, b, inner, radius - core, 0, 0.7 * alpha, rgb);
			strip(buffer, x, y, z, a, b, radius - core, radius + core, alpha, alpha, white(rgb));
			strip(buffer, x, y, z, a, b, radius + core, radius + core + glow, 0.7 * alpha, 0, rgb);
		}
	}

	private static void strip(Mesh buffer, double x, double y, double z, double a, double b, double inner,
			double outer, double alphaInner, double alphaOuter, int rgb) {
		vertex(buffer, x + Math.cos(a) * inner, y, z + Math.sin(a) * inner, alphaInner, rgb);
		vertex(buffer, x + Math.cos(b) * inner, y, z + Math.sin(b) * inner, alphaInner, rgb);
		vertex(buffer, x + Math.cos(b) * outer, y, z + Math.sin(b) * outer, alphaOuter, rgb);
		vertex(buffer, x + Math.cos(a) * outer, y, z + Math.sin(a) * outer, alphaOuter, rgb);
	}

	/** Strich zwischen zwei Punkten, der immer zur Kamera zeigt. */
	static void beam(Mesh buffer, double[] a, double[] b, double width, double alpha, int color) {
		double dx = b[0] - a[0];
		double dy = b[1] - a[1];
		double dz = b[2] - a[2];
		// Senkrecht zur Linie und zum Blick; die Kamera sitzt im Ursprung.
		double sx = dy * a[2] - dz * a[1];
		double sy = dz * a[0] - dx * a[2];
		double sz = dx * a[1] - dy * a[0];
		double length = Math.sqrt(sx * sx + sy * sy + sz * sz);

		if (length < 1e-6) {
			return;
		}

		sx *= width / length;
		sy *= width / length;
		sz *= width / length;
		vertex(buffer, a[0] - sx, a[1] - sy, a[2] - sz, alpha, color);
		vertex(buffer, a[0] + sx, a[1] + sy, a[2] + sz, alpha, color);
		vertex(buffer, b[0] + sx, b[1] + sy, b[2] + sz, alpha, color);
		vertex(buffer, b[0] - sx, b[1] - sy, b[2] - sz, alpha, color);
	}

	static void cube(Mesh buffer, double x, double y, double z, double half, double turn,
			double alpha, int rgb) {
		double cos = Math.cos(turn) * half;
		double sin = Math.sin(turn) * half;
		double[] cx = {-cos + sin, cos + sin, cos - sin, -cos - sin};
		double[] cz = {-sin - cos, sin - cos, sin + cos, -sin + cos};

		for (int i = 0; i < 4; i++) {
			int j = (i + 1) % 4;
			double shade = alpha * (i % 2 == 0 ? 1 : 0.7);
			vertex(buffer, x + cx[i], y - half, z + cz[i], shade, rgb);
			vertex(buffer, x + cx[j], y - half, z + cz[j], shade, rgb);
			vertex(buffer, x + cx[j], y + half, z + cz[j], shade, rgb);
			vertex(buffer, x + cx[i], y + half, z + cz[i], shade, rgb);
		}

		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < 4; i++) {
				vertex(buffer, x + cx[i], y + side * half, z + cz[i], alpha * (side == 1 ? 1.2 : 0.5), rgb);
			}
		}
	}

	static int white(int rgb) {
		return ((rgb >> 16 & 255) + 255) / 2 << 16 | ((rgb >> 8 & 255) + 255) / 2 << 8 | ((rgb & 255) + 255) / 2;
	}

	static void vertex(Mesh buffer, double x, double y, double z, double alpha, int rgb) {
		buffer.add((float) x, (float) y, (float) z, StyleConfig.argb(alpha * StyleConfig.tuned("strength"), rgb));
	}
}
