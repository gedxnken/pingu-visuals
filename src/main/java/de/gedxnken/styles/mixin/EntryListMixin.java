package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Settings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.EntryListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntryListWidget.class)
public abstract class EntryListMixin {
	@Inject(method = "method_57715", at = @At("HEAD"), cancellable = true)
	private void gedxnken$panel(DrawContext context, CallbackInfo ci) {
		if (Settings.paint(() -> Settings.panel(context, (EntryListWidget<?>) (Object) this))) {
			ci.cancel();
		}
	}

	/** Die Trennlinien oben und unten braucht die Fläche nicht. */
	@Inject(method = "method_57713", at = @At("HEAD"), cancellable = true)
	private void gedxnken$lines(DrawContext context, CallbackInfo ci) {
		if (Settings.styled()) {
			ci.cancel();
		}
	}
}
