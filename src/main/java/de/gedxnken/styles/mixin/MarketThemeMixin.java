package de.gedxnken.styles.mixin;

import de.gedxnken.styles.MarketSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Farben der Market-Mod. */
@Pseudo
@Mixin(targets = "hugo.Theme", remap = false)
public abstract class MarketThemeMixin {
	@Inject(method = "accent()I", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private static void gedxnken$accent(CallbackInfoReturnable<Integer> ci) {
		if (MarketSkin.on()) {
			ci.setReturnValue(0xFF000000 | MarketSkin.deep());
		}
	}

	@Inject(method = "rgb()I", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private static void gedxnken$rgb(CallbackInfoReturnable<Integer> ci) {
		if (MarketSkin.on()) {
			ci.setReturnValue(MarketSkin.bright());
		}
	}

	@Inject(method = "backTop()I", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private static void gedxnken$backTop(CallbackInfoReturnable<Integer> ci) {
		if (MarketSkin.on()) {
			ci.setReturnValue(MarketSkin.top());
		}
	}

	@Inject(method = "backBottom()I", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private static void gedxnken$backBottom(CallbackInfoReturnable<Integer> ci) {
		if (MarketSkin.on()) {
			ci.setReturnValue(MarketSkin.bottom());
		}
	}

	@Inject(method = "bg()I", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private static void gedxnken$bg(CallbackInfoReturnable<Integer> ci) {
		if (MarketSkin.on()) {
			ci.setReturnValue(MarketSkin.base());
		}
	}
}
