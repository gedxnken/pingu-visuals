package de.gedxnken.styles.mixin;

import de.gedxnken.styles.DebugGuard;
import net.minecraft.client.gui.hud.debug.DebugHudProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugHudProfile.class)
public abstract class DebugHudProfileMixin {
	@Inject(method = "toggleF3Enabled", at = @At("HEAD"), cancellable = true)
	private void gedxnken$askFirst(CallbackInfo ci) {
		if (!DebugGuard.allow(((DebugHudProfile) (Object) this).isF3Enabled())) {
			ci.cancel();
		}
	}
}
