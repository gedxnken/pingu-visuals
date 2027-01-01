package de.gedxnken.styles.mixin;

import net.minecraft.client.gui.widget.EntryListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntryListWidget.class)
public interface EntryListAccessor {
	@Invoker("method_25339")
	void gedxnken$clear();

	@Invoker("method_73370")
	int gedxnken$add(EntryListWidget.Entry<?> entry, int height);
}
