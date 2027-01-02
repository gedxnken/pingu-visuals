package de.gedxnken.styles;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.loader.api.FabricLoader;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class GedxnkenStyles implements ClientModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger("gedxnkenstyles");
	public static final ExecutorService WORKER = Executors.newFixedThreadPool(2, task -> {
		Thread thread = new Thread(task, "gedxnkenstyles-worker");
		thread.setDaemon(true);
		return thread;
	});

	static final String COMMAND = "pingu";
	private static final Set<String> BROKEN = new HashSet<>();
	private static final double INVSEE_RANGE = 64;

	/** Geheime Tasten einer Zusatzversion und ihr Name in den Einstellungen. */
	static final Map<KeyBinding, String> EXTRA_KEYS = new HashMap<>();

	static KeyBinding.Category category;
	static KeyBinding menuKey;
	static KeyBinding powerKey;
	static KeyBinding zoomKey;
	static KeyBinding chunksKey;
	static KeyBinding invseeKey;
	static KeyBinding spaceKey;
	static KeyBinding stretchKey;
	static KeyBinding lockKey;
	static KeyBinding inspectKey;
	static KeyBinding nextKey;
	static KeyBinding previousKey;
	static KeyBinding pauseKey;

	@Override
	public void onInitializeClient() {
		StyleConfig.load();

		category = KeyBinding.Category.create(Identifier.of("gedxnkenstyles", "keys"));
		menuKey = key("menu", 344, category); // Shift rechts
		powerKey = key("power", 72, category); // H
		chunksKey = key("chunks", -1, category);
		zoomKey = key("zoom", 67, category); // C
		StyleConfig config = StyleConfig.get();

		if (config.invseeKey == null) {
			config.invseeKey = oldBinding();
		}

		invseeKey = secretKey("invsee", 71, config.invseeKey, category); // G
		spaceKey = secretKey("space", 66, config.spaceKey, category); // B
		stretchKey = key("stretch", -1, category);
		lockKey = key("lock", 75, category); // K
		inspectKey = key("inspect", 86, category); // V
		nextKey = key("next", 262, category); // Pfeil rechts
		previousKey = key("previous", 263, category); // Pfeil links
		pauseKey = key("pause", 264, category); // Pfeil runter

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
				ClientCommandManager.literal(COMMAND).executes(context -> {
					// Von einem anderen Thread eingereiht, sonst schließt der Chat das Menü gleich wieder.
					WORKER.execute(() -> onClientThread(
							() -> MinecraftClient.getInstance().setScreen(Board.menu())));
					return 1;
				})));

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
				ClientCommandManager.literal("tps").executes(context -> {
					ClientPlayerEntity player = MinecraftClient.getInstance().player;

					if (player != null) {
						Tps.report(Tps.current(), Tps.average(), LagWatch.ping(), Hud.daysRun(), Hud.daysCalendar())
								.forEach(line -> player.sendMessage(Text.literal(line), false));
					}

					return 1;
				})));

		// Wer die einzelne Whois-Mod noch hat, behält deren Befehl.
		if (!FabricLoader.getInstance().isModLoaded("whoismod")) {
			ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
					ClientCommandManager.literal("whois").then(ClientCommandManager.argument("name", StringArgumentType.word()).suggests((context, builder) -> {
						String typed = builder.getRemaining().toLowerCase(Locale.ROOT);

						for (String player : context.getSource().getPlayerNames()) {
							if (player.toLowerCase(Locale.ROOT).startsWith(typed)) {
								builder.suggest(player);
							}
						}

						return builder.buildFuture();
					}).executes(context -> {
						String name = StringArgumentType.getString(context, "name");
						WORKER.execute(() -> onClientThread(() -> MinecraftClient.getInstance().setScreen(new WhoisScreen(name))));
						return 1;
					}))));
		}

		// Vor dem Chat: Diese Stelle zeichnet das Spiel immer, die Untertitel am Ende dagegen nicht.
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.of("gedxnkenstyles", "hud"),
				(context, tickCounter) -> draw("HUD", () -> Hud.render(context)));
		// Nur Servermeldungen, kein Chat von Spielern.
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			Opponents.onMessage(message.getString());

			if (!overlay) {
				Msgs.onMessage(message.getString());
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
		WorldRenderEvents.START_MAIN.register(context -> {
			Vec3d camera = context.worldState().cameraRenderState.pos;
			draw("Himmel", SkyRenderer::render);
			draw("Himmels-Effekte", SkyEffects::render);
			draw("Lyrics", () -> SkyLyrics.render(camera));
		});
		WorldRenderEvents.BEFORE_ENTITIES.register(context -> {
			Vec3d camera = context.worldState().cameraRenderState.pos;
			draw("Spiegelung", () -> Reflections.render(camera, false));
			draw("Block-Welle", () -> BlockWave.render(camera, context.commandQueue()));
		});
		// Mit leuchtendem Rahmen stört die schwarze Linie des Spiels.
		WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register(
				(context, outline) -> !StyleConfig.get().enabled || !StyleConfig.get().blockGlow);
		WorldRenderEvents.END_MAIN.register(context -> {
			Vec3d camera = context.worldState().cameraRenderState.pos;
			draw("Wasser-Spiegelung", () -> Reflections.render(camera, true));
			draw("Effekte", () -> StyleEffects.render(camera));
			draw("Verwandlung", () -> Morphs.render(camera));
			draw("Backbling", () -> Backbling.render(camera));
			draw("Flügel", () -> Wings.render(camera));
			draw("Aura", () -> Aura.render(camera));
			draw("Hitboxen", () -> Hitboxes.render(camera));
			draw("Visuals", () -> Visuals.render(camera));
			draw("Totem-Pop", () -> TotemPop.render(camera));
			draw("Wichtige Items", () -> ElytraFirst.render(camera));
		});

		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			Settings.open(screen);

			if (screen instanceof GameMenuScreen menu) {
				ServerListButton.add(menu);
			}

			if (screen instanceof HandledScreen<?> handled) {
				draw("Queue-Knöpfe", () -> DuelButtons.add(handled));
				ScreenKeyboardEvents.allowKeyPress(screen).register((current, input) -> {
					if (!lockKey.matchesKey(input)) {
						return true;
					}

					return !DropLock.toggleHovered(handled);
				});
			}
		});

		SkyRenderer.reload();
		SpotifyWatcher.start();
	}

	/** Ein Effekt, der einen Fehler wirft, bleibt bis zum Neustart aus, statt das Spiel abstürzen zu lassen. */
	public static void draw(String effect, Runnable render) {
		if (!StyleConfig.get().enabled || BROKEN.contains(effect)) {
			return;
		}

		try {
			render.run();
		} catch (RuntimeException | LinkageError e) {
			BROKEN.add(effect);
			LOGGER.warn("Effekt abgeschaltet: " + effect, e);
			message("Pingu Visuals: " + Lang.t("Effekt") + " \"" + Lang.t(effect) + "\"" + Lang.t(" abgeschaltet, siehe latest.log"));
		}
	}

	/** Nicht angemeldet, damit sie nicht in den Steuerungseinstellungen stehen. Die Belegung merkt sich die Mod selbst. */
	private static KeyBinding secretKey(String name, int code, String saved, KeyBinding.Category category) {
		KeyBinding key = new KeyBinding("key.gedxnkenstyles." + name, code, category);

		if (saved != null) {
			try {
				key.setBoundKey(InputUtil.fromTranslationKey(saved));
				KeyBinding.updateKeysByCode();
			} catch (IllegalArgumentException e) {
				LOGGER.warn("Unbekannte Taste " + saved, e);
			}
		}

		return key;
	}

	/** Chatbefehl, der eine Seite öffnet. Von einem anderen Thread eingereiht, sonst schließt der Chat sie gleich wieder. */
	static KeyBinding extraKey(String name, int code) {
		KeyBinding key = secretKey(name, code, StyleConfig.get().extraKeys.get(name), category);
		EXTRA_KEYS.put(key, name);
		return key;
	}

	/** Belegung aus der Zeit, als die Taste noch in den Einstellungen des Spiels stand. */
	private static String oldBinding() {
		Path options = FabricLoader.getInstance().getConfigDir().resolveSibling("options.txt");
		String start = "key_key.gedxnkenstyles.invsee:";

		try (Stream<String> lines = Files.lines(options)) {
			return lines.filter(line -> line.startsWith(start)).map(line -> line.substring(start.length())).findFirst().orElse(null);
		} catch (IOException | UncheckedIOException e) {
			return null;
		}
	}

	private static KeyBinding key(String name, int code, KeyBinding.Category category) {
		return Keys.add(name, KeyBindingHelper.registerKeyBinding(new KeyBinding("key.gedxnkenstyles." + name, code, category)));
	}

	private void tick(MinecraftClient client) {
		Keys.tick(client);
		HitColor.tick(client);
		CleanFont.tick(client);
		MarketSkin.tick();

		if (client.player == null || client.world == null) {
			Outline.clear();
			Reflections.clear();
			StyleEffects.clear();
			Visuals.clear();
			TotemPop.clear();
			LagWatch.clear();
			ElytraFirst.clear();
			Aim.clear();
			HitColor.clear();
			Opponents.clear();
			Tps.clear();
			Purse.clear();
			Wardrobe.clear();
			return;
		}

		Wardrobe.tick(client);
		ElytraFirst.tick(client);
		LagWatch.tick();
		Outline.tick(client);
		Reflections.tick(client);
		StyleEffects.tick(client);
		Visuals.tick(client);
		Opponents.tick(client);
		Hud.tick(client.player);
		SkyLyrics.tick();
		ButterflyKnife.tick(client);

		boolean reload = false;

		while (chunksKey.wasPressed()) {
			reload = true;
		}

		if (reload) {
			// Dasselbe wie F3 + A.
			client.worldRenderer.reload();
			message("Chunks neu geladen");
		}

		while (menuKey.wasPressed()) {
			client.setScreen(Board.menu());
		}

		while (powerKey.wasPressed()) {
			StyleConfig config = StyleConfig.get();
			config.enabled = !config.enabled;
			config.save();
			message("Pingu Visuals " + Lang.t(config.enabled ? "an" : "aus"));
		}

		while (invseeKey.wasPressed()) {
			invsee(client);
		}

		while (spaceKey.wasPressed()) {
			if (StyleConfig.get().elytraFirst) {
				ElytraFirst.makeSpace(client);
			}
		}

		while (stretchKey.wasPressed()) {
			StyleConfig config = StyleConfig.get();
			config.stretch = !config.stretch;
			config.save();
			message("Stretched Res " + Lang.t(config.stretch ? "an" : "aus"));
		}

		while (lockKey.wasPressed()) {
			DropLock.toggle(client.player.getInventory().getSelectedStack());
		}

		music(nextKey, "next");
		music(previousKey, "previous");
		music(pauseKey, "toggle");

		while (inspectKey.wasPressed()) {
			ButterflyKnife.inspect();
		}
	}

	private static void music(KeyBinding key, String command) {
		while (key.wasPressed()) {
			if (StyleConfig.get().enabled && StyleConfig.get().musicKeys) {
				SpotifyWatcher.send(command);
			}
		}
	}

	private static void invsee(MinecraftClient client) {
		Vec3d start = client.player.getEyePos();
		Vec3d end = start.add(client.player.getRotationVec(1).multiply(INVSEE_RANGE));
		PlayerEntity target = null;
		double best = Double.MAX_VALUE;

		for (PlayerEntity player : (List<? extends PlayerEntity>) client.world.getPlayers()) {
			double distance = player.getEyePos().distanceTo(start);

			// Etwas größere Trefferbox, damit man auf Entfernung nicht pixelgenau zielen muss.
			if (player != client.player && distance < best && Outline.canSeePlayer(client, player)
					&& player.getBoundingBox().expand(0.2 + distance * 0.01).raycast(start, end).isPresent()) {
				target = player;
				best = distance;
			}
		}

		if (target == null) {
			message("Du schaust keinen Spieler an.");
		} else {
			client.getNetworkHandler().sendChatCommand("invsee " + target.getNameForScoreboard());
		}
	}

	/** Kurzer Text über der Hotbar. */
	public static void message(String text) {
		PlayerEntity player = MinecraftClient.getInstance().player;

		if (player != null) {
			player.sendMessage(Text.literal(Lang.t(text)), true);
		}
	}

	public static void onClientThread(Runnable task) {
		Executor client = MinecraftClient.getInstance();
		client.execute(task);
	}
}
