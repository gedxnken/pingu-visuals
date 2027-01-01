package de.gedxnken.styles.mixin;

import net.minecraft.client.gui.widget.TextFieldWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Was im Textfeld gerade markiert ist. */
@Mixin(TextFieldWidget.class)
public interface TextFieldAccessor {
	@Accessor("field_2102")
	int gedxnken$start();

	@Accessor("field_2101")
	int gedxnken$end();
}
