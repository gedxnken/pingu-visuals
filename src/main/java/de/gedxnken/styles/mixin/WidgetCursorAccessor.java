package de.gedxnken.styles.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ClickableWidget.class)
public interface WidgetCursorAccessor {
	@Invoker("method_76256")
	void gedxnken$cursor(DrawContext context);
}
