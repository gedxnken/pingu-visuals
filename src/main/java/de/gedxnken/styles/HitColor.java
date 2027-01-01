package de.gedxnken.styles;

import java.util.HashMap;
import java.util.Map;

import de.gedxnken.styles.mixin.OverlayTextureAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/** Wen man trifft, der leuchtet kurz in der eigenen Farbe auf, mit Rüstung. Auch das Rot des Spiels wird umgefärbt. */
public final class HitColor {
	static final String MODULE = "hit";
	static final int LEVELS = 8;
	/** So lange dauert es höchstens, bis der Server den Treffer bestätigt. */
	private static final long WAIT_MS = 250;
	private static final long LONGEST_MS = 1500;
	private static final int ROWS = 8;
	private static final int SIZE = 16;
	private static final int VANILLA = 0xB2FF0000;

	private static final Map<Integer, Long> HITS = new HashMap<>();
	private static int shown = VANILLA;

	private HitColor() {
	}

	private static boolean on() {
		StyleConfig config = StyleConfig.get();
		return config.enabled && config.hitColor;
	}

	static void clear() {
		HITS.clear();
	}

	public static void attacked(Entity target) {
		if (on() && target instanceof LivingEntity) {
			HITS.put(target.getId(), System.currentTimeMillis());
		}
	}

	public static boolean is(Entity entity) {
		if (HITS.isEmpty() || !on() || !(entity instanceof LivingEntity living)) {
			return false;
		}

		Long time = HITS.get(entity.getId());

		if (time == null || entity.isInvisible()) {
			return false;
		}

		long passed = System.currentTimeMillis() - time;

		if (passed > LONGEST_MS || passed > WAIT_MS && living.hurtTime <= 0) {
			HITS.remove(entity.getId());
			return false;
		}

		return living.hurtTime > 0 && Outline.clear(MinecraftClient.getInstance(), entity.getEyePos());
	}

	static int color() {
		StyleConfig config = StyleConfig.get();
		return Aim.encode(config.rgb(MODULE, 0), config.hitStrength, false);
	}

	/** Die obere Hälfte dieser kleinen Textur legt das Spiel über alles, was gerade Schaden nimmt. */
	static void tick(MinecraftClient client) {
		StyleConfig config = StyleConfig.get();
		// Der Alpha-Wert ist hier der Anteil, der vom Wesen übrig bleibt.
		int wanted = on() ? (255 - 255 * config.hitStrength / (LEVELS + 2)) << 24 | config.rgb(MODULE, 0) & 0xF8F8F8 : VANILLA;

		if (wanted == shown || client.gameRenderer == null) {
			return;
		}

		shown = wanted;
		NativeImageBackedTexture texture = ((OverlayTextureAccessor) client.gameRenderer.getOverlayTexture()).gedxnken$texture();
		NativeImage image = texture.getImage();

		for (int y = 0; y < ROWS; y++) {
			for (int x = 0; x < SIZE; x++) {
				image.setColorArgb(x, y, wanted);
			}
		}

		texture.upload();
	}
}
