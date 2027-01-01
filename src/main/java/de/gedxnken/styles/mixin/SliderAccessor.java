package de.gedxnken.styles.mixin;

import net.minecraft.client.gui.widget.SliderWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SliderWidget.class)
public interface SliderAccessor {
	@Accessor("field_22753")
	double gedxnken$value();
}
