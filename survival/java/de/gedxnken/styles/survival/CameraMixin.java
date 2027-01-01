package de.gedxnken.styles.survival;

import de.gedxnken.styles.Survival;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
	/** update: Am Ende steht die Kamera beim Spieler, von dort wird sie weggesetzt. */
	@Inject(method = "method_19321", at = @At("RETURN"))
	private void pingu$freecam(World world, Entity entity, boolean thirdPerson, boolean inverse, float tick, CallbackInfo ci) {
		if (Survival.flying()) {
			CameraAccessor camera = (CameraAccessor) this;
			Vec3d pos = Survival.move();
			camera.pingu$setRotation(Survival.yaw(), Survival.pitch());
			camera.pingu$setPos(pos);
			// Nur so zeichnet das Spiel die eigene Figur mit.
			camera.pingu$setThirdPerson(true);
		}
	}
}
