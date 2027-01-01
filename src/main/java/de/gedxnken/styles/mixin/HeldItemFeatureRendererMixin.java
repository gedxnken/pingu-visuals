package de.gedxnken.styles.mixin;

import de.gedxnken.styles.ButterflyKnife;
import de.gedxnken.styles.Minis;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.ModelWithArms;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Das Item in der Hand von außen gesehen, also mit F5 und bei anderen Spielern. */
@Mixin(HeldItemFeatureRenderer.class)
public abstract class HeldItemFeatureRendererMixin {
	/** renderItem läuft für beide Arme, auch mit leerer Hand. */
	@Inject(method = "method_4192", at = @At("HEAD"))
	private void gedxnken$mini(ArmedEntityRenderState state, ItemRenderState item, ItemStack stack, Arm arm, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
		boolean right = arm.name().equals("RIGHT");

		if (!(state instanceof PlayerEntityRenderState player) || !Minis.wanted(player.id, right)) {
			return;
		}

		matrices.push();

		if (!Minis.shoulder(player.id) && ((HeldItemFeatureRenderer<?, ?>) (Object) this).getContextModel() instanceof ModelWithArms<?> model) {
			@SuppressWarnings("unchecked")
			ModelWithArms<ArmedEntityRenderState> arms = (ModelWithArms<ArmedEntityRenderState>) model;
			arms.setArmAngle(state, arm, matrices);
			Minis.submit(player.id, matrices, queue, right, light);
		} else if (Minis.shoulder(player.id) && ((HeldItemFeatureRenderer<?, ?>) (Object) this).getContextModel() instanceof BipedEntityModel<?> model) {
			model.body.applyTransform(matrices);
			Minis.submit(player.id, matrices, queue, right, light);
		}

		matrices.pop();
	}

	/** renderItem */
	@Inject(method = "method_4192", at = @At("HEAD"), cancellable = true)
	private void gedxnken$butterfly(ArmedEntityRenderState state, ItemRenderState item, ItemStack stack, Arm arm, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
		if (!(state instanceof PlayerEntityRenderState player) || !ButterflyKnife.replaces(player.id, stack)
				|| !(((HeldItemFeatureRenderer<?, ?>) (Object) this).getContextModel() instanceof ModelWithArms<?> model)) {
			return;
		}

		@SuppressWarnings("unchecked")
		ModelWithArms<ArmedEntityRenderState> arms = (ModelWithArms<ArmedEntityRenderState>) model;
		boolean right = arm.name().equals("RIGHT");
		matrices.push();
		arms.setArmAngle(state, arm, matrices);
		matrices.multiply(new Quaternionf().rotationX((float) Math.toRadians(-90)));
		matrices.multiply(new Quaternionf().rotationY((float) Math.toRadians(180)));
		matrices.translate((right ? 1 : -1) / 16f, 0.125f, -0.625f);
		ButterflyKnife.renderThird(matrices, queue, player.id, stack, right, arm == state.mainArm, light);
		matrices.pop();
		ci.cancel();
	}
}
