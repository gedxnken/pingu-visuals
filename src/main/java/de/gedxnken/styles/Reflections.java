package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Nasser Boden: jede freie Oberfläche spiegelt den eigenen Himmel. Für jeden Eckpunkt wird der
 * Blickstrahl am Boden gespiegelt und die Farbe an dieser Stelle des Panoramas genommen.
 */
final class Reflections {
	private static final int RADIUS = 18;
	private static final int UP = 3;
	private static final int DOWN = 14;
	private static final Direction TOP = Enum.valueOf(Direction.class, "UP");

	/** Oberkante einer Fläche an der Blockspalte (x, z). open heißt unter freiem Himmel, room ist der freie Platz darüber. */
	record Surface(int x, double y, int z, boolean water, boolean open, double room) {
	}

	/** Mehrere Stockwerke einer Höhle übereinander, mehr sieht man ohnehin nicht. */
	private static final int FLOORS = 2;
	private static final int SKY_ROOM = 14;

	private static List<Surface> surfaces = List.of();
	private static RenderLayer layer;
	private static int ticks;

	private Reflections() {
	}

	static void clear() {
		surfaces = List.of();
	}

	static void tick(MinecraftClient client) {
		StyleConfig config = StyleConfig.get();
		boolean mirror = config.reflections && SkyRenderer.visible();

		boolean caves = config.grid && config.gridCaves || config.rain && config.rainCaves;

		if (!mirror && !config.grid && !config.rain || !caves && !SkyRenderer.outdoors(client)) {
			surfaces = List.of();
		} else if (ticks++ % 5 == 0) {
			surfaces = scan(client.world, client.gameRenderer.getCamera().getBlockPos(), caves);
		}
	}

	private static List<Surface> scan(ClientWorld world, BlockPos center, boolean caves) {
		List<Surface> found = new ArrayList<>();
		BlockPos.Mutable pos = new BlockPos.Mutable();

		for (int x = center.getX() - RADIUS; x <= center.getX() + RADIUS; x++) {
			for (int z = center.getZ() - RADIUS; z <= center.getZ() + RADIUS; z++) {
				int dx = x - center.getX();
				int dz = z - center.getZ();

				if (dx * dx + dz * dz > RADIUS * RADIUS) {
					continue;
				}

				// Von oben nach unten: Boden ist jede volle Fläche mit Platz darüber.
				int floors = 0;
				int ceiling = Integer.MAX_VALUE;
				boolean free = false;

				for (int y = center.getY() + UP + 1; y >= center.getY() - DOWN && floors < FLOORS; y--) {
					pos.set(x, y, z);
					BlockState state = world.getBlockState(pos);
					FluidState fluid = state.isAir() ? null : state.getFluidState();
					boolean water = fluid != null && !fluid.isEmpty();
					boolean solid = !state.isAir() && (water || state.isSideSolidFullSquare(world, pos, TOP));

					if (!solid) {
						free = true;
						continue;
					}

					if (free && y <= center.getY() + UP) {
						double top = y + (water ? fluid.getHeight(world, pos) : 1);
						pos.set(x, y + 1, z);
						boolean open = world.isSkyVisible(pos);

						if (open || caves) {
							found.add(new Surface(x, top, z, water, open, open || ceiling == Integer.MAX_VALUE ? SKY_ROOM : ceiling - top));
						}

						floors++;

						// Ohne Höhlen zählt wie bisher nur der oberste Boden.
						if (!caves) {
							break;
						}
					}

					free = false;
					ceiling = y;

					if (water) {
						break;
					}
				}
			}
		}

		return found;
	}

	/** Oberflächen um die Kamera für Gitter und Regen, caves nimmt auch die unter der Erde. */
	static List<Surface> surfaces(boolean caves) {
		if (caves) {
			return surfaces;
		}

		return SkyRenderer.outdoors(MinecraftClient.getInstance()) ? surfaces.stream().filter(Surface::open).toList() : List.of();
	}

	/**
	 * Der Boden kommt vor den Spielern dran, damit sie ihn verdecken. Wasser zeichnet das Spiel erst
	 * später, darum folgt seine Spiegelung am Ende.
	 */
	static void render(Vec3d camera, boolean water) {
		if (surfaces.isEmpty() || !StyleConfig.get().reflections || !SkyRenderer.visible()) {
			return;
		}

		if (layer == null) {
			layer = Draw.reflection("reflection", SkyRenderer.TEXTURE);
		}

		double strength = StyleConfig.get().reflectionStrength / 100.0;
		double time = System.currentTimeMillis() % 1_000_000 / 1000.0;
		Draw.draw(layer, buffer -> {
			for (Surface surface : surfaces) {
				double x = surface.x - camera.x;
				double y = surface.y - camera.y;
				double z = surface.z - camera.z;

				if (y > -0.05 || surface.water != water || !surface.open) {
					continue;
				}

				// Nah an der Kamera ändert sich die Spiegelung innerhalb eines Blocks stark.
				double distance = Math.sqrt((x + 0.5) * (x + 0.5) + y * y + (z + 0.5) * (z + 0.5));
				int parts = distance < 5 ? 4 : distance < 10 ? 2 : 1;
				double step = 1.0 / parts;
				// Knapp über der Fläche; weiter weg braucht der Tiefentest mehr Abstand.
				double lift = 0.003 + 0.0006 * distance;

				for (int i = 0; i < parts; i++) {
					for (int j = 0; j < parts; j++) {
						quad(buffer, camera, x + i * step, y + lift, z + j * step, step, surface.water, strength, time);
					}
				}
			}
		});
	}

	private static void quad(BufferBuilder buffer, Vec3d camera, double x, double y, double z, double size,
			boolean water, double strength, double time) {
		double[] first = null;

		for (int corner = 0; corner < 4; corner++) {
			double cx = x + (corner >= 2 ? size : 0);
			double cz = z + (corner == 1 || corner == 2 ? size : 0);
			double[] sample = sample(cx, y, cz, camera, water, time);

			if (first == null) {
				first = sample;
			} else {
				// Über die Naht des Panoramas hinweg den kürzeren Weg nehmen.
				sample[0] -= Math.round(sample[0] - first[0]);
			}

			buffer.vertex((float) cx, (float) y, (float) cz).texture((float) sample[0], (float) sample[1])
					.color(StyleConfig.argb(sample[2] * strength, 0xFFFFFF));
		}
	}

	/** u, v und Deckkraft der Spiegelung an einem Punkt relativ zur Kamera. */
	static double[] sample(double x, double y, double z, Vec3d camera, boolean water, double time) {
		double distance = Math.sqrt(x * x + y * y + z * z);
		double wave = water ? 0.05 : 0.008;
		double worldX = x + camera.x;
		double worldZ = z + camera.z;
		double dx = x / distance + wave * Math.sin(worldX * 1.9 + worldZ * 0.7 + time * 1.7);
		double dy = Math.max(0.001, -y / distance);
		double dz = z / distance + wave * Math.sin(worldZ * 2.3 - worldX * 0.5 + time * 1.3);
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);

		double u = Math.atan2(dz, dx) / (2 * Math.PI);
		double v = Math.acos(dy / length) / Math.PI;
		// Flacher Blick spiegelt stärker, zum Rand hin blendet der Effekt aus.
		double grazing = 1 - -y / distance;
		double edge = Math.max(0, Math.min(1, (RADIUS - Math.sqrt(x * x + z * z)) / 5));
		return new double[] {u, v, (0.5 + 0.5 * grazing * grazing) * edge};
	}
}
