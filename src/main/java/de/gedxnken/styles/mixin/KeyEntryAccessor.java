package de.gedxnken.styles.mixin;

import net.minecraft.client.gui.screen.option.ControlsListWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ControlsListWidget.KeyBindingEntry.class)
public interface KeyEntryAccessor {
	@Accessor("field_2741")
	Text gedxnken$name();

	@Accessor("field_2740")
	KeyBinding gedxnken$binding();
}
