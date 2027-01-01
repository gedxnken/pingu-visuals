package de.gedxnken.styles.mixin;

import de.gedxnken.styles.TotemPop;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {
	/** Die Totem-Teilchen des Spiels weichen den eigenen. */
	@Inject(method = "addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/particle/ParticleEffect;I)V", at = @At("HEAD"), cancellable = true)
	private void gedxnken$replaceTotem(Entity entity, ParticleEffect effect, int maxAge, CallbackInfo ci) {
		if (TotemPop.replacesParticles()) {
			ci.cancel();
		}
	}
}
