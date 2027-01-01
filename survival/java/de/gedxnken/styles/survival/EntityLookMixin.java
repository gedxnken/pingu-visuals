package de.gedxnken.styles.survival;

import de.gedxnken.styles.Survival;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityLookMixin {
	@Inject(method = "method_5872", at = @At("HEAD"), cancellable = true)
	private void pingu$turn(double x, double y, CallbackInfo ci) {
		if (Survival.turn((Entity) (Object) this, x, y)) {
			ci.cancel();
		}
	}
}
