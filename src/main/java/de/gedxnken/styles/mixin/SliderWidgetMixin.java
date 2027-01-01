package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Settings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.SliderWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SliderWidget.class)
public abstract class SliderWidgetMixin {
	@Inject(method = "method_48579", at = @At("HEAD"), cancellable = true)
	private void gedxnken$slider(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (Settings.paint(() -> Settings.slider(context, (SliderWidget) (Object) this, ((SliderAccessor) this).gedxnken$value()))) {
			((WidgetCursorAccessor) this).gedxnken$cursor(context);
			ci.cancel();
		}
	}
}
