package de.gedxnken.styles.mixin;

import de.gedxnken.styles.DropLock;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Das Kreativ-Inventar hat eine eigene Klick-Methode, die die normale nicht aufruft. */
@Mixin(CreativeInventoryScreen.class)
public abstract class CreativeInventoryScreenMixin {
	@Inject(method = "onMouseClick(Lnet/minecraft/screen/slot/Slot;IILnet/minecraft/screen/slot/SlotActionType;)V",
			at = @At("HEAD"), cancellable = true, require = 0)
	private void gedxnken$blockDrop(Slot slot, int slotId, int button, SlotActionType action, CallbackInfo ci) {
		if (DropLock.blocksClick(slot, action)) {
			ci.cancel();
		}
	}
}
