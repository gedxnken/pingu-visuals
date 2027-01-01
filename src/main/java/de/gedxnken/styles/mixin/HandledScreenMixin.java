package de.gedxnken.styles.mixin;

import de.gedxnken.styles.DropLock;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {
	/** Direkt beim Slot gezeichnet, damit Tooltips und das Item an der Maus darüber liegen. */
	@Inject(method = "drawSlot", at = @At("TAIL"))
	private void gedxnken$lockMark(DrawContext context, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		DropLock.renderMark(context, slot);
	}

	@Inject(method = "onMouseClick(Lnet/minecraft/screen/slot/Slot;IILnet/minecraft/screen/slot/SlotActionType;)V",
			at = @At("HEAD"), cancellable = true)
	private void gedxnken$blockDrop(Slot slot, int slotId, int button, SlotActionType action, CallbackInfo ci) {
		if (DropLock.blocksClick(slot, action)) {
			ci.cancel();
		}
	}
}
