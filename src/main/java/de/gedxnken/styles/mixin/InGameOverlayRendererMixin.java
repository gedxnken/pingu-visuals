package de.gedxnken.styles.mixin;

import de.gedxnken.styles.StyleConfig;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rückt das Feuer vor dem Bildschirm nach unten. */
@Mixin(InGameOverlayRenderer.class)
public abstract class InGameOverlayRendererMixin {
	@Inject(method = "renderFireOverlay", at = @At("HEAD"))
	private static void gedxnken$lowerFire(MatrixStack matrices, VertexConsumerProvider consumers, Sprite sprite,
			CallbackInfo ci) {
		matrices.push();
		matrices.translate(0, StyleConfig.get().enabled && StyleConfig.get().lowFire ? StyleConfig.get().fireOffset() : 0, 0);
	}

	@Inject(method = "renderFireOverlay", at = @At("RETURN"))
	private static void gedxnken$restore(MatrixStack matrices, VertexConsumerProvider consumers, Sprite sprite,
			CallbackInfo ci) {
		matrices.pop();
	}
}
