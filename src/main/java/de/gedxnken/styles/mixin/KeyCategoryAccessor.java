package de.gedxnken.styles.mixin;

import net.minecraft.client.gui.screen.option.ControlsListWidget;
import net.minecraft.client.gui.widget.NarratedMultilineTextWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ControlsListWidget.CategoryEntry.class)
public interface KeyCategoryAccessor {
	@Accessor("field_62179")
	NarratedMultilineTextWidget gedxnken$title();
}
