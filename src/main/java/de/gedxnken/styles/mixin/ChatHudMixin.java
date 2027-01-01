package de.gedxnken.styles.mixin;

import de.gedxnken.styles.ChatTimes;
import de.gedxnken.styles.GedxnkenStyles;
import de.gedxnken.styles.Heads;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
	/** addVisibleMessage */
	@Inject(method = "method_1815", at = @At("HEAD"))
	private void gedxnken$time(ChatHudLine line, CallbackInfo ci) {
		ChatTimes.added(line.creationTick());
	}

	/** addVisibleMessage: der Kopf kommt erst in die Anzeige, nicht in den gespeicherten Text. */
	@ModifyVariable(method = "method_1815", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private ChatHudLine gedxnken$head(ChatHudLine line) {
		return Heads.chat(line);
	}

	/** render mit offenem Chat */
	@Inject(method = "method_75804", at = @At("RETURN"))
	private void gedxnken$hover(DrawContext context, TextRenderer font, int tick, int mouseX, int mouseY, boolean open, boolean other, CallbackInfo ci) {
		if (open) {
			GedxnkenStyles.draw("Chat-Uhrzeit", () -> ChatTimes.render((ChatHudAccessor) this, context, font, mouseX, mouseY));
		}
	}
}
