package de.gedxnken.styles.mixin;

import de.gedxnken.styles.TotemPop;
import de.gedxnken.styles.Tps;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
	@Inject(method = "onEntityStatus", at = @At("HEAD"))
	private void gedxnken$beforeStatus(EntityStatusS2CPacket packet, CallbackInfo ci) {
		TotemPop.before(packet);
	}

	@Inject(method = "onEntityStatus", at = @At("TAIL"))
	private void gedxnken$afterStatus(EntityStatusS2CPacket packet, CallbackInfo ci) {
		TotemPop.after();
	}

	/** Meist kommt der erste Aufruf im Netzwerk-Thread, genau dann ist das Paket da. Steckt es in einem Bündel, gibt es nur den im Hauptthread. */
	@Inject(method = "onWorldTimeUpdate", at = @At("HEAD"))
	private void gedxnken$measureTps(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
		Tps.onPacket(packet, packet.time());
	}
}
