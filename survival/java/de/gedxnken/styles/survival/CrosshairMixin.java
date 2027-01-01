package de.gedxnken.styles.survival;

import de.gedxnken.styles.Survival;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerEntity.class)
public abstract class CrosshairMixin {
	/** getCrosshairTarget(float, Entity) */
	@Inject(method = "method_76762", at = @At("RETURN"), cancellable = true)
	private void pingu$plants(float tick, Entity camera, CallbackInfoReturnable<HitResult> cir) {
		HitResult found = cir.getReturnValue();
		HitResult better = Survival.target(found, camera, tick);

		if (better != found) {
			cir.setReturnValue(better);
		}
	}
}
