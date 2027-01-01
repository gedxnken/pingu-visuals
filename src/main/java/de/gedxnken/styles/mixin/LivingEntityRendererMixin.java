package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Morphs;
import de.gedxnken.styles.Names;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	/** render mit LivingEntityRenderState, in Yarn ohne Namen. An die Stelle des Modells tritt die gewählte Figur. */
	@Inject(method = "method_4054", at = @At("HEAD"), cancellable = true)
	private void gedxnken$morph(LivingEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera,
			CallbackInfo ci) {
		if (state instanceof PlayerEntityRenderState player && Morphs.replaces(player.id)) {
			if (Morphs.inMenu) {
				Morphs.submit(player, matrices, queue);
			}

			ci.cancel();
		}
	}

	/** hasLabel, in Yarn ohne Namen. */
	@Inject(method = "method_4055", at = @At("RETURN"), cancellable = true)
	private void gedxnken$ownName(LivingEntity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValue() && Names.showOwn(entity)) {
			cir.setReturnValue(true);
		}
	}
}
