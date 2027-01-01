package de.gedxnken.styles.mixin;

import java.util.Set;

import de.gedxnken.styles.CleanFont;
import net.minecraft.client.font.FontStorage;
import net.minecraft.client.font.Glyph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FontStorage.class)
public abstract class FontStorageMixin {
	@Unique
	private CleanFont.Look gedxnken$look;
	@Unique
	private boolean gedxnken$measured;

	@Inject(method = "setActiveFilters", at = @At("HEAD"))
	private void gedxnken$forget(Set<?> filters, CallbackInfo ci) {
		gedxnken$measured = false;
	}

	/** Direkt nachdem eine Schrift das Zeichen geliefert hat. */
	@ModifyVariable(method = "findGlyph(I)Lnet/minecraft/client/font/FontStorage$GlyphPair;", at = @At("STORE"), ordinal = 0, require = 0)
	private Glyph gedxnken$clean(Glyph original, int codePoint) {
		if (original == null || !CleanFont.covers(codePoint)) {
			return original;
		}

		if (!gedxnken$measured) {
			gedxnken$measured = true;
			FontStorageAccessor storage = (FontStorageAccessor) this;
			String id = ((GlyphBakerAccessor) storage.gedxnken$baker()).gedxnken$fontId().toString();
			gedxnken$look = CleanFont.look(storage.gedxnken$fonts(), id.equals("minecraft:default"));
		}

		return CleanFont.replace(original, codePoint, gedxnken$look);
	}
}
