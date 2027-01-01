package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Settings;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameOptionsScreen.class)
public abstract class GameOptionsScreenMixin {
	/** init: Vor dem Aufbau Platz für das Suchfeld schaffen. */
	@Inject(method = "method_25426", at = @At("HEAD"))
	private void gedxnken$room(CallbackInfo ci) {
		GameOptionsScreen screen = (GameOptionsScreen) (Object) this;

		if (Settings.searchable(screen)) {
			screen.layout.setHeaderHeight(Settings.HEADER);
		}
	}

	@Inject(method = "method_25419", at = @At("HEAD"))
	private void gedxnken$close(CallbackInfo ci) {
		Settings.close((GameOptionsScreen) (Object) this);
	}
}
