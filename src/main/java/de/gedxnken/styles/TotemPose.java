package de.gedxnken.styles;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;

/** Wer ein Totem in der Hand hat, streckt es vor sich oder hoch über den Kopf. */
public final class TotemPose {
	static final String[] POSES = {"Vor dir", "Über dem Kopf"};

	private static final Arm LEFT = Enum.valueOf(Arm.class, "LEFT");
	private static final Arm RIGHT = Enum.valueOf(Arm.class, "RIGHT");

	private TotemPose() {
	}

	/** Nach allen Bewegungen des Spiels, damit nichts davon die Haltung wieder überschreibt. */
	public static void apply(PlayerEntityModel model, PlayerEntityRenderState state) {
		StyleConfig config = StyleConfig.get();

		if (!config.enabled || !config.totemPose || state.isSwimming || state.isGliding || state.isUsingItem) {
			return;
		}

		MinecraftClient client = MinecraftClient.getInstance();

		if (config.totemPoseSelf && (client.player == null || state.id != client.player.getId())) {
			return;
		}

		raise(model.rightArm, state, RIGHT, config.totemPoseStyle);
		raise(model.leftArm, state, LEFT, config.totemPoseStyle);
	}

	private static void raise(ModelPart arm, PlayerEntityRenderState state, Arm side, int pose) {
		ItemStack stack = state.getItemStackForArm(side);

		// Beim Schlagen bewegt sich der Arm ganz normal.
		if (stack.isEmpty() || !DropLock.id(stack).equals("minecraft:totem_of_undying") || state.handSwingProgress > 0 && state.mainArm == side) {
			return;
		}

		float mirror = side == RIGHT ? 1 : -1;
		double breath = Math.sin(state.age * 0.067) * 0.03;
		arm.pitch = (float) ((pose == 0 ? -1.35 : -2.75) + breath);
		arm.yaw = mirror * (pose == 0 ? -0.12f : 0.1f);
		arm.roll = mirror * (pose == 0 ? 0 : -0.12f);
	}
}
