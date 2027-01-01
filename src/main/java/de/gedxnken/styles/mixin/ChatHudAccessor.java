package de.gedxnken.styles.mixin;

import java.util.List;

import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChatHud.class)
public interface ChatHudAccessor {
	@Accessor("field_2064")
	List<ChatHudLine.Visible> gedxnken$lines();

	@Accessor("field_2066")
	int gedxnken$scrolled();

	@Invoker("method_1811")
	int gedxnken$width();

	@Invoker("method_1814")
	double gedxnken$scale();

	@Invoker("method_44752")
	int gedxnken$lineHeight();

	@Invoker("method_1813")
	int gedxnken$visibleCount();
}
