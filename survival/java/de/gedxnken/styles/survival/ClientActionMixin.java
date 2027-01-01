package de.gedxnken.styles.survival;

import de.gedxnken.styles.Survival;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** In der Freecam nur gucken: Schlagen und Benutzen ginge sonst dort los, wo die Figur steht. */
@Mixin(MinecraftClient.class)
public abstract class ClientActionMixin {
	@Inject(method = "method_1536", at = @At("HEAD"), cancellable = true)
	private void pingu$attack(CallbackInfoReturnable<Boolean> cir) {
		if (Survival.flying()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = {"method_1583", "method_1511"}, at = @At("HEAD"), cancellable = true)
	private void pingu$use(CallbackInfo ci) {
		if (Survival.flying()) {
			ci.cancel();
		}
	}

	@Inject(method = "method_1590", at = @At("HEAD"), cancellable = true)
	private void pingu$mine(boolean breaking, CallbackInfo ci) {
		if (Survival.flying()) {
			ci.cancel();
		}
	}
}
