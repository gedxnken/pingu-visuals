package de.gedxnken.styles;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Umrandung für Spieler, die man gerade sieht: Körper oder Nametag in freier Sicht, bei
 * Unsichtbaren nur mit sichtbarer Rüstung. Spieler absichtlich nie durch Wände, liegende Items schon.
 */
public final class Outline {
	private static final RaycastContext.ShapeType VISUAL = Enum.valueOf(RaycastContext.ShapeType.class, "VISUAL");
	private static final RaycastContext.FluidHandling NO_FLUID =
			Enum.valueOf(RaycastContext.FluidHandling.class, "NONE");
	private static final List<EquipmentSlot> ARMOR = List.of(slot("HEAD"), slot("CHEST"), slot("LEGS"), slot("FEET"));

	/** So weit weg sind Items noch zu sehen, sofern der Server sie schickt. */
	public static final double ITEM_RANGE = 64;

	private static final double FAR = 24;

	private static int ticks;
	private static Set<Integer> visible = Set.of();

	private Outline() {
	}

	private static EquipmentSlot slot(String name) {
		return Enum.valueOf(EquipmentSlot.class, name);
	}

	static void clear() {
		visible = Set.of();
	}

	static void tick(MinecraftClient client) {
		if (!StyleConfig.get().enabled || !StyleConfig.get().outline) {
			visible = Set.of();
			return;
		}

		Set<Integer> found = new HashSet<>();
		boolean first = client.options.getPerspective().isFirstPerson();
		Vec3d eye = client.player.getEyePos();
		Vec3d look = client.player.getRotationVec(1);
		ticks++;

		for (PlayerEntity player : (List<? extends PlayerEntity>) client.world.getPlayers()) {
			if (player != client.player) {
				Vec3d at = player.getLerpedPos(1);
				double distance = at.distanceTo(eye);

				// Hinter dem Rücken sieht man ohnehin nichts.
				if (first && distance > 4 && (at.x - eye.x) * look.x + (at.y - eye.y) * look.y + (at.z - eye.z) * look.z < -0.2 * distance) {
					continue;
				}

				// Weit weg reicht jeder dritte Tick, dazwischen gilt das letzte Ergebnis.
				if (distance > FAR && (player.getId() + ticks) % 3 != 0) {
					if (visible.contains(player.getId())) {
						found.add(player.getId());
					}

					continue;
				}
			}

			if (player == client.player ? showSelf(client, player) : canSeePlayer(client, player)) {
				found.add(player.getId());
			}
		}

		visible = found;
	}

	/** Items am Boden bekommen den Rand immer, auch hinter Blöcken. */
	public static boolean isItem(Entity entity) {
		return ElytraFirst.marks(entity) || entity instanceof ItemEntity && StyleConfig.get().enabled && StyleConfig.get().itemOutline;
	}

	public static boolean contains(Entity entity) {
		return !visible.isEmpty() && visible.contains(entity.getId());
	}

	/** Man selbst ist nur mit F5 zu sehen, dann aber immer frei. */
	private static boolean showSelf(MinecraftClient client, PlayerEntity player) {
		return StyleConfig.get().outlineSelf && !client.options.getPerspective().isFirstPerson() && !player.isSpectator()
				&& (!player.isInvisible() || hasArmor(player));
	}

	private static boolean hasArmor(PlayerEntity player) {
		return !ARMOR.stream().allMatch(slot -> player.getEquippedStack(slot).isEmpty());
	}

	static boolean canSeePlayer(MinecraftClient client, PlayerEntity player) {
		if (player.isSpectator()) {
			return false;
		}

		boolean hidden = player.isInvisibleTo(client.player);

		if (hidden && !hasArmor(player)) {
			return false;
		}

		Vec3d feet = player.getLerpedPos(1);
		double height = player.getHeight();

		if (clear(client, player.getEyePos()) || clear(client, feet.add(0, height / 2, 0))
				|| clear(client, feet.add(0, 0.1, 0))) {
			return true;
		}

		// Schaut nur der Nametag über eine Kante? Unsichtbare und schleichende Spieler zeigen keinen.
		return !hidden && !player.isSneaking() && clear(client, feet.add(0, height + 0.5, 0));
	}

	static boolean clear(MinecraftClient client, Vec3d target) {
		return client.world.raycast(new RaycastContext(client.player.getEyePos(), target, VISUAL, NO_FLUID,
				client.player)).getType().name().equals("MISS");
	}
}
