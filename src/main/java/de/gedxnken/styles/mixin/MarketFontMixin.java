package de.gedxnken.styles.mixin;

import de.gedxnken.styles.MarketSkin;
import net.minecraft.text.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Schrift der Market-Mod, auf Wunsch die normale aus dem Spiel. */
@Pseudo
@Mixin(targets = "hugo.Compat", remap = false)
public abstract class MarketFontMixin {
	@Inject(method = "font(Lnet/minecraft/class_2583;Ljava/lang/String;)Lnet/minecraft/class_2583;", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private static void gedxnken$font(Style style, String name, CallbackInfoReturnable<Style> ci) {
		if (name.equals("inter") && MarketSkin.font()) {
			ci.setReturnValue(style);
		}
	}
}
