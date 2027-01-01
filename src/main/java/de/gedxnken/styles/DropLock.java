package de.gedxnken.styles;

import de.gedxnken.styles.mixin.HandledScreenAccessor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/** Gesperrte Item-Sorten, die sich nicht aus Versehen wegwerfen lassen. */
public final class DropLock {
	private DropLock() {
	}

	static String id(ItemStack stack) {
		return Registries.ITEM.getId(stack.getItem()).toString();
	}

	public static boolean isLocked(ItemStack stack) {
		return !stack.isEmpty() && StyleConfig.get().lockedItems.contains(id(stack));
	}

	static void toggle(ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}

		StyleConfig config = StyleConfig.get();
		String id = id(stack);
		boolean locked = config.lockedItems.add(id);

		if (!locked) {
			config.lockedItems.remove(id);
		}

		config.save();
		GedxnkenStyles.message(id + Lang.t(locked ? " ist gesperrt." : " kann wieder gedroppt werden."));
	}

	/** Gibt true zurück, wenn ein Item unter der Maus lag. */
	static boolean toggleHovered(HandledScreen<?> screen) {
		Slot slot = ((HandledScreenAccessor) screen).gedxnken$focusedSlot();

		if (slot == null || !slot.hasStack()) {
			return false;
		}

		toggle(slot.getStack());
		return true;
	}

	/**
	 * Hält das Wegwerfen mit der Drop-Taste auf. Wer das Item mit der Maus nimmt und aus dem Inventar
	 * zieht, will es wirklich loswerden, das bleibt erlaubt.
	 */
	public static boolean blocksClick(Slot slot, SlotActionType action) {
		boolean blocked = action.name().equals("THROW") && slot != null && isLocked(slot.getStack());

		if (blocked) {
			warn();
		}

		return blocked;
	}

	public static boolean blocksClick(PlayerEntity player, int slotId, SlotActionType action) {
		ScreenHandler handler = player.currentScreenHandler;
		return slotId >= 0 && slotId < handler.slots.size()
				&& blocksClick((Slot) (Object) handler.slots.get(slotId), action);
	}

	public static void warn() {
		GedxnkenStyles.message("Gesperrt. Zum Droppen mit der Maus aus dem Inventar ziehen.");
	}

	/** Kleiner Punkt oben links im Slot; der dunkle Rand hält ihn auf jedem Item sichtbar. */
	public static void renderMark(DrawContext draw, Slot slot) {
		if (slot.hasStack() && isLocked(slot.getStack())) {
			Ui.rounded(draw, slot.x - 1, slot.y - 1, slot.x + 5, slot.y + 5, 3, 0xFF141416);
			Ui.rounded(draw, slot.x, slot.y, slot.x + 4, slot.y + 4, 2, 0xFF000000 | StyleConfig.get().rgb(0));
		}
	}
}
