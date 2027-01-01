package de.gedxnken.styles.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import de.gedxnken.styles.CleanFont;
import net.minecraft.client.gui.render.state.GlyphGuiElementRenderState;
import net.minecraft.client.texture.TextureSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GlyphGuiElementRenderState.class)
public abstract class GlyphGuiElementRenderStateMixin {
	/** textureSetup: Das Spiel nimmt für Text harte Pixel, unsere Buchstaben brauchen weiche Kanten. */
	@Inject(method = "comp_4056", at = @At("RETURN"), cancellable = true, require = 0)
	private void gedxnken$smooth(CallbackInfoReturnable<TextureSetup> cir) {
		GpuTextureView view = cir.getReturnValue() == null ? null : cir.getReturnValue().comp_4052();

		if (CleanFont.isOurs(view)) {
			cir.setReturnValue(TextureSetup.withLightmap(view, RenderSystem.getSamplerCache().get(FilterMode.LINEAR)));
		}
	}
}
