package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Heads;
import de.gedxnken.styles.Names;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TextRenderer.class)
public abstract class TextRendererMixin {
	/** prepare mit OrderedText: Hier kommt jeder Text vorbei, egal ob Namensschild, Tabliste oder Chat. */
	@ModifyVariable(method = "method_71795", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private OrderedText gedxnken$name(OrderedText text) {
		return Names.paint(Heads.add(text));
	}

	/** getWidth mit Text: Der Kopf zählt mit. */
	@Inject(method = "method_27525", at = @At("RETURN"), cancellable = true)
	private void gedxnken$head(StringVisitable text, CallbackInfoReturnable<Integer> cir) {
		gedxnken$widen(Heads.extra(text), cir);
	}

	/** getWidth mit OrderedText */
	@Inject(method = "method_30880", at = @At("RETURN"), cancellable = true)
	private void gedxnken$headOrdered(OrderedText text, CallbackInfoReturnable<Integer> cir) {
		gedxnken$widen(Heads.extra(text), cir);
	}

	@Unique
	private static void gedxnken$widen(int extra, CallbackInfoReturnable<Integer> cir) {
		if (extra > 0) {
			cir.setReturnValue(cir.getReturnValue() + extra);
		}
	}
}
