package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Names;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(TextRenderer.Drawer.class)
public abstract class TextDrawerMixin {
	/** Die Höhe genau eines Buchstabens. Der Kasten hinter dem Namensschild bleibt dabei ruhig stehen. */
	@ModifyArg(method = "method_72733", index = 1,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/font/BakedGlyph;create(FFIILnet/minecraft/text/Style;FF)Lnet/minecraft/client/font/TextDrawable$DrawnGlyphRect;"))
	private float gedxnken$lift(float x, float y, int color, int shadow, Style style, float bold, float offset) {
		return y - Names.lift(style);
	}
}
