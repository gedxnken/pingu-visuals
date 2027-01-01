package de.gedxnken.styles.mixin;

import de.gedxnken.styles.HitColor;
import de.gedxnken.styles.DropLock;
import de.gedxnken.styles.LagWatch;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Letzte Stelle vor dem Server: fängt auch Klicks ab, die andere Mods direkt auslösen. */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {
	@Unique
	private boolean gedxnken$crystal;

	@Inject(method = "interactBlock", at = @At("HEAD"))
	private void gedxnken$beforePlace(ClientPlayerEntity player, Hand hand, BlockHitResult hit, CallbackInfoReturnable<ActionResult> cir) {
		// Vorher merken: Der letzte Kristall ist danach aus der Hand.
		gedxnken$crystal = Registries.ITEM.getId(player.getStackInHand(hand).getItem()).toString().equals("minecraft:end_crystal");
	}

	@Inject(method = "interactBlock", at = @At("RETURN"))
	private void gedxnken$afterPlace(ClientPlayerEntity player, Hand hand, BlockHitResult hit, CallbackInfoReturnable<ActionResult> cir) {
		if (gedxnken$crystal && cir.getReturnValue().isAccepted()) {
			LagWatch.placed(hit.getBlockPos());
		}
	}

	@Inject(method = "attackEntity", at = @At("HEAD"))
	private void gedxnken$attack(PlayerEntity player, Entity target, CallbackInfo ci) {
		LagWatch.attacked(target);
		HitColor.attacked(target);
	}

	@Inject(method = "clickSlot", at = @At("HEAD"), cancellable = true)
	private void gedxnken$blockDrop(int syncId, int slotId, int button, SlotActionType action, PlayerEntity player,
			CallbackInfo ci) {
		if (DropLock.blocksClick(player, slotId, action)) {
			ci.cancel();
		}
	}
}
