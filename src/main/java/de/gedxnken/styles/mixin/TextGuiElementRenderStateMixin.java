package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Names;
import net.minecraft.client.gui.render.state.TextGuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Merkt sich, ob ein Text zum Bildschirm gehört. */
@Mixin(TextGuiElementRenderState.class)
public abstract class TextGuiElementRenderStateMixin {
	@Inject(method = "method_71837", at = @At("HEAD"))
	private void gedxnken$start(CallbackInfoReturnable<?> cir) {
		Names.gui = true;
	}

	@Inject(method = "method_71837", at = @At("RETURN"))
	private void gedxnken$end(CallbackInfoReturnable<?> cir) {
		Names.gui = false;
	}
}
