package de.gedxnken.styles.mixin;

import de.gedxnken.styles.PauseMenu;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
	/** drawEntity(LivingEntity): Die Figur im Esc-Menü bekommt kein Namensschild, auch keins von Server oder anderen Mods. */
	@Inject(method = "method_48472", at = @At("RETURN"))
	private static void gedxnken$noLabel(LivingEntity entity, CallbackInfoReturnable<EntityRenderState> cir) {
		if (PauseMenu.drawing) {
			EntityRenderState state = cir.getReturnValue();
			state.displayName = null;

			if (state instanceof PlayerEntityRenderState player) {
				player.playerName = null;
			}
		}
	}
}
