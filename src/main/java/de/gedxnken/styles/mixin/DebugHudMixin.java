package de.gedxnken.styles.mixin;

import java.util.List;

import de.gedxnken.styles.CoordShuffler;
import net.minecraft.client.gui.hud.DebugHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(DebugHud.class)
public abstract class DebugHudMixin {
	@ModifyVariable(method = "drawText", at = @At("HEAD"), argsOnly = true)
	private List<String> gedxnken$hideCoords(List<String> lines) {
		return CoordShuffler.debug(lines);
	}
}
