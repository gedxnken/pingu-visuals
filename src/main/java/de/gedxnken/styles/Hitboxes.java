package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Zeigt die echten Trefferflächen, für jede Art von Wesen mit eigenem Aussehen. An den Flächen selbst ändert sich nichts. */
final class Hitboxes {
	static final String[] STYLES = {"Rahmen", "Ecken", "Glas", "Bodenring"};
	private static final int HURT = 0xFF3344;

	/** key steht vor den Einstellungen, zum Beispiel "hitboxPlayer". */
	record Group(String key, String name, String description, String keywords, int color) {
	}

	static final Group PLAYERS = new Group("hitboxPlayer", "Hitbox Spieler", "Trefferfläche von Spielern, die du siehst", "hitbox player f3 b trefferfläche pvp", 0xFF4D6A);
	static final Group MOBS = new Group("hitboxMob", "Hitbox Mobs", "Trefferfläche von Tieren und Monstern", "hitbox mob tier monster entity", 0xFFC23D);
	static final Group CRYSTALS = new Group("hitboxCrystal", "Hitbox Crystals", "Trefferfläche von End-Crystals", "hitbox end crystal cpvp", 0xC77DFF);
	static final Group ITEMS = new Group("hitboxItem", "Hitbox Items", "Fläche der Items am Boden", "hitbox drops loot", 0x3DFF7A);
	static final Group OTHERS = new Group("hitboxOther", "Hitbox Sonstige", "Pfeile, Boote, Rahmen und alles andere", "hitbox pfeil boot projectile", 0xF2F4F8);
	static final List<Group> GROUPS = List.of(PLAYERS, MOBS, CRYSTALS, ITEMS, OTHERS);

	/** Einstellungen einer Gruppe, so stehen sie in der Datei. */
	static final class Settings {
		boolean on;
		int style;
		int line = 2;
		int fill = 15;
		int range = 48;
		boolean eyes;
		boolean look;
		boolean hurt = true;
		boolean target = true;
		boolean self;

		void clamp() {
			style = Math.floorMod(style, STYLES.length);
			line = Math.max(1, Math.min(8, line));
			fill = Math.max(0, Math.min(80, fill));
			range = Math.max(4, Math.min(128, range));
		}
	}

	private Hitboxes() {
	}

	static Group group(String key) {
		return GROUPS.stream().filter(group -> group.key.equals(key)).findFirst().orElse(null);
	}

	static Settings settings(Group group) {
		return StyleConfig.get().hitboxes.computeIfAbsent(group.key, key -> {
			Settings fresh = new Settings();
			fresh.on = group == PLAYERS || group == MOBS;
			fresh.style = group == ITEMS ? 1 : 0;
			fresh.fill = group == PLAYERS ? 15 : 0;
			return fresh;
		});
	}

	static Group of(Entity entity) {
		return entity instanceof PlayerEntity ? PLAYERS : entity instanceof ItemEntity ? ITEMS : entity instanceof EndCrystalEntity ? CRYSTALS
				: entity instanceof LivingEntity ? MOBS : OTHERS;
	}

	static void render(Vec3d camera) {
		MinecraftClient client = MinecraftClient.getInstance();

		if (client.world == null || client.player == null || GROUPS.stream().noneMatch(group -> settings(group).on)) {
			return;
		}

		float tick = client.getRenderTickCounter().getTickProgress(false);
		Entity aimed = client.crosshairTarget instanceof EntityHitResult hit ? hit.getEntity() : null;

		// Alle Kästen landen in einem Rutsch auf der Grafikkarte, einzeln wäre das an vollen Orten sehr langsam.
		List<Consumer<Mesh>> boxes = new ArrayList<>();

		for (Entity entity : client.world.getEntities()) {
			Group group = of(entity);
			Settings settings = settings(group);

			// Was unsichtbar sein soll, bleibt es auch.
			if (!settings.on || entity.isInvisible() || entity.isSpectator() || entity instanceof InteractionEntity
					|| entity == client.player && (!settings.self || client.options.getPerspective().isFirstPerson())) {
				continue;
			}

			Vec3d pos = entity.getLerpedPos(tick);
			double distance = pos.distanceTo(camera);

			if (distance > settings.range) {
				continue;
			}

			Vec3d now = entity.getLerpedPos(1);
			Box box = entity.getBoundingBox();
			double[] low = {box.minX - now.x + pos.x - camera.x, box.minY - now.y + pos.y - camera.y, box.minZ - now.z + pos.z - camera.z};
			double[] high = {low[0] + box.maxX - box.minX, low[1] + box.maxY - box.minY, low[2] + box.maxZ - box.minZ};

			if (high[0] - low[0] < 0.05 || high[1] - low[1] < 0.05) {
				continue;
			}

			boolean living = entity instanceof LivingEntity;
			int color = settings.hurt && living && ((LivingEntity) entity).hurtTime > 0 ? HURT : StyleConfig.get().rgb(group.key, 0);
			double eye = living && settings.eyes ? low[1] + entity.getEyePos().y - now.y - (box.minY - now.y) : Double.NaN;
			Vec3d look = living && settings.look ? entity.getRotationVec(tick) : null;
			boolean strong = settings.target && entity == aimed;
			boxes.add(mesh -> box(mesh, low, high, settings, settings.style, color, eye, look, strong));
		}

		if (!boxes.isEmpty()) {
			Draw.paint(Draw.FLAT, mesh -> boxes.forEach(box -> box.accept(mesh)));
		}
	}

	/** low und high relativ zur Kamera; eye ist die Augenhöhe oder NaN. */
	static void box(Mesh mesh, double[] low, double[] high, Settings settings, int style, int color, double eye, Vec3d look, boolean strong) {
		double fill = (style == 2 ? Math.max(0.12, settings.fill / 100.0) : settings.fill / 100.0) * (strong ? 1.7 : 1);

		if (style == 3) {
			ring(mesh, low, high, settings, color, fill, strong);
		} else {
			if (fill > 0) {
				faces(mesh, low, high, Math.min(0.9, fill), color);
			}

			double width = strong ? 1.6 : 1;
			double alpha = style == 2 ? 0.55 : 1;

			for (int axis = 0; axis < 3; axis++) {
				for (int corner = 0; corner < 4; corner++) {
					double[] a = new double[3];
					double[] b = new double[3];
					int first = (axis + 1) % 3;
					int second = (axis + 2) % 3;
					a[axis] = low[axis];
					b[axis] = high[axis];
					a[first] = b[first] = (corner & 1) == 0 ? low[first] : high[first];
					a[second] = b[second] = (corner & 2) == 0 ? low[second] : high[second];

					if (style == 1) {
						// Nur ein Stück von jeder Ecke aus.
						double part = Math.min(0.28 * (high[axis] - low[axis]), 0.35);
						double[] c = a.clone();
						double[] d = b.clone();
						c[axis] += part;
						d[axis] -= part;
						line(mesh, a, c, settings, width, alpha, color);
						line(mesh, d, b, settings, width, alpha, color);
					} else {
						line(mesh, a, b, settings, width, alpha, color);
					}
				}
			}
		}

		if (!Double.isNaN(eye)) {
			double[][] ring = {{low[0], eye, low[2]}, {high[0], eye, low[2]}, {high[0], eye, high[2]}, {low[0], eye, high[2]}};

			for (int i = 0; i < 4; i++) {
				line(mesh, ring[i], ring[(i + 1) % 4], settings, 0.8, 0.9, 0xFFFFFF);
			}
		}

		if (look != null) {
			double y = Double.isNaN(eye) ? low[1] + (high[1] - low[1]) * 0.9 : eye;
			double[] from = {(low[0] + high[0]) / 2, y, (low[2] + high[2]) / 2};
			line(mesh, from, new double[] {from[0] + look.x * 1.5, from[1] + look.y * 1.5, from[2] + look.z * 1.5}, settings, 0.8, 0.9, 0x5AA9FF);
		}
	}

	/** Weiter weg etwas dicker, damit die Linie nicht verschwindet. */
	private static void line(Mesh mesh, double[] a, double[] b, Settings settings, double width, double alpha, int color) {
		double x = (a[0] + b[0]) / 2;
		double y = (a[1] + b[1]) / 2;
		double z = (a[2] + b[2]) / 2;
		double distance = Math.sqrt(x * x + y * y + z * z);
		StyleEffects.beam(mesh, a, b, settings.line * width * (0.0022 + 0.00055 * distance), alpha, color);
	}

	private static void faces(Mesh mesh, double[] low, double[] high, double alpha, int color) {
		for (int axis = 0; axis < 3; axis++) {
			int first = (axis + 1) % 3;
			int second = (axis + 2) % 3;

			for (int side = 0; side < 2; side++) {
				double[][] points = new double[4][3];

				for (int i = 0; i < 4; i++) {
					points[i][axis] = side == 0 ? low[axis] : high[axis];
					points[i][first] = i == 1 || i == 2 ? high[first] : low[first];
					points[i][second] = i >= 2 ? high[second] : low[second];
				}

				for (double[] point : points) {
					StyleEffects.vertex(mesh, point[0], point[1], point[2], alpha, color);
				}
			}
		}
	}

	/** So breit wie die Trefferfläche: ein Viereck am Boden, darüber ein weich auslaufendes Band. */
	private static void ring(Mesh mesh, double[] low, double[] high, Settings settings, int color, double fill, boolean strong) {
		double y = low[1] + 0.03;
		double top = y + Math.min(0.5, (high[1] - low[1]) * 0.4);
		double[][] corners = {{low[0], y, low[2]}, {high[0], y, low[2]}, {high[0], y, high[2]}, {low[0], y, high[2]}};

		for (int i = 0; i < 4; i++) {
			double[] a = corners[i];
			double[] b = corners[(i + 1) % 4];
			line(mesh, a, b, settings, strong ? 1.8 : 1.2, 1, color);
			double alpha = Math.min(0.9, 0.25 + fill);
			StyleEffects.vertex(mesh, a[0], y, a[2], alpha, color);
			StyleEffects.vertex(mesh, b[0], y, b[2], alpha, color);
			StyleEffects.vertex(mesh, b[0], top, b[2], 0, color);
			StyleEffects.vertex(mesh, a[0], top, a[2], 0, color);
		}
	}
}
