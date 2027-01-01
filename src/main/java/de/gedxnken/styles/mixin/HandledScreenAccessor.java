package de.gedxnken.styles.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
	@Accessor("focusedSlot")
	Slot gedxnken$focusedSlot();

	@Accessor("x")
	int gedxnken$x();

	@Accessor("y")
	int gedxnken$y();

	@Accessor("backgroundWidth")
	int gedxnken$backgroundWidth();
}
