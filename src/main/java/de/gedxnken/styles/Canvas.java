package de.gedxnken.styles;

import java.util.function.IntBinaryOperator;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/** Bild mit runden Ecken, dessen Inhalt sich jederzeit neu zeichnen lässt. */
final class Canvas {
	private static int created;

	final int width;
	final int height;
	private final int radius;
	private final Identifier id = Identifier.of("gedxnkenstyles", "canvas/" + created++);
	private final NativeImage image;
	private final NativeImageBackedTexture texture;

	Canvas(int width, int height, int radius) {
		this.width = width;
		this.height = height;
		this.radius = radius;
		image = new NativeImage(width, height, true);
		texture = new NativeImageBackedTexture(id::toString, image);
		MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
	}

	/** Fragt jeden Pixel als ARGB ab und schickt das Bild an die Grafikkarte. */
	void paint(IntBinaryOperator pixels) {
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int argb = pixels.applyAsInt(x, y);
				double cover = cover(x, y);
				image.setColorArgb(x, y, cover >= 1 ? argb : StyleConfig.argb(cover * (argb >>> 24) / 255, argb));
			}
		}

		texture.upload();
	}

	private double cover(int x, int y) {
		double dx = Math.max(0, Math.max(radius - x - 0.5, x + 0.5 - (width - radius)));
		double dy = Math.max(0, Math.max(radius - y - 0.5, y + 0.5 - (height - radius)));
		return dx == 0 || dy == 0 ? 1 : Math.max(0, Math.min(1, radius - Math.hypot(dx, dy) + 0.5));
	}

	void draw(DrawContext context, int x, int y, int drawWidth, int drawHeight) {
		context.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, drawWidth, drawHeight, width, height, width, height,
				0xFFFFFFFF);
	}

	void close() {
		MinecraftClient.getInstance().getTextureManager().destroyTexture(id);
	}
}
