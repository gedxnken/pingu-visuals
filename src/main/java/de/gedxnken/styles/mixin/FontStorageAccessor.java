package de.gedxnken.styles.mixin;

import java.util.List;

import net.minecraft.client.font.Font;
import net.minecraft.client.font.FontStorage;
import net.minecraft.client.font.GlyphBaker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FontStorage.class)
public interface FontStorageAccessor {
	@Accessor("availableFonts")
	List<Font> gedxnken$fonts();

	@Accessor("glyphBaker")
	GlyphBaker gedxnken$baker();
}
