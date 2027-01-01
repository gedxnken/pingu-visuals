package de.gedxnken.styles.survival;

import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Camera.class)
public interface CameraAccessor {
	@Invoker("method_19322")
	void pingu$setPos(Vec3d pos);

	@Invoker("method_19325")
	void pingu$setRotation(float yaw, float pitch);

	@Accessor("field_18719")
	void pingu$setThirdPerson(boolean value);
}
