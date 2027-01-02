package de.gedxnken.styles.mixin;

import de.gedxnken.styles.MarketSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Das Material aller Flächen der Market-Mod. */
@Pseudo
@Mixin(targets = "hugo.GlassStyle", remap = false)
public abstract class MarketGlassMixin {
	@Inject(method = "argb(DDIIII)I", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private static void gedxnken$paint(double distance, double down, int kind, int scale, int rgb, int alpha, CallbackInfoReturnable<Integer> ci) {
		if (MarketSkin.on()) {
			ci.setReturnValue(MarketSkin.glass(distance, down, kind, scale));
		}
	}

	@Inject(method = "glows(I)Z", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private static void gedxnken$room(int kind, CallbackInfoReturnable<Boolean> ci) {
		if (MarketSkin.on()) {
			ci.setReturnValue(MarketSkin.wide(kind));
		}
	}
}
