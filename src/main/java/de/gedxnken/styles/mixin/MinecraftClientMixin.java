package de.gedxnken.styles.mixin;

import org.spongepowered.asm.mixin.injection.ModifyVariable;
import de.gedxnken.styles.ToolGuard;
import de.gedxnken.styles.Aim;
import de.gedxnken.styles.Outline;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
	@Inject(method = "hasOutline", at = @At("HEAD"), cancellable = true)
	private void gedxnken$outline(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (Aim.is(entity) || Outline.contains(entity) || Outline.isItem(entity)) {
			cir.setReturnValue(true);
		}
	}

	/** doAttack */
	@Inject(method = "method_1536", at = @At("HEAD"), cancellable = true)
	private void gedxnken$guardAttack(CallbackInfoReturnable<Boolean> cir) {
		if (ToolGuard.blocks()) {
			cir.setReturnValue(false);
		}
	}

	/** handleBlockBreaking: Mit false hört auch ein schon angefangener Block sauber auf. */
	@ModifyVariable(method = "method_1590", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private boolean gedxnken$guardMining(boolean breaking) {
		return breaking && !ToolGuard.blocks();
	}
}
