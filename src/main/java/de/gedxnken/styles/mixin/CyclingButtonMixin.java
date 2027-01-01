package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Settings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CyclingButtonWidget.class)
public abstract class CyclingButtonMixin {
	@Inject(method = "method_75752", at = @At("HEAD"), cancellable = true)
	private void gedxnken$option(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		CyclingButtonWidget<?> button = (CyclingButtonWidget<?>) (Object) this;
		boolean[] drawn = {false};

		if (Settings.paint(() -> drawn[0] = Settings.cycle(context, button, button.getValue())) && drawn[0]) {
			ci.cancel();
		}
	}
}
