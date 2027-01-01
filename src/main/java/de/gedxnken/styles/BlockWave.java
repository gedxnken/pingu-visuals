package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.BlockState;
import net.minecraft.client.render.block.MovingBlockRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/** Beim Absprung heben sich die Blöcke ringsum kurz aus dem Boden. Nur gezeichnet, die Welt bleibt gleich. */
final class BlockWave {
	static final double RADIUS = 5.2;
	private static final double INNER = 0.9;
	private static final double HIGH = 0.34;
	/** Blöcke pro Sekunde und Breite des Rings. */
	private static final double SPEED = 8.5;
	private static final double WIDTH = 2.4;
	static final double SECONDS = (RADIUS - INNER + WIDTH) / SPEED;
	private static final Direction TOP = Enum.valueOf(Direction.class, "UP");

	private record Raised(BlockPos pos, double distance, MovingBlockRenderState state) {
	}

	private static List<Raised> blocks = List.of();
	private static long start;

	private BlockWave() {
	}

	static void clear() {
		blocks = List.of();
	}

	/** Wie weit ein Block zu diesem Zeitpunkt aus dem Boden ragt. */
	static double lift(double distance, double seconds) {
		double part = (seconds * SPEED - (distance - INNER)) / WIDTH;

		if (distance < INNER || distance > RADIUS || part <= 0 || part >= 1) {
			return 0;
		}

		return HIGH * StyleConfig.get().tune("jumpBlocks.size") * Math.sin(Math.PI * part) * (1 - 0.5 * distance / RADIUS);
	}

	static void start(ClientWorld world, Vec3d center) {
		List<Raised> found = new ArrayList<>();
		int reach = (int) Math.ceil(RADIUS);
		int floor = (int) Math.floor(center.y - 0.01);
		int middleX = (int) Math.floor(center.x);
		int middleZ = (int) Math.floor(center.z);

		for (int x = middleX - reach; x <= middleX + reach; x++) {
			for (int z = middleZ - reach; z <= middleZ + reach; z++) {
				double distance = Math.hypot(x + 0.5 - center.x, z + 0.5 - center.z);

				if (distance < INNER || distance > RADIUS) {
					continue;
				}

				for (int y = floor + 1; y >= floor - 2; y--) {
					BlockPos pos = new BlockPos(x, y, z);
					BlockPos above = new BlockPos(x, y + 1, z);
					BlockState state = world.getBlockState(pos);

					if (state.isSideSolidFullSquare(world, pos, TOP)) {
						// Ein Block unter einem anderen kann nicht nach oben.
						if (state.getRenderType().name().equals("MODEL")
								&& !world.getBlockState(above).isSideSolidFullSquare(world, above, TOP)) {
							found.add(new Raised(pos, distance, moving(world, state, pos, above)));
						}

						break;
					}
				}
			}
		}

		blocks = found;
		start = System.currentTimeMillis();
	}

	private static MovingBlockRenderState moving(ClientWorld world, BlockState state, BlockPos pos, BlockPos above) {
		MovingBlockRenderState moving = new MovingBlockRenderState();
		moving.fallingBlockPos = pos;
		// Das Licht kommt aus dem freien Block darüber, im Boden selbst wäre es schwarz.
		moving.entityBlockPos = above;
		moving.blockState = state;
		moving.biome = world.getBiome(pos);
		moving.world = world;
		return moving;
	}

	static void render(Vec3d camera, OrderedRenderCommandQueue queue) {
		double seconds = (System.currentTimeMillis() - start) / 1000.0;

		if (blocks.isEmpty()) {
			return;
		} else if (seconds > SECONDS) {
			blocks = List.of();
			return;
		}

		for (Raised block : blocks) {
			double lift = lift(block.distance, seconds);

			if (lift > 0.003) {
				MatrixStack matrices = new MatrixStack();
				matrices.translate((float) (block.pos.getX() - camera.x), (float) (block.pos.getY() + lift - camera.y),
						(float) (block.pos.getZ() - camera.z));
				queue.submitMovingBlock(matrices, block.state);
			}
		}
	}
}
