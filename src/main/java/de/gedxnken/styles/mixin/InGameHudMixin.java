package de.gedxnken.styles.mixin;

import net.minecraft.client.render.RenderTickCounter;
import de.gedxnken.styles.GedxnkenStyles;
import de.gedxnken.styles.Crosshair;
import de.gedxnken.styles.StyleConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
	@Inject(method = "renderVignetteOverlay", at = @At("HEAD"), cancellable = true)
	private void gedxnken$noVignette(DrawContext context, Entity entity, CallbackInfo ci) {
		if (StyleConfig.get().enabled && StyleConfig.get().noVignette) {
			ci.cancel();
		}
	}

	/** renderCrosshair */
	@Inject(method = "method_1736", at = @At("HEAD"), cancellable = true)
	private void gedxnken$crosshair(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
		boolean[] own = {false};
		GedxnkenStyles.draw("Fadenkreuz", () -> own[0] = Crosshair.render(context));

		if (own[0]) {
			ci.cancel();
		}
	}
}
