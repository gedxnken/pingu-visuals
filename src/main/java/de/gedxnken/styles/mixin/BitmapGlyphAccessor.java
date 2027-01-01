package de.gedxnken.styles.mixin;

import net.minecraft.client.font.BitmapFont;
import net.minecraft.client.texture.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Felder eines Record, sie heißen im Spiel anders als ihre Methoden in Yarn. */
@Mixin(BitmapFont.BitmapFontGlyph.class)
public interface BitmapGlyphAccessor {
	@Accessor("comp_603")
	float gedxnken$scaleFactor();

	@Accessor("comp_604")
	NativeImage gedxnken$image();

	@Accessor("comp_605")
	int gedxnken$x();

	@Accessor("comp_606")
	int gedxnken$y();

	@Accessor("comp_607")
	int gedxnken$width();

	@Accessor("comp_608")
	int gedxnken$height();

	@Accessor("comp_610")
	int gedxnken$ascent();
}
