package de.gedxnken.styles.survival;

import de.gedxnken.styles.Survival;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {
	/** tick: Die Lauftasten bewegen die Kamera, die Figur bleibt stehen. */
	@Inject(method = "method_3129", at = @At("RETURN"))
	private void pingu$stand(CallbackInfo ci) {
		if (Survival.flying()) {
			((Input) (Object) this).playerInput = PlayerInput.DEFAULT;
			((InputAccessor) this).pingu$setMovement(Vec2f.ZERO);
		}
	}
}
