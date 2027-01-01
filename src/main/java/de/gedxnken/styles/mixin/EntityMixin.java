package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Aim;
import de.gedxnken.styles.ElytraFirst;
import de.gedxnken.styles.StyleConfig;
import de.gedxnken.styles.Outline;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
	@Inject(method = "getTeamColorValue", at = @At("HEAD"), cancellable = true)
	private void gedxnken$outlineColor(CallbackInfoReturnable<Integer> cir) {
		if (Aim.is((Entity) (Object) this)) {
			cir.setReturnValue(Aim.color((Entity) (Object) this));
		} else if (Outline.contains((Entity) (Object) this)) {
			cir.setReturnValue(Aim.plain(StyleConfig.get().outlineRgb("outline")));
		} else if (ElytraFirst.marks((Entity) (Object) this)) {
			cir.setReturnValue(Aim.plain(ElytraFirst.outlineColor((Entity) (Object) this)));
		} else if (Outline.isItem((Entity) (Object) this)) {
			cir.setReturnValue(Aim.plain(StyleConfig.get().outlineRgb("itemOutline")));
		}
	}

	/** Liegende Items blendet das Spiel sonst schon nach etwa 16 Blöcken aus. */
	@Inject(method = "shouldRender(D)Z", at = @At("HEAD"), cancellable = true)
	private void gedxnken$itemDistance(double squaredDistance, CallbackInfoReturnable<Boolean> cir) {
		if (squaredDistance < Outline.ITEM_RANGE * Outline.ITEM_RANGE && Outline.isItem((Entity) (Object) this)) {
			cir.setReturnValue(true);
		}
	}
}
