package de.gedxnken.styles;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

/** Spur, Orbs, Treffer-Funken, Landewelle, Block-Leuchten, Gitter und Regen. */
final class Visuals {
	static final long TRAIL_MS = 900;
	static final long SPARK_MS = 650;
	private static final long WAVE_MS = 900;
	private static final int TARGET_TICKS = 15;

	record TrailPoint(Vec3d pos, long time) {
	}

	record Spark(Vec3d pos, Vec3d speed, double size, int color, long start) {
	}

	private record Wave(Vec3d pos, double size, long start) {
	}

	private static final Deque<TrailPoint> TRAIL = new ArrayDeque<>();
	private static final List<Spark> SPARKS = new ArrayList<>();
	private static final List<Wave> WAVES = new ArrayList<>();
	private static final BlockFrame FRAME = new BlockFrame();
	private static final Random RANDOM = new Random();

	private static LivingEntity target;
	private static int targetAge;
	private static int lastHurt;
	private static double fallen;

	private Visuals() {
	}

	static void clear() {
		TRAIL.clear();
		SPARKS.clear();
		FRAME.clear();
		WAVES.clear();
		target = null;
		fallen = 0;
	}

	static void tick(MinecraftClient client) {
		StyleConfig config = StyleConfig.get();
		PlayerEntity player = client.player;
		long now = System.currentTimeMillis();
		TRAIL.removeIf(point -> now - point.time > trailMs());
		SPARKS.removeIf(spark -> now - spark.start > SPARK_MS);
		WAVES.removeIf(wave -> now - wave.start > WAVE_MS);

		Vec3d pos = player.getLerpedPos(1);

		if (config.trail) {
			// Nach einem Teleport nicht quer durch die Welt ziehen.
			if (!TRAIL.isEmpty() && TRAIL.getLast().pos.distanceTo(pos) > 8) {
				TRAIL.clear();
			}

			TRAIL.add(new TrailPoint(pos, now));
		} else {
			TRAIL.clear();
		}

		if (player.isOnGround()) {
			if (config.landingWave && fallen > 1.5) {
				WAVES.add(new Wave(pos, Math.min(7, 2 + fallen * 0.5), now));
			}

			fallen = 0;
		} else {
			fallen = Math.max(fallen, player.fallDistance);
		}

		watchHits(client, config);
	}

	/** Merkt sich das zuletzt anvisierte Wesen und reagiert, wenn es Schaden bekommt. */
	private static void watchHits(MinecraftClient client, StyleConfig config) {
		if (client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity living) {
			if (living != target) {
				target = living;
				lastHurt = living.hurtTime;
			}

			targetAge = 0;
		} else if (target != null && ++targetAge > TARGET_TICKS) {
			target = null;
		}

		if (target == null) {
			return;
		}

		if (target.hurtTime > lastHurt) {
			Hud.onHit();
			Opponents.onHit(target.getNameForScoreboard());
		}

		if (target.hurtTime > lastHurt && config.hitSparks) {
			burst(target.getLerpedPos(1).add(0, target.getHeight() * 0.6, 0));
		}

		lastHurt = target.hurtTime;
	}

	static void burst(Vec3d center) {
		SPARKS.addAll(sparks(center, RANDOM, System.currentTimeMillis()));
	}

	static List<Spark> sparks(Vec3d center, Random random, long now) {
		List<Spark> sparks = new ArrayList<>();

		for (int i = 0; i < 26; i++) {
			double yaw = random.nextDouble() * 2 * Math.PI;
			double up = random.nextDouble() * 2 - 0.7;
			double speed = 1.5 + random.nextDouble() * 3;
			sparks.add(new Spark(center, new Vec3d(Math.cos(yaw) * speed, up * speed, Math.sin(yaw) * speed),
					0.03 + random.nextDouble() * 0.05, StyleConfig.get().rgb("hitSparks", i / 26.0), now));
		}

		return sparks;
	}

	static void render(Vec3d camera) {
		MinecraftClient client = MinecraftClient.getInstance();

		if (client.player == null) {
			return;
		}

		StyleConfig config = StyleConfig.get();
		long now = System.currentTimeMillis();
		double time = now % 10_000_000 / 1000.0;
		float tick = client.getRenderTickCounter().getTickProgress(false);
		Vec3d pos = client.player.getLerpedPos(tick);
		boolean shown = !client.player.isInvisible();

		if (config.blockGlow && FRAME.update(target(client), now, config.blockGlide)) {
			// Erst schwächer ohne Tiefentest: So sieht man auch die Kanten, die andere Blöcke verdecken.
			if (config.blockGlowThrough > 0) {
				Draw.paint(config.blockNeon ? Draw.SKY_GLOW : Draw.SKY_SOLID, buffer -> frame(buffer, FRAME, camera, time, config.blockGlowThrough / 100.0));
			}

			Draw.paint(config.blockNeon ? Draw.GLOW : Draw.FLAT, buffer -> frame(buffer, FRAME, camera, time, 1));
		}

		Draw.paint(Draw.GLOW, buffer -> {
			if (config.grid) {
				StyleConfig.with("grid", () -> grid(buffer, camera, pos, time, Reflections.surfaces(config.gridCaves)));
			}

			if (config.rain) {
				StyleConfig.with("rain", () -> rain(buffer, camera, time, Reflections.surfaces(config.rainCaves)));
			}

			for (Wave wave : WAVES) {
				StyleConfig.with("landingWave", () -> wave(buffer, wave.pos.x - camera.x, wave.pos.y - camera.y,
						wave.pos.z - camera.z, wave.size, (double) (now - wave.start) / WAVE_MS));
			}

			for (Spark spark : SPARKS) {
				StyleConfig.with("hitSparks", () -> spark(buffer, camera, spark, (now - spark.start) / 1000.0));
			}

			if (shown && config.trail) {
				StyleConfig.with("trail", () -> trail(buffer, camera, TRAIL, pos, now));
			}

			if (shown && config.orbs) {
				StyleConfig.with("orbs", () -> orbs(buffer, pos.x - camera.x, pos.y - camera.y, pos.z - camera.z, time));
			}

			Wardrobe.others(wearer -> {
				Vec3d feet = wearer.player().getLerpedPos(tick);

				if (wearer.player().isInvisible()) {
					return;
				}

				if (StyleConfig.get().trail) {
					StyleConfig.with("trail", () -> trail(buffer, camera, wearer.motion().trail, feet, now));
				}

				if (StyleConfig.get().orbs) {
					StyleConfig.with("orbs", () -> orbs(buffer, feet.x - camera.x, feet.y - camera.y, feet.z - camera.z, time));
				}
			});
		});
	}

	static long trailMs() {
		return (long) (TRAIL_MS * StyleConfig.get().tune("trail.length"));
	}

	static void trail(Mesh buffer, Vec3d camera, Collection<TrailPoint> trail, Vec3d now, long time) {
		List<TrailPoint> points = new ArrayList<>(trail);

		// Der letzte Tick-Punkt liegt vor der gerade gezeichneten Position und würde zucken.
		if (!points.isEmpty()) {
			points.removeLast();
		}

		points.add(new TrailPoint(now, time));

		for (int i = 1; i < points.size(); i++) {
			TrailPoint a = points.get(i - 1);
			TrailPoint b = points.get(i);

			if (a.pos.distanceTo(b.pos) < 0.01) {
				continue;
			}

			double fadeA = Math.max(0, 1 - (double) (time - a.time) / trailMs());
			double fadeB = Math.max(0, 1 - (double) (time - b.time) / trailMs());
			int rgb = StyleConfig.get().rgb((double) i / points.size());
			ribbon(buffer, camera, a.pos, b.pos, 0.08, 0.55, 0.45 * fadeA, 0.45 * fadeB, 0, 0, rgb);
			ribbon(buffer, camera, a.pos, b.pos, 0.04, 0.10, fadeA, fadeB, fadeA, fadeB, StyleEffects.white(rgb));
		}
	}

	private static void ribbon(Mesh buffer, Vec3d camera, Vec3d a, Vec3d b, double low, double high,
			double lowA, double lowB, double highA, double highB, int rgb) {
		StyleEffects.vertex(buffer, a.x - camera.x, a.y - camera.y + low, a.z - camera.z, lowA, rgb);
		StyleEffects.vertex(buffer, b.x - camera.x, b.y - camera.y + low, b.z - camera.z, lowB, rgb);
		StyleEffects.vertex(buffer, b.x - camera.x, b.y - camera.y + high, b.z - camera.z, highB, rgb);
		StyleEffects.vertex(buffer, a.x - camera.x, a.y - camera.y + high, a.z - camera.z, highA, rgb);
	}

	static void orbs(Mesh out, double x, double y, double z, double seconds) {
		Mesh buffer = out.scaled(x, y + 1, z, StyleConfig.tuned("size"));
		double time = seconds * StyleConfig.tuned("speed");
		for (int orb = 0; orb < 3; orb++) {
			for (int tail = 0; tail < 10; tail++) {
				double t = time - tail * 0.035;
				double angle = t * 2.2 + orb * 2 * Math.PI / 3;
				double fade = 1 - tail / 10.0;
				double px = x + Math.cos(angle) * 0.95;
				double py = y + 1 + 0.35 * Math.sin(t * 1.7 + orb * 2);
				double pz = z + Math.sin(angle) * 0.95;
				int rgb = StyleConfig.get().rgb(orb / 3.0);
				StyleEffects.cube(buffer, px, py, pz, 0.055 * fade, t * 3, 0.7 * fade,
						tail == 0 ? StyleEffects.white(rgb) : rgb);

				if (tail == 0) {
					StyleEffects.cube(buffer, px, py, pz, 0.11, t * 3, 0.2, rgb);
				}
			}
		}
	}

	static void spark(Mesh buffer, Vec3d camera, Spark spark, double age) {
		double fade = Math.max(0, 1 - age * 1000 / SPARK_MS);
		double slow = (1 - Math.exp(-age * 3)) / 3;
		double x = spark.pos.x + spark.speed.x * slow - camera.x;
		double y = spark.pos.y + spark.speed.y * slow - 3 * age * age - camera.y;
		double z = spark.pos.z + spark.speed.z * slow - camera.z;
		StyleEffects.cube(buffer, x, y, z, spark.size * StyleConfig.tuned("size") * fade, age * 9, fade, StyleEffects.white(spark.color));
		StyleEffects.cube(buffer, x, y, z, spark.size * StyleConfig.tuned("size") * 2.2 * fade, age * 9, 0.3 * fade, spark.color);
	}

	static void wave(Mesh out, double x, double y, double z, double size, double age) {
		Mesh buffer = out.scaled(x, y, z, StyleConfig.tuned("size"));
		double grow = 1 - Math.pow(1 - age, 3);
		double fade = Math.max(0, 1 - age);
		double radius = 0.4 + size * grow;
		StyleEffects.flatRing(buffer, x, y + 0.03, z, radius, 0.05, 0.6, fade);
		int spikes = 40;

		for (int i = 0; i < spikes; i++) {
			double a = i * 2 * Math.PI / spikes;
			double b = a + Math.PI / spikes;
			double high = (0.25 + 0.35 * Math.abs(Math.sin(i * 2.4))) * fade * size / 4;
			int rgb = StyleConfig.get().rgb((double) i / spikes);
			StyleEffects.vertex(buffer, x + Math.cos(a) * radius, y + 0.03, z + Math.sin(a) * radius, 0.7 * fade, rgb);
			StyleEffects.vertex(buffer, x + Math.cos(b) * radius, y + 0.03, z + Math.sin(b) * radius, 0.7 * fade, rgb);
			StyleEffects.vertex(buffer, x + Math.cos(b) * radius, y + 0.03 + high, z + Math.sin(b) * radius, 0, rgb);
			StyleEffects.vertex(buffer, x + Math.cos(a) * radius, y + 0.03 + high, z + Math.sin(a) * radius, 0, rgb);
		}
	}

	/** Umriss des angeschauten Blocks in Weltkoordinaten oder null. */
	private static double[] target(MinecraftClient client) {
		if (!(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType().name().equals("MISS")) {
			return null;
		}

		BlockPos block = hit.getBlockPos();
		BlockState state = client.world.getBlockState(block);
		VoxelShape shape = state.getOutlineShape(client.world, block);

		if (state.isAir() || shape.isEmpty()) {
			return null;
		}

		Box box = shape.getBoundingBox();
		return new double[] {block.getX() + box.minX, block.getY() + box.minY, block.getZ() + box.minZ,
				block.getX() + box.maxX, block.getY() + box.maxY, block.getZ() + box.maxZ};
	}

	static void frame(Mesh buffer, BlockFrame frame, Vec3d camera, double time, double strength) {
		StyleConfig config = StyleConfig.get();
		double pulse = config.blockPulse ? 0.65 + 0.35 * Math.sin(time * 4) : 0.9;
		StyleConfig.with("blockGlow", () -> boxGlow(buffer, frame.get(0) - camera.x, frame.get(1) - camera.y,
				frame.get(2) - camera.z, frame.get(3) - camera.x, frame.get(4) - camera.y, frame.get(5) - camera.z,
				strength * pulse * frame.alpha(), config.blockGlowThickness, config.blockGlowFill / 100.0));
	}

	/** Leuchtkanten: auf jeder Fläche ein Streifen, der von der Kante nach innen ausläuft. */
	static void boxGlow(Mesh buffer, double x1, double y1, double z1, double x2, double y2, double z2,
			double alpha, int thickness, double fill) {
		double[] low = {x1 - 0.003, y1 - 0.003, z1 - 0.003};
		double[] high = {x2 + 0.003, y2 + 0.003, z2 + 0.003};
		boolean neon = StyleConfig.get().blockNeon;
		int rgb = neon ? StyleConfig.get().rgb(0) : StyleConfig.calm(StyleConfig.get().rgb(0));
		double shine = neon ? 0.5 : 0.16;
		double core = neon ? 0.8 : 0.7;
		double wide = neon ? 0.10 + 0.03 * thickness : 0.06 + 0.02 * thickness;

		for (int axis = 0; axis < 3; axis++) {
			int u = (axis + 1) % 3;
			int v = (axis + 2) % 3;
			double glow = Math.min(wide, Math.min(high[u] - low[u], high[v] - low[v]) / 2);

			for (int side = 0; side < 2; side++) {
				double plane = side == 0 ? low[axis] : high[axis];
				double[][] outer = {{low[u], low[v]}, {high[u], low[v]}, {high[u], high[v]}, {low[u], high[v]}};

				for (int i = 0; i < 4 && fill > 0; i++) {
					corner(buffer, axis, plane, outer[i], alpha * fill, rgb);
				}

				for (int layer = 0; layer < 2; layer++) {
					double inset = layer == 0 ? glow : Math.min(glow, neon ? 0.009 * thickness : 0.008 + 0.011 * thickness);
					double strength = alpha * (layer == 0 ? shine : core);
					double[][] inner = {{low[u] + inset, low[v] + inset}, {high[u] - inset, low[v] + inset},
							{high[u] - inset, high[v] - inset}, {low[u] + inset, high[v] - inset}};

					for (int i = 0; i < 4; i++) {
						int j = (i + 1) % 4;
						corner(buffer, axis, plane, outer[i], strength, rgb);
						corner(buffer, axis, plane, outer[j], strength, rgb);
						corner(buffer, axis, plane, inner[j], layer == 0 ? 0 : strength, rgb);
						corner(buffer, axis, plane, inner[i], layer == 0 ? 0 : strength, rgb);
					}
				}
			}
		}
	}

	private static void corner(Mesh buffer, int axis, double plane, double[] uv, double alpha, int rgb) {
		double[] point = new double[3];
		point[axis] = plane;
		point[(axis + 1) % 3] = uv[0];
		point[(axis + 2) % 3] = uv[1];
		StyleEffects.vertex(buffer, point[0], point[1], point[2], alpha, rgb);
	}

	/** Neon-Linien auf den Blockkanten mit einer Welle, die vom Spieler wegläuft. */
	static void grid(Mesh buffer, Vec3d camera, Vec3d player, double seconds, List<Reflections.Surface> surfaces) {
		double time = seconds * StyleConfig.tuned("speed");

		for (Reflections.Surface surface : surfaces) {
			double distance = Math.hypot(surface.x() + 0.5 - player.x, surface.z() + 0.5 - player.z);
			double pulse = Math.pow(0.5 + 0.5 * Math.cos(distance * 0.55 - time * 3), 6);
			double alpha = Math.max(0, 1 - distance / 17) * (0.22 + 0.78 * pulse);

			if (alpha < 0.02) {
				continue;
			}

			double x = surface.x() - camera.x;
			double y = surface.y() - camera.y + 0.012;
			double z = surface.z() - camera.z;
			int rgb = StyleConfig.get().rgb(distance / 17);
			line(buffer, x, y, z, x + 1, z, alpha, rgb);
			line(buffer, x, y, z, x, z + 1, alpha, rgb);
		}
	}

	/** Linie am Boden mit weichem Rand, entlang einer Achse. */
	private static void line(Mesh buffer, double x1, double y, double z1, double x2, double z2, double alpha,
			int rgb) {
		boolean alongX = x2 > x1;

		for (int side = -1; side <= 1; side += 2) {
			double dx = alongX ? 0 : side * 0.06;
			double dz = alongX ? side * 0.06 : 0;
			StyleEffects.vertex(buffer, x1, y, z1, alpha, rgb);
			StyleEffects.vertex(buffer, x2, y, z2, alpha, rgb);
			StyleEffects.vertex(buffer, x2 + dx, y, z2 + dz, 0, rgb);
			StyleEffects.vertex(buffer, x1 + dx, y, z1 + dz, 0, rgb);
		}
	}

	/** Tropfen fallen auf die freien Oberflächen und lösen dort kleine Ringe aus. */
	static void rain(Mesh buffer, Vec3d camera, double seconds, List<Reflections.Surface> surfaces) {
		double time = seconds * StyleConfig.tuned("speed");

		for (Reflections.Surface surface : surfaces) {
			int seed = surface.x() * 73428767 ^ surface.z() * 912931;
			double offset = (seed >>> 8 & 1023) / 1024.0;
			double cycle = time * 0.55 + offset;
			double t = cycle - Math.floor(cycle);
			// Nicht jede Spalte und jede Runde bekommt einen Tropfen.
			long round = (long) Math.floor(cycle);

			if ((seed + round * 31 & 3) != 0) {
				continue;
			}

			double x = surface.x() + 0.15 + (seed >>> 3 & 63) / 90.0 - camera.x;
			double z = surface.z() + 0.15 + (seed >>> 17 & 63) / 90.0 - camera.z;
			double ground = surface.y() - camera.y + 0.02;
			int rgb = StyleConfig.get().rgb(offset);

			if (t < 0.7) {
				// In Höhlen fällt der Tropfen von der Decke statt durch sie hindurch.
				double y = ground + Math.min(14, Math.max(0.5, surface.room() - 0.9)) * (1 - t / 0.7);
				double length = Math.hypot(x, z);
				double sideX = length < 0.01 ? 0.015 : -z / length * 0.015;
				double sideZ = length < 0.01 ? 0 : x / length * 0.015;
				StyleEffects.vertex(buffer, x - sideX, y, z - sideZ, 0.8, rgb);
				StyleEffects.vertex(buffer, x + sideX, y, z + sideZ, 0.8, rgb);
				StyleEffects.vertex(buffer, x + sideX, y + 0.9, z + sideZ, 0, rgb);
				StyleEffects.vertex(buffer, x - sideX, y + 0.9, z - sideZ, 0, rgb);
			} else {
				double age = (t - 0.7) / 0.3;
				splash(buffer, x, ground, z, 0.05 + 0.3 * age, 0.6 * (1 - age), rgb);
			}
		}
	}

	private static void splash(Mesh buffer, double x, double y, double z, double radius, double alpha,
			int rgb) {
		int segments = 14;

		for (int i = 0; i < segments; i++) {
			double a = i * 2 * Math.PI / segments;
			double b = (i + 1) * 2 * Math.PI / segments;
			StyleEffects.vertex(buffer, x + Math.cos(a) * radius * 0.7, y, z + Math.sin(a) * radius * 0.7, 0, rgb);
			StyleEffects.vertex(buffer, x + Math.cos(b) * radius * 0.7, y, z + Math.sin(b) * radius * 0.7, 0, rgb);
			StyleEffects.vertex(buffer, x + Math.cos(b) * radius, y, z + Math.sin(b) * radius, alpha, rgb);
			StyleEffects.vertex(buffer, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, alpha, rgb);
		}
	}
}
