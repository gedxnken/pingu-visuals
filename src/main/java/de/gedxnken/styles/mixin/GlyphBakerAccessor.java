package de.gedxnken.styles.mixin;

import net.minecraft.client.font.GlyphBaker;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GlyphBaker.class)
public interface GlyphBakerAccessor {
	@Accessor("fontId")
	Identifier gedxnken$fontId();
}
