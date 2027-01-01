package de.gedxnken.styles.mixin;

import net.minecraft.client.gui.widget.ScrollableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ScrollableWidget.class)
public interface ScrollableAccessor {
	@Invoker("method_44392")
	boolean gedxnken$overflows();

	@Invoker("method_44394")
	int gedxnken$thumbHeight();

	@Invoker("method_65507")
	int gedxnken$barX();

	@Invoker("method_65508")
	int gedxnken$thumbY();

	@Invoker("method_74038")
	boolean gedxnken$over(double x, double y);
}
