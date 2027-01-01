package de.gedxnken.styles.mixin;

import de.gedxnken.styles.LagWatch;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin {
	@Inject(method = "addEntity", at = @At("TAIL"))
	private void gedxnken$appeared(Entity entity, CallbackInfo ci) {
		LagWatch.appeared(entity);
	}
}
