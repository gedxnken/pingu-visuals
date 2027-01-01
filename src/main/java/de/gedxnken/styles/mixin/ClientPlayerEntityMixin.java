package de.gedxnken.styles.mixin;

import de.gedxnken.styles.DropLock;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
	@Inject(method = "dropSelectedItem", at = @At("HEAD"), cancellable = true)
	private void gedxnken$blockDrop(boolean entireStack, CallbackInfoReturnable<Boolean> cir) {
		ClientPlayerEntity player = (ClientPlayerEntity) (Object) this;

		if (DropLock.isLocked(player.getInventory().getSelectedStack())) {
			DropLock.warn();
			cir.setReturnValue(false);
		}
	}
}
