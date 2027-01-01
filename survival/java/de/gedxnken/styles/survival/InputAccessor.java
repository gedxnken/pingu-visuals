package de.gedxnken.styles.survival;

import net.minecraft.client.input.Input;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Input.class)
public interface InputAccessor {
	@Accessor("field_55868")
	void pingu$setMovement(Vec2f movement);
}
