package de.gedxnken.styles;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;

/** Hält der Spieler im Fadenkreuz sein Schild hoch: Axt nehmen, einmal schlagen, zurück zum alten Item. */
final class ShieldBreak {
	static final String ON = "survival.shield";
	static final String BACK = "survival.shieldBack";
	private static final int HOTBAR = 9;
	private static final Hand MAIN_HAND = Enum.valueOf(Hand.class, "MAIN_HAND");
	/** So lange zeigt der Server das Schild vielleicht noch oben, obwohl es schon gebrochen ist. */
	private static final int PAUSE = 12;

	private enum Step {
		WAIT, HIT, RETURN
	}

	private static Step step = Step.WAIT;
	private static int axe;
	private static int before;
	private static int pause;
	private static boolean warned;

	private ShieldBreak() {
	}

	static boolean on(String key) {
		return StyleConfig.get().tune.getOrDefault(key, 1) != 0;
	}

	static void set(String key, boolean on) {
		StyleConfig.get().tune.put(key, on ? 1 : 0);
	}

	/** Jeder Schritt braucht einen eigenen Tick, sonst zählt der Schlag noch mit dem alten Item. */
	static void tick(MinecraftClient client) {
		ClientPlayerEntity player = client.player;

		if (player == null || client.world == null) {
			step = Step.WAIT;
			return;
		}

		PlayerInventory inventory = player.getInventory();

		if (step == Step.RETURN) {
			// Wer inzwischen selbst gewechselt hat, behält seine Wahl.
			if (inventory.getSelectedSlot() == axe && on(BACK)) {
				inventory.setSelectedSlot(before);
			}

			step = Step.WAIT;
			return;
		}

		PlayerEntity target = target(client);

		if (step == Step.HIT) {
			if (target != null && inventory.getSelectedSlot() == axe) {
				client.interactionManager.attackEntity(player, target);
				player.swingHand(MAIN_HAND);
				pause = PAUSE;
			}

			step = Step.RETURN;
			return;
		}

		if (pause > 0) {
			pause--;
			return;
		}

		if (target == null) {
			warned = false;
			return;
		}

		int slot = findAxe(inventory);

		if (slot < 0) {
			if (!warned) {
				Survival.say("Keine Axt in der Hotbar");
				warned = true;
			}

			return;
		}

		axe = slot;
		before = inventory.getSelectedSlot();
		inventory.setSelectedSlot(slot);
		step = Step.HIT;
	}

	private static PlayerEntity target(MinecraftClient client) {
		if (!StyleConfig.get().enabled || !on(ON) || Survival.flying() || client.currentScreen != null || client.player.isUsingItem() || !Survival.allowed()) {
			return null;
		}

		return client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof PlayerEntity other && other.isAlive() && other.isBlocking() ? other : null;
	}

	private static int findAxe(PlayerInventory inventory) {
		int held = inventory.getSelectedSlot();

		if (isAxe(inventory, held)) {
			return held;
		}

		for (int slot = 0; slot < HOTBAR; slot++) {
			if (isAxe(inventory, slot)) {
				return slot;
			}
		}

		return -1;
	}

	private static boolean isAxe(PlayerInventory inventory, int slot) {
		return DropLock.id(inventory.getStack(slot)).endsWith("_axe");
	}
}
