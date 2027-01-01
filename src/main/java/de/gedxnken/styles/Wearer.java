package de.gedxnken.styles;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Ein Spieler mit seinen Cosmetics. config ist beim eigenen die normale, bei anderen nur das, was sie teilen. */
record Wearer(AbstractClientPlayerEntity player, StyleConfig config, Motion motion, boolean self) {
	/** In der Ego-Sicht steckt die Kamera im eigenen Körper. */
	boolean inside() {
		return self && MinecraftClient.getInstance().options.getPerspective().isFirstPerson();
	}

	Vec3d velocity() {
		return self ? player.getVelocity() : motion.velocity;
	}

	/** Licht dort, wo der Spieler steht, 0 bis 1. */
	double light() {
		Vec3d pos = player.getLerpedPos(1);
		return Math.min(15, MinecraftClient.getInstance().world.getLightLevel(new BlockPos((int) Math.floor(pos.x), (int) Math.floor(pos.y + 1), (int) Math.floor(pos.z)))) / 15.0;
	}
}
