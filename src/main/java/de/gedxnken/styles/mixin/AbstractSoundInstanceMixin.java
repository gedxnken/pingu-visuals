package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Muffler;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractSoundInstance.class)
public abstract class AbstractSoundInstanceMixin {
	@Inject(method = "getVolume", at = @At("RETURN"), cancellable = true)
	private void gedxnken$muffle(CallbackInfoReturnable<Float> cir) {
		float factor = Muffler.factor(((SoundInstance) this).getId());

		if (factor != 1) {
			cir.setReturnValue(cir.getReturnValueF() * factor);
		}
	}
}
