package de.gedxnken.styles.mixin;

import de.gedxnken.styles.MarketSkin;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Einfarbige Flächen der Market-Mod: Leisten, Schalter und große Knöpfe. */
@Pseudo
@Mixin(targets = "hugo.Gfx", remap = false)
public abstract class MarketFillMixin {
	@Inject(method = "fill(Lnet/minecraft/class_332;IIIIII)V", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private static void gedxnken$button(DrawContext context, int x, int y, int width, int height, int radius, int color, CallbackInfo ci) {
		if (MarketSkin.on() && MarketSkin.button(context, x, y, width, height, radius, color)) {
			ci.cancel();
		}
	}

	@ModifyVariable(method = "fill(Lnet/minecraft/class_332;IIIIII)V", at = @At("HEAD"), argsOnly = true, ordinal = 5, require = 0, remap = false)
	private static int gedxnken$color(int color) {
		return MarketSkin.on() ? MarketSkin.color(color) : color;
	}
}
