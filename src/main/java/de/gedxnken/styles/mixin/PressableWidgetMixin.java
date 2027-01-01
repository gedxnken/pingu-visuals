package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Settings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PressableWidget.class)
public abstract class PressableWidgetMixin {
	/** drawButton: nur die Fläche, die Schrift kommt weiter vom Spiel. */
	@Inject(method = "method_75794", at = @At("HEAD"), cancellable = true)
	private void gedxnken$card(DrawContext context, CallbackInfo ci) {
		if (Settings.paint(() -> Settings.button(context, (PressableWidget) (Object) this))) {
			ci.cancel();
		}
	}
}
