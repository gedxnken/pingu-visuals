package de.gedxnken.styles;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Färbt das Wesen unter dem Fadenkreuz ein: das ganze Modell samt Rüstung, nicht nur die Trefferfläche. */
public final class Aim {
	static final String MODULE = "aim";
	/** Dahinter steht die Art des Wesens, siehe Hitboxes.GROUPS. */
	static final String GROUP = "aim/";
	static final int LEVELS = 8;
	private static final long FRAME_NS = 4_000_000;

	private static Entity target;
	private static long checked;

	private Aim() {
	}

	static void clear() {
		target = null;
	}

	/** Das Spiel fragt je Bild einmal pro Wesen, gesucht wird dafür nur einmal. */
	public static boolean is(Entity entity) {
		if (HitColor.is(entity)) {
			return true;
		}

		StyleConfig config = StyleConfig.get();

		if (!config.enabled || !config.aimTint) {
			return false;
		}

		long now = System.nanoTime();

		if (now - checked > FRAME_NS || now < checked) {
			target = find(MinecraftClient.getInstance());
			checked = now;
		}

		return entity == target;
	}

	static Entity find(MinecraftClient client) {
		StyleConfig config = StyleConfig.get();
		PlayerEntity player = client.player;

		if (player == null || client.world == null) {
			return null;
		}

		float tick = client.getRenderTickCounter().getTickProgress(false);
		Vec3d eye = player.getLerpedPos(tick).add(0, player.getEyePos().y - player.getLerpedPos(1).y, 0);
		Vec3d end = eye.add(player.getRotationVec(tick).multiply(config.aimRange));
		Entity best = null;
		Vec3d hit = null;
		double nearest = config.aimRange;

		for (Entity entity : client.world.getEntities()) {
			// Unsichtbares verrät auch das Fadenkreuz nicht.
			if (entity == player || entity.isSpectator() || entity.isInvisible() || entity instanceof InteractionEntity || !config.aimGroups.contains(Hitboxes.of(entity).key())) {
				continue;
			}

			Vec3d pos = entity.getLerpedPos(tick);

			if (pos.distanceTo(eye) > config.aimRange + 4) {
				continue;
			}

			// Die Trefferfläche gehört zum letzten Tick, darum wandert stattdessen der Blick um den Unterschied.
			Vec3d now = entity.getLerpedPos(1);
			Vec3d shift = now.add(-pos.x, -pos.y, -pos.z);
			Vec3d found = entity.getBoundingBox().raycast(eye.add(shift.x, shift.y, shift.z), end.add(shift.x, shift.y, shift.z)).orElse(null);

			if (found == null) {
				continue;
			}

			found = found.add(-shift.x, -shift.y, -shift.z);
			double distance = found.distanceTo(eye);

			if (distance < nearest) {
				nearest = distance;
				best = entity;
				hit = found;
			}
		}

		return best != null && Outline.clear(client, hit) ? best : null;
	}

	/** Farbe für den Umrandungs-Shader mit der versteckten Kennung. */
	public static int color(Entity entity) {
		if (HitColor.is(entity)) {
			return HitColor.color();
		}

		StyleConfig config = StyleConfig.get();
		return encode(config.rgb(GROUP + Hitboxes.of(entity).key(), 0), config.aimStrength, config.aimEdge);
	}

	/**
	 * Die untersten drei Bits je Farbe sieht niemand: Rot 5 und Blau 2 oder 3 heißen "füllen", Blau 3 mit Rand,
	 * Grün trägt die Stärke. outline_down.fsh liest das wieder aus.
	 */
	static int encode(int rgb, int strength, boolean edge) {
		return rgb & 0xF8F8F8 | 5 << 16 | strength - 1 << 8 | (edge ? 3 : 2);
	}

	/** Andere Umrandungen dürfen nicht zufällig so aussehen. */
	public static int plain(int rgb) {
		return (rgb >> 16 & 7) == 5 && (rgb & 6) == 2 ? rgb & ~2 : rgb;
	}
}
