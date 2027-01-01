package de.gedxnken.styles.mixin;

import de.gedxnken.styles.StyleConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Die FWM-Mod malt ihren Zähler selbst und hat keinen Schalter dafür. Fehlt sie oder heißt dort etwas anders, passiert nichts. */
@Pseudo
@Mixin(targets = "net.friendswithmoney.fwm.game.InvseeCounts", remap = false)
public abstract class FwmCounterMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private void gedxnken$hide(CallbackInfo ci) {
		if (StyleConfig.get().hideFwmCounter) {
			ci.cancel();
		}
	}

	@Inject(method = "click", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private void gedxnken$ignoreClick(double x, double y, CallbackInfoReturnable<Boolean> ci) {
		if (StyleConfig.get().hideFwmCounter) {
			ci.setReturnValue(false);
		}
	}
}
