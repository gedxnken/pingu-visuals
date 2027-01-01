package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Settings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ScrollableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScrollableWidget.class)
public abstract class ScrollableWidgetMixin {
	@Inject(method = "method_44396", at = @At("HEAD"), cancellable = true)
	private void gedxnken$bar(DrawContext context, int mouseX, int mouseY, CallbackInfo ci) {
		ScrollableWidget widget = (ScrollableWidget) (Object) this;
		ScrollableAccessor bar = (ScrollableAccessor) this;

		if (Settings.styled() && bar.gedxnken$overflows() && Settings.paint(() -> Settings.scrollbar(context, bar.gedxnken$barX(), widget.getY(),
				widget.getHeight(), bar.gedxnken$thumbY(), bar.gedxnken$thumbHeight(), bar.gedxnken$over(mouseX, mouseY)))) {
			ci.cancel();
		}
	}
}
