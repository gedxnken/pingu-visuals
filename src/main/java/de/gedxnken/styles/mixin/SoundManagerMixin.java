package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Muffler;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundManager.class)
public abstract class SoundManagerMixin {
	/** Merkt sich, was gerade zu hören war, für die Liste "Zuletzt". */
	@Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;", at = @At("HEAD"))
	private void gedxnken$remember(SoundInstance sound, CallbackInfoReturnable<?> cir) {
		Muffler.heard(sound.getId());
	}
}
