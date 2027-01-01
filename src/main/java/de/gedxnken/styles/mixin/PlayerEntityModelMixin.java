package de.gedxnken.styles.mixin;

import de.gedxnken.styles.TotemPose;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityModel.class)
public abstract class PlayerEntityModelMixin {
	/** setAngles */
	@Inject(method = "method_62110", at = @At("RETURN"))
	private void gedxnken$totem(PlayerEntityRenderState state, CallbackInfo ci) {
		TotemPose.apply((PlayerEntityModel) (Object) this, state);
	}
}
