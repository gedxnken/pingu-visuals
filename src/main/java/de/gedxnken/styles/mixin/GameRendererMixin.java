package de.gedxnken.styles.mixin;

import de.gedxnken.styles.Heads;
import de.gedxnken.styles.PostEffects;
import de.gedxnken.styles.Stretch;
import de.gedxnken.styles.StyleConfig;
import de.gedxnken.styles.Zoom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/render/WorldRenderer;drawEntityOutlinesFramebuffer()V", shift = At.Shift.AFTER), require = 0)
	private void gedxnken$filters(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
		PostEffects.renderFilters();
	}

	/** renderWorld */
	@Inject(method = "method_3188", at = @At("HEAD"))
	private void gedxnken$world(RenderTickCounter tickCounter, CallbackInfo ci) {
		Heads.world = true;
	}

	@Inject(method = "method_3188", at = @At("RETURN"))
	private void gedxnken$worldDone(RenderTickCounter tickCounter, CallbackInfo ci) {
		Heads.world = false;
	}

	@Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
	private void gedxnken$noShake(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
		if (StyleConfig.get().enabled && StyleConfig.get().noShake) {
			ci.cancel();
		}
	}

	/** Auch der Sichtkegel, der entscheidet, was überhaupt gezeichnet wird. */
	@Inject(method = {"getBasicProjectionMatrix", "getProjectionMatrix"}, at = @At("RETURN"))
	private void gedxnken$stretch(float fov, CallbackInfoReturnable<Matrix4f> cir) {
		gedxnken$apply(cir.getReturnValue());
	}

	/**
	 * Andere Mods wie Rescale brechen getBasicProjectionMatrix am Anfang ab, dann läuft der Haken oben nie.
	 * Darum hier noch einmal, direkt nachdem renderWorld die Matrix bekommen hat.
	 */
	@ModifyVariable(method = "renderWorld", at = @At("STORE"), ordinal = 0, require = 0)
	private Matrix4f gedxnken$stretchWorld(Matrix4f projection) {
		gedxnken$apply(projection);
		return projection;
	}

	@Unique
	private static void gedxnken$apply(Matrix4f projection) {
		Window window = MinecraftClient.getInstance().getWindow();
		Stretch.apply(projection, window.getFramebufferWidth(), window.getFramebufferHeight());
	}

	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void gedxnken$zoom(Camera camera, float tickProgress, boolean changingFov,
			CallbackInfoReturnable<Float> cir) {
		// Ohne changingFov geht es um die Hand, die soll gleich groß bleiben.
		if (changingFov) {
			float fov = cir.getReturnValueF();
			float zoomed = Zoom.apply(fov);

			if (zoomed != fov) {
				cir.setReturnValue(zoomed);
			}
		}
	}
}
