package de.gedxnken.styles.mixin;

import de.gedxnken.styles.ButterflyKnife;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
	@Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
	private void gedxnken$butterfly(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
			float swing, ItemStack stack, float equip, MatrixStack matrices, OrderedRenderCommandQueue queue,
			int light, CallbackInfo ci) {
		if (ButterflyKnife.replaces(stack)) {
			boolean right = hand.name().equals("MAIN_HAND") == player.getMainArm().name().equals("RIGHT");
			ButterflyKnife.render(matrices, queue, stack, right, swing, equip, light);
			ci.cancel();
		}
	}
}
