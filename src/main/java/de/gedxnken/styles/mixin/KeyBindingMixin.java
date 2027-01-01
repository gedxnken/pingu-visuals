package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Hud;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyBinding.class)
public abstract class KeyBindingMixin {
	@Inject(method = "onKeyPressed", at = @At("HEAD"))
	private static void gedxnken$countClicks(InputUtil.Key key, CallbackInfo ci) {
		MinecraftClient client = MinecraftClient.getInstance();

		if (client.options == null) {
			return;
		}

		if (key.equals(KeyBindingHelper.getBoundKeyOf(client.options.attackKey))) {
			Hud.onPress(true);
		} else if (key.equals(KeyBindingHelper.getBoundKeyOf(client.options.useKey))) {
			Hud.onPress(false);
		}
	}
}
