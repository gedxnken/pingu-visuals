package de.gedxnken.styles;

import java.util.Map;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;

/** Stellt die Spieleinstellungen um, die am meisten FPS kosten, und merkt sich die alten Werte. */
final class FpsBoost {
	private static final int UNLIMITED = 260;
	private static final int VIEW = 12;
	private static final int BLEND = 2;
	private static final double ENTITIES = 1;

	private FpsBoost() {
	}

	static void set(boolean on) {
		StyleConfig config = StyleConfig.get();
		GameOptions options = MinecraftClient.getInstance().options;

		if (on == config.fpsBoost) {
			return;
		}

		config.fpsBoost = on;
		Map<String, Double> before = config.fpsBefore;

		if (on) {
			before.clear();
			before.put("vsync", options.getEnableVsync().getValue() ? 1.0 : 0.0);
			before.put("shadows", options.getEntityShadows().getValue() ? 1.0 : 0.0);
			before.put("fps", (double) options.getMaxFps().getValue());
			before.put("view", (double) options.getViewDistance().getValue());
			before.put("blend", (double) options.getBiomeBlendRadius().getValue());
			before.put("entities", options.getEntityDistanceScaling().getValue());
			options.getEnableVsync().setValue(false);
			options.getEntityShadows().setValue(false);
			options.getMaxFps().setValue(UNLIMITED);
			// Nur senken: Wer schon weniger eingestellt hat, behält das.
			options.getViewDistance().setValue(Math.min(VIEW, options.getViewDistance().getValue()));
			options.getBiomeBlendRadius().setValue(Math.min(BLEND, options.getBiomeBlendRadius().getValue()));
			options.getEntityDistanceScaling().setValue(Math.min(ENTITIES, options.getEntityDistanceScaling().getValue()));
		} else if (before.size() == 6) {
			options.getEnableVsync().setValue(before.get("vsync") > 0);
			options.getEntityShadows().setValue(before.get("shadows") > 0);
			options.getMaxFps().setValue(before.get("fps").intValue());
			options.getViewDistance().setValue(before.get("view").intValue());
			options.getBiomeBlendRadius().setValue(before.get("blend").intValue());
			options.getEntityDistanceScaling().setValue(before.get("entities"));
			before.clear();
		}

		options.write();
	}
}
