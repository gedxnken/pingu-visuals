package de.gedxnken.styles;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Die Cosmetics als kleines JSON, so wie sie zum Server gehen und von dort kommen. Den Aufbau prüft auch server/src/look.js. */
final class SharedLook {
	private static final String NAME = "[A-Za-z0-9_]{2,16}";
	/** Zahlen aus der Config und wie viele Möglichkeiten es gibt. */
	private static final Map<String, Integer> NUMBERS = Map.ofEntries(Map.entry("morphModel", Morphs.FIGURES.size()), Map.entry("miniModel", Morphs.FIGURES.size() + 1), Map.entry("miniPlace", Minis.PLACES.length),
			Map.entry("miniSide", Minis.SIDES.length), Map.entry("wingModel", WingModels.WINGS.size()), Map.entry("wingTips", Wings.TIPS.length), Map.entry("elytraModel", WingModels.ELYTRA.size()),
			Map.entry("elytraTips", Wings.TIPS.length), Map.entry("backblingModel", Backbling.NAMES.length), Map.entry("auraModel", Aura.NAMES.length));
	/** Ohne diese Zahl ist das Modul nicht zu zeichnen. */
	private static final Map<String, String> MODELS = Map.of("morph", "morphModel", "minis", "miniModel", "wings", "wingModel", "elytraWings", "elytraModel", "backbling", "backblingModel", "aura", "auraModel");
	private static final List<String> MODULES = List.of("morph", "minis", "wings", "elytraWings", "backbling", "aura", "halo", "trail", "orbs");
	private static final List<String> PROPERTIES = List.of("size", "speed", "spread", "flap", "aura", "dust", "length");

	private SharedLook() {
	}

	private static boolean on(StyleConfig config, String module) {
		return switch (module) {
			case "morph" -> config.morph;
			case "minis" -> config.minis;
			case "wings" -> config.wings;
			case "elytraWings" -> config.elytraWings;
			case "backbling" -> config.backbling;
			case "aura" -> config.aura;
			case "halo" -> config.halo;
			case "trail" -> config.trail;
			default -> config.orbs;
		};
	}

	private static void turn(StyleConfig config, String module, boolean on) {
		switch (module) {
			case "morph" -> config.morph = on;
			case "minis" -> config.minis = on;
			case "wings" -> config.wings = on;
			case "elytraWings" -> config.elytraWings = on;
			case "backbling" -> config.backbling = on;
			case "aura" -> config.aura = on;
			case "halo" -> config.halo = on;
			case "trail" -> config.trail = on;
			default -> config.orbs = on;
		}
	}

	private static int number(StyleConfig config, String name) {
		return switch (name) {
			case "morphModel" -> config.morphModel;
			case "miniModel" -> config.miniModel;
			case "miniPlace" -> config.miniPlace;
			case "miniSide" -> config.miniSide;
			case "wingModel" -> config.wingModel;
			case "wingTips" -> config.wingTips;
			case "elytraModel" -> config.elytraModel;
			case "elytraTips" -> config.elytraTips;
			case "backblingModel" -> config.backblingModel;
			default -> config.auraModel;
		};
	}

	private static void number(StyleConfig config, String name, int value) {
		switch (name) {
			case "morphModel" -> config.morphModel = value;
			case "miniModel" -> config.miniModel = value;
			case "miniPlace" -> config.miniPlace = value;
			case "miniSide" -> config.miniSide = value;
			case "wingModel" -> config.wingModel = value;
			case "wingTips" -> config.wingTips = value;
			case "elytraModel" -> config.elytraModel = value;
			case "elytraTips" -> config.elytraTips = value;
			case "backblingModel" -> config.backblingModel = value;
			default -> config.auraModel = value;
		}
	}

	/** Nur die Cosmetics, sonst verlässt nichts aus den Einstellungen den PC. */
	static JsonObject pack(StyleConfig config) {
		JsonArray on = new JsonArray();
		JsonObject set = new JsonObject();
		JsonObject colors = new JsonObject();
		JsonObject tune = new JsonObject();

		for (String module : MODULES) {
			if (!config.enabled || !on(config, module)) {
				continue;
			}

			on.add(module);

			if (config.rainbow(module)) {
				colors.addProperty(module, StyleConfig.OWN_RAINBOW);
			} else if (config.hasOwn(module) || !Wings.owns(module)) {
				colors.addProperty(module, config.rgb(module, 0) & 0xFFFFFF);
			}

			for (String property : PROPERTIES) {
				Integer value = config.tune.get(module + "." + property);

				if (value != null) {
					tune.addProperty(module + "." + property, value);
				}
			}
		}

		for (String name : new TreeMap<>(NUMBERS).keySet()) {
			set.addProperty(name, number(config, name));
		}

		set.addProperty("miniMove", config.miniMove ? 1 : 0);
		JsonObject look = new JsonObject();
		look.add("on", on);
		look.add("set", set);
		look.add("colors", colors);
		look.add("tune", tune);

		// Eigene Bilddateien bleiben auf dem PC, andere sehen dann den normalen Skin.
		if (config.enabled && Skins.player(config.headSkin) != null) {
			look.addProperty("head", Skins.player(config.headSkin));
		}

		if (config.enabled && config.minis && Skins.player(config.miniSkin) != null) {
			look.addProperty("mini", Skins.player(config.miniSkin));
		}

		return look;
	}

	/** Liest, was vom Server kommt, und glaubt ihm dabei nichts ungeprüft. */
	static StyleConfig unpack(JsonObject look) {
		StyleConfig config = new StyleConfig();
		JsonObject set = object(look, "set");
		JsonObject colors = object(look, "colors");
		JsonObject tune = object(look, "tune");
		List<JsonElement> on = look.get("on") instanceof JsonArray array ? array.asList() : List.of();

		for (Map.Entry<String, Integer> entry : NUMBERS.entrySet()) {
			int value = whole(set.get(entry.getKey()), -1);
			number(config, entry.getKey(), value >= 0 && value < entry.getValue() ? value : 0);
		}

		for (String module : MODULES) {
			String model = MODELS.get(module);
			int value = model == null ? 0 : whole(set.get(model), -1);
			// Eine Figur aus einer neueren Version kennt diese hier noch nicht, dann lieber nichts zeigen als etwas Falsches.
			boolean known = value >= 0 && (model == null || value < NUMBERS.get(model));
			turn(config, module, known && on.stream().anyMatch(one -> one.isJsonPrimitive() && one.getAsString().equals(module)));
			int color = whole(colors.get(module), -2);

			if (color >= StyleConfig.OWN_RAINBOW && color <= 0xFFFFFF) {
				config.colors.put(module, color);
			}

			for (String property : PROPERTIES) {
				int part = whole(tune.get(module + "." + property), -1);

				if (part >= 0) {
					config.tune.put(module + "." + property, limit(module, property, part));
				}
			}
		}

		config.miniMove = whole(set.get("miniMove"), 1) != 0;
		config.headSkin = name(look.get("head"));
		config.miniSkin = name(look.get("mini"));
		return config;
	}

	/** Andere sollen niemandem den Bildschirm zustellen und in einer Verwandlung ungefähr so groß sein wie ihre Hitbox. */
	private static int limit(String module, String property, int value) {
		return property.equals("size") && module.equals("morph") ? Math.max(85, Math.min(115, value)) : Math.max(0, Math.min(property.equals("size") ? 160 : 250, value));
	}

	private static String name(JsonElement value) {
		return value != null && value.isJsonPrimitive() && value.getAsString().matches(NAME) ? Skins.named(value.getAsString()) : "";
	}

	private static JsonObject object(JsonObject from, String key) {
		return from.get(key) instanceof JsonObject found ? found : new JsonObject();
	}

	private static int whole(JsonElement value, int fallback) {
		return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsInt() : fallback;
	}
}
