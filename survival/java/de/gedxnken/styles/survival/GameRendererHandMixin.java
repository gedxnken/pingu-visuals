package de.gedxnken.styles.survival;

import de.gedxnken.styles.Survival;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererHandMixin {
	@Inject(method = "method_3172", at = @At("HEAD"), cancellable = true)
	private void pingu$noHand(float tick, boolean sleeping, Matrix4f matrix, CallbackInfo ci) {
		if (Survival.flying()) {
			ci.cancel();
		}
	}
}
