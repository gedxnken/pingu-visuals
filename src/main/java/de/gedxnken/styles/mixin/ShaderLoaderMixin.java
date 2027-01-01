package de.gedxnken.styles.mixin;

import de.gedxnken.styles.PostEffects;
import java.util.Set;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.gl.ShaderLoader;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ShaderLoader.class)
public abstract class ShaderLoaderMixin {
	@Inject(method = "loadPostEffect(Lnet/minecraft/util/Identifier;Ljava/util/Set;)Lnet/minecraft/client/gl/PostEffectProcessor;",
			at = @At("HEAD"), cancellable = true)
	private void gedxnken$outlineStyle(Identifier id, Set<Identifier> targets,
			CallbackInfoReturnable<PostEffectProcessor> cir) {
		Identifier own = PostEffects.outline(id);
		PostEffectProcessor effect = own == null ? null : ((ShaderLoader) (Object) this).loadPostEffect(own, targets);

		// Lädt die eigene Fassung nicht, bleibt die des Spiels.
		if (effect != null) {
			cir.setReturnValue(effect);
		}
	}
}
