package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Wings;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.ElytraFeatureRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ElytraFeatureRenderer.class)
public abstract class ElytraFeatureRendererMixin {
	/** Heißt in Yarn nicht: render für BipedEntityRenderState. Die eigene Elytra weicht den besonderen Flügeln. */
	@Inject(method = "method_17161", at = @At("HEAD"), cancellable = true)
	private void gedxnken$hideElytra(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, BipedEntityRenderState state,
			float limbAngle, float limbDistance, CallbackInfo ci) {
		if (state instanceof PlayerEntityRenderState player && Wings.replacesElytra(player.id)) {
			ci.cancel();
		}
	}
}
