package de.gedxnken.styles;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.command.DefaultPermissions;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Nur in der Survival-Version: Freecam und Schlagen durch Pflanzen. Beides geht in der eigenen Welt, auch wenn Freunde
 * drin sind, und auf fremden Servern nur mit OP. Dort hat es einem dann der Betreiber selbst erlaubt.
 */
public final class Survival implements ClientModInitializer {
	private static final String PLANTS = "survival.plants";
	private static final String SPEED = "freecam.speed";
	private static final double BLOCKS_PER_SECOND = 10;
	private static final double FAST = 3;
	private static final double SMOOTH = 14;
	private static final float TURN = 0.15f;
	// Im fertigen Spiel heißen die Felder anders, nur die Namen der Werte sind geblieben.
	private static final HitResult.Type BLOCK = Enum.valueOf(HitResult.Type.class, "BLOCK");
	private static final HitResult.Type MISS = Enum.valueOf(HitResult.Type.class, "MISS");
	private static final RaycastContext.ShapeType COLLIDER = Enum.valueOf(RaycastContext.ShapeType.class, "COLLIDER");
	private static final RaycastContext.FluidHandling NONE = Enum.valueOf(RaycastContext.FluidHandling.class, "NONE");

	private static KeyBinding freecamKey;
	private static KeyBinding plantsKey;
	private static KeyBinding shieldKey;
	private static KeyBinding chunksKey;

	/** Dauer-Neuladen der Chunks. Steht nicht in der Datei, nach einem Neustart ist es immer aus. */
	private static final String CHUNKS_PAUSE = "chunks.pause";
	private static final int PAUSE = 10;
	private static boolean chunks;
	private static int chunksWait;

	/** Nach einem Fehler bleibt der Teil bis zum Neustart aus, das Spiel läuft weiter. */
	private static final Set<String> BROKEN = new HashSet<>();

	private static ClientPlayerEntity body;
	private static Vec3d pos;
	private static Vec3d motion;
	private static float yaw;
	private static float pitch;
	private static long last;
	private static boolean culling;

	@Override
	public void onInitializeClient() {
		freecamKey = GedxnkenStyles.extraKey("freecam", 74); // J
		plantsKey = GedxnkenStyles.extraKey("plants", -1);
		shieldKey = GedxnkenStyles.extraKey("shield", -1);
		chunksKey = GedxnkenStyles.extraKey("chunksLoop", -1);
		MenuEntry.EXTRAS.add(Survival::menu);
		ClientTickEvents.END_CLIENT_TICK.register(client -> guard("Survival", null, () -> {
			tick(client);
			return null;
		}));
	}

	static void menu(List<MenuEntry> list) {
		list.add(new MenuEntry(MenuEntry.SECRET, "Freecam", "Kamera fliegt frei, du bleibst stehen. Nur in deiner Welt oder mit OP", "freecam kamera fliegen spectator trollen survival",
				new MenuEntry.Toggle(Survival::flying, Survival::fly), List.of(MenuEntry.tune(SPEED, "Tempo", "Wie schnell die Kamera fliegt, mit Sprinten dreifach", 20, 400))));
		list.add(new MenuEntry(MenuEntry.SECRET, "Durch Pflanzen schlagen", "Gras, Blumen und Spinnweben halten nichts auf. Nur in deiner Welt oder mit OP",
				"gras blume web spinnennetz cobweb hit treffen trollen survival", new MenuEntry.Toggle(Survival::plants, Survival::plants)));
		list.add(new MenuEntry(MenuEntry.SECRET, "Auto-Schildbruch", "Blockt jemand im Fadenkreuz, schlägt es einmal mit der Axt. Nur in deiner Welt oder mit OP",
				"shield break schild axt axe auto stun trollen survival", new MenuEntry.Toggle(() -> ShieldBreak.on(ShieldBreak.ON), on -> ShieldBreak.set(ShieldBreak.ON, on)),
				List.of(MenuEntry.option("Zurück wechseln", "Danach wieder das Item von vorher in der Hand", () -> ShieldBreak.on(ShieldBreak.BACK), on -> ShieldBreak.set(ShieldBreak.BACK, on)))));
		list.add(new MenuEntry(MenuEntry.SECRET, "Chunks dauernd neu laden", "Drückt F3 + A immer wieder für dich. Nur in deiner Welt oder mit OP", "f3 a chunks reload spam dauer toggle",
				new MenuEntry.Toggle(() -> chunks, Survival::chunks), List.of(MenuEntry.slider("Pause", "Zeit zwischen zwei Mal Neuladen, kurz flackert stark", () -> pause() * 50,
						v -> StyleConfig.get().tune.put(CHUNKS_PAUSE, v / 50), 50, 2000, 50, " ms", PAUSE * 50))));
		list.add(new MenuEntry(MenuEntry.SECRET, "Chunks dauernd an/aus", "Einmal drücken startet, noch einmal stoppt", "f3 a chunks taste keybind", new MenuEntry.Key(chunksKey)));
		list.add(new MenuEntry(MenuEntry.SECRET, "Auto-Schildbruch an/aus", "Schaltet den Schildbruch um", "shield axt taste keybind", new MenuEntry.Key(shieldKey)));
		list.add(new MenuEntry(MenuEntry.SECRET, "Freecam an/aus", "Startet und beendet die freie Kamera", "freecam taste keybind", new MenuEntry.Key(freecamKey)));
		list.add(new MenuEntry(MenuEntry.SECRET, "Durch Pflanzen an/aus", "Schlagen durch Gras und Netze umschalten", "gras web taste keybind", new MenuEntry.Key(plantsKey)));
	}

	private static <T> T guard(String part, T fallback, Supplier<T> run) {
		if (BROKEN.contains(part)) {
			return fallback;
		}

		try {
			return run.get();
		} catch (RuntimeException | LinkageError e) {
			BROKEN.add(part);
			GedxnkenStyles.LOGGER.warn("Abgeschaltet: " + part, e);

			if (body != null) {
				body = null;
				MinecraftClient.getInstance().chunkCullingEnabled = culling;
			}

			say(part + ": Fehler, abgeschaltet");
			return fallback;
		}
	}

	private static int pause() {
		return Math.max(1, StyleConfig.get().tune.getOrDefault(CHUNKS_PAUSE, PAUSE));
	}

	static void chunks(boolean on) {
		if (on && !allowed()) {
			say("Geht nur in deiner Welt oder mit OP");
			return;
		}

		chunks = on;
		chunksWait = 0;
		say(on ? "Chunks laden dauernd neu" : "Chunks laden wieder normal");
	}

	private static void reloadChunks(MinecraftClient client) {
		if (!chunks) {
			return;
		} else if (!allowed()) {
			chunks = false;
		} else if (--chunksWait <= 0) {
			chunksWait = pause();
			client.worldRenderer.reload();
		}
	}

	static boolean allowed() {
		MinecraftClient client = MinecraftClient.getInstance();
		return client.player != null && client.world != null
				&& (client.isIntegratedServerRunning() || client.player.getPermissions().hasPermission(DefaultPermissions.GAMEMASTERS));
	}

	public static boolean flying() {
		return body != null;
	}

	private static boolean plants() {
		return StyleConfig.get().tune.getOrDefault(PLANTS, 1) != 0;
	}

	private static void plants(boolean on) {
		StyleConfig.get().tune.put(PLANTS, on ? 1 : 0);
	}

	static void say(String text) {
		ClientPlayerEntity player = MinecraftClient.getInstance().player;

		if (player != null) {
			player.sendMessage(Text.literal(Lang.t(text)), true);
		}
	}

	static void fly(boolean on) {
		MinecraftClient client = MinecraftClient.getInstance();

		if (on == flying()) {
			return;
		} else if (!on) {
			body = null;
			client.chunkCullingEnabled = culling;
			return;
		} else if (BROKEN.contains("Freecam") || !allowed()) {
			say("Freecam geht nur in deiner Welt oder mit OP");
			return;
		}

		body = client.player;
		pos = body.getCameraPosVec(1);
		yaw = body.getYaw(1);
		pitch = body.getPitch(1);
		motion = new Vec3d(0, 0, 0);
		last = System.nanoTime();
		culling = client.chunkCullingEnabled;
		// Sonst fehlen Teile der Welt, sobald die Kamera in einem Block steckt.
		client.chunkCullingEnabled = false;
		say("Freecam an");
	}

	static void tick(MinecraftClient client) {
		while (freecamKey.wasPressed()) {
			boolean on = !flying();
			fly(on);

			if (!on) {
				say("Freecam aus");
			}
		}

		while (plantsKey.wasPressed()) {
			plants(!plants());
			say(plants() ? "Durch Pflanzen schlagen an" : "Durch Pflanzen schlagen aus");
		}

		while (shieldKey.wasPressed()) {
			boolean on = !ShieldBreak.on(ShieldBreak.ON);
			ShieldBreak.set(ShieldBreak.ON, on);
			say(on ? "Auto-Schildbruch an" : "Auto-Schildbruch aus");
		}

		while (chunksKey.wasPressed()) {
			chunks(!chunks);
		}

		guard("Chunks dauernd neu laden", null, () -> {
			reloadChunks(client);
			return null;
		});

		guard("Auto-Schildbruch", null, () -> {
			ShieldBreak.tick(client);
			return null;
		});

		// Bei Schaden sofort zurück, damit man nicht unbemerkt stirbt.
		if (flying() && (client.player != body || !body.isAlive() || body.hurtTime > 0 || !allowed())) {
			fly(false);
			say("Freecam aus");
		}
	}

	/** Die Maus dreht die Kamera statt der Figur. */
	public static boolean turn(Entity entity, double x, double y) {
		if (body == null || entity != body) {
			return false;
		}

		yaw += (float) x * TURN;
		pitch = Math.max(-90, Math.min(90, pitch + (float) y * TURN));
		return true;
	}

	/** Einmal pro Bild: neue Stelle der Kamera. */
	public static Vec3d move() {
		long now = System.nanoTime();
		double seconds = Math.min(0.1, (now - last) / 1e9);
		last = now;
		Vec3d before = pos;
		return guard("Freecam", before, () -> step(seconds));
	}

	static Vec3d step(double seconds) {
		GameOptions options = MinecraftClient.getInstance().options;
		double ahead = axis(options.forwardKey, options.backKey);
		double left = axis(options.leftKey, options.rightKey);
		double up = axis(options.jumpKey, options.sneakKey);
		double length = Math.sqrt(ahead * ahead + left * left + up * up);
		Vec3d wanted = new Vec3d(0, 0, 0);

		if (length > 0) {
			double speed = BLOCKS_PER_SECOND * StyleConfig.get().tune(SPEED) * (options.sprintKey.isPressed() ? FAST : 1) / length;
			double sin = Math.sin(Math.toRadians(yaw));
			double cos = Math.cos(Math.toRadians(yaw));
			wanted = new Vec3d((left * cos - ahead * sin) * speed, up * speed, (ahead * cos + left * sin) * speed);
		}

		double part = 1 - Math.exp(-seconds * SMOOTH);
		motion = motion.multiply(1 - part).add(wanted.multiply(part));
		pos = pos.add(motion.multiply(seconds));
		return pos;
	}

	private static double axis(KeyBinding plus, KeyBinding minus) {
		return (plus.isPressed() ? 1 : 0) - (minus.isPressed() ? 1 : 0);
	}

	public static float yaw() {
		return yaw;
	}

	public static float pitch() {
		return pitch;
	}

	/** Steht vor dem Wesen nur etwas, durch das man laufen kann, zählt das Wesen dahinter. */
	public static HitResult target(HitResult found, Entity camera, float tick) {
		return guard("Durch Pflanzen schlagen", found, () -> behind(found, camera, tick));
	}

	private static HitResult behind(HitResult found, Entity camera, float tick) {
		MinecraftClient client = MinecraftClient.getInstance();

		if (!StyleConfig.get().enabled || !plants() || !(found instanceof BlockHitResult block) || block.getType() != BLOCK || !allowed()) {
			return found;
		}

		BlockPos at = block.getBlockPos();

		if (!client.world.getBlockState(at).getCollisionShape(client.world, at).isEmpty()) {
			return found;
		}

		double reach = client.player.getEntityInteractionRange();
		Vec3d eye = camera.getCameraPosVec(tick);
		Vec3d way = camera.getRotationVec(tick).multiply(reach);
		// Echte Wände halten weiter auf: Dieser Strahl bleibt an allem mit Kollision hängen.
		HitResult wall = client.world.raycast(new RaycastContext(eye, eye.add(way), COLLIDER, NONE, camera));
		double free = wall.getType() == MISS ? reach : Math.min(reach, wall.getPos().distanceTo(eye));
		EntityHitResult entity = ProjectileUtil.raycast(camera, eye, eye.add(way), camera.getBoundingBox().stretch(way).expand(1), EntityPredicates.CAN_HIT, free * free);
		return entity == null ? found : entity;
	}
}
