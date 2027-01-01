package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Morphs;
import net.minecraft.client.gui.render.EntityGuiElementRenderer;
import net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** render mit EntityGuiElementRenderState, in Yarn ohne Namen: die Figur im Inventar. */
@Mixin(EntityGuiElementRenderer.class)
public abstract class EntityGuiElementRendererMixin {
	@Inject(method = "method_70909", at = @At("HEAD"))
	private void gedxnken$begin(EntityGuiElementRenderState state, MatrixStack matrices, CallbackInfo ci) {
		Morphs.inMenu = true;
	}

	@Inject(method = "method_70909", at = @At("RETURN"))
	private void gedxnken$end(EntityGuiElementRenderState state, MatrixStack matrices, CallbackInfo ci) {
		Morphs.inMenu = false;
	}
}
