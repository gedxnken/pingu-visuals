package de.gedxnken.styles;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Modelle auf dem Rücken. Im Modellraum zeigt +y nach oben und +z vom Rücken weg; der Ursprung liegt
 * zwischen den Schulterblättern auf der Rückenfläche.
 */
final class Backbling {
	static final String[] NAMES = {"Katanas", "Rucksack", "Boombox"};

	private static final int BLACK = 0x24262B;
	private static final int STEEL = 0xB9BEC6;
	private static final int BRASS = 0xC79A4B;

	private Backbling() {
	}

	static void render(Vec3d camera) {
		MinecraftClient client = MinecraftClient.getInstance();
		PlayerEntity player = client.player;

		if (player == null || !StyleConfig.get().backbling || client.options.getPerspective().isFirstPerson()
				|| player.isInvisible() || player.isGliding() || player.isSleeping()) {
			return;
		}

		float tick = client.getRenderTickCounter().getTickProgress(false);
		Vec3d pos = player.getLerpedPos(tick);
		float turn = player.bodyYaw - player.lastBodyYaw;
		turn -= 360 * Math.round(turn / 360);
		float yaw = player.lastBodyYaw + turn * tick;
		BlockPos block = client.gameRenderer.getCamera().getBlockPos();
		double brightness = 0.35 + 0.65 * Math.min(15, client.world.getLightLevel(block)) / 15;

		Matrix4f matrix = new Matrix4f().translate((float) (pos.x - camera.x), (float) (pos.y - camera.y),
				(float) (pos.z - camera.z));
		matrix.rotateY((float) Math.toRadians(180 - yaw));

		float leaning = player.getLeaningPitch(tick);

		if (leaning > 0) {
			// Beim Schwimmen und Kriechen liegt der Körper, wie beim Spielermodell.
			float down = player.isTouchingWater() ? -90 - player.getPitch(tick) : -90;
			matrix.rotateX((float) Math.toRadians(leaning * down));

			if (player.isInSwimmingPose()) {
				matrix.translate(0, -1, 0.3f);
			}

			matrix.translate(0, 1.18f, 0.135f);
		} else if (player.isInSneakingPose()) {
			// Beim Schleichen kippt der Oberkörper nach vorn.
			matrix.translate(0, 0.98f, 0.18f).rotateX(-0.5f).translate(0, 0.16f, 0.135f);
		} else {
			matrix.translate(0, 1.18f, 0.135f);
		}

		Draw.paint(Draw.SOLID, buffer -> mesh(buffer, matrix, StyleConfig.get().backblingModel, brightness,
				StyleConfig.get().rgb("backbling", 0), System.currentTimeMillis() % 1_000_000 / 1000.0));
	}

	static void mesh(Mesh out, Matrix4f place, int model, double brightness, int accent, double time) {
		// Vergrößert sich vom Rücken aus, damit nichts im Körper steckt.
		Matrix4f base = new Matrix4f(place).scale((float) StyleConfig.get().tune("backbling.size"));
		switch (model) {
			case 1 -> backpack(new ModelPart(out, base, new Matrix4f(), brightness), accent);
			case 2 -> boombox(new ModelPart(out, base, new Matrix4f().rotateZ(-0.12f), brightness), accent, time);
			default -> {
				katana(out, base, new Matrix4f().translate(0, -0.12f, 0.05f).rotateZ(0.62f), brightness, accent);
				katana(out, base, new Matrix4f().translate(0, -0.12f, 0.10f).rotateZ(-0.62f), brightness, accent);
			}
		}
	}

	/** Schwert in der Scheide, Griff nach oben. */
	private static void katana(Mesh out, Matrix4f base, Matrix4f local, double brightness, int accent) {
		// Leichte Biegung: jedes Stück der Scheide ist etwas weiter gedreht.
		Matrix4f piece = new Matrix4f(local).translate(0, 0.26f, 0);
		ModelPart part = new ModelPart(out, base, piece, brightness);
		part.box(-0.050f, 0.000f, -0.034f, 0.050f, 0.022f, 0.034f, BRASS);
		part.box(-0.036f, 0.022f, -0.022f, 0.036f, 0.045f, 0.022f, BRASS);

		for (int i = 0; i < 7; i++) {
			// Griffwicklung: helle Rauten auf dunklem Band.
			float y = 0.045f + i * 0.036f;
			part.box(-0.023f, y, -0.018f, 0.023f, y + 0.036f, 0.018f, i % 2 == 0 ? BLACK : 0x33363D);
			part.box(-0.008f, y + 0.010f, -0.0195f, 0.008f, y + 0.026f, 0.0195f, 0xE9E4D6);
		}

		part.box(-0.026f, 0.297f, -0.021f, 0.026f, 0.318f, 0.021f, BRASS);

		for (int i = 0; i < 6; i++) {
			ModelPart sheath = new ModelPart(out, base, piece, brightness);
			float width = 0.027f - i * 0.0012f;
			sheath.box(-width, -0.140f, -0.017f, width, 0.001f, 0.017f, BLACK);

			if (i == 0) {
				sheath.box(-0.030f, -0.030f, -0.020f, 0.030f, -0.001f, 0.020f, 0x3A3D44);
			} else if (i == 1) {
				// Gewickeltes Band in der gewählten Farbe.
				sheath.box(-0.030f, -0.090f, -0.020f, 0.030f, -0.072f, 0.020f, accent);
				sheath.box(-0.030f, -0.064f, -0.020f, 0.030f, -0.046f, 0.020f, accent);
			} else if (i == 5) {
				sheath.box(-0.025f, -0.144f, -0.020f, 0.025f, -0.112f, 0.020f, BRASS);
			}

			piece = new Matrix4f(piece).translate(0, -0.138f, 0).rotateZ(0.028f);
		}
	}

	private static void backpack(ModelPart part, int accent) {
		int cloth = 0x4B5340;
		int dark = 0x363C2F;
		int leather = 0x7A5233;
		part.box(-0.200f, -0.420f, 0.000f, 0.200f, 0.060f, 0.170f, cloth);
		// Klappe mit zwei Riemen und Schnallen.
		part.box(-0.210f, -0.090f, -0.002f, 0.210f, 0.080f, 0.185f, dark);

		for (int side = -1; side <= 1; side += 2) {
			float x = side * 0.115f;
			part.box(x - 0.018f, -0.200f, 0.166f, x + 0.018f, 0.084f, 0.192f, leather);
			part.box(x - 0.024f, -0.165f, 0.180f, x + 0.024f, -0.125f, 0.198f, STEEL);
			// Seitentasche.
			float inner = side * 0.200f;
			float outer = side * 0.255f;
			part.box(Math.min(inner, outer), -0.400f, 0.030f, Math.max(inner, outer), -0.180f, 0.140f, dark);
			part.box(Math.min(inner, outer) - 0.003f, -0.200f, 0.027f, Math.max(inner, outer) + 0.003f, -0.165f, 0.143f,
					leather);
		}

		// Vordertasche mit Aufnäher.
		part.box(-0.130f, -0.395f, 0.168f, 0.130f, -0.215f, 0.215f, dark);
		part.box(-0.136f, -0.250f, 0.166f, 0.136f, -0.205f, 0.221f, cloth);
		part.box(-0.035f, -0.350f, 0.214f, 0.035f, -0.280f, 0.219f, accent);
		// Schlafrolle obenauf.
		part.box(-0.235f, 0.085f, 0.025f, 0.235f, 0.185f, 0.145f, 0x8C3B34);
		part.box(-0.235f, 0.100f, 0.010f, 0.235f, 0.170f, 0.160f, 0x8C3B34);
		part.box(-0.240f, 0.115f, 0.050f, 0.240f, 0.155f, 0.120f, 0xC9B79A);
		part.box(-0.133f, 0.078f, 0.004f, -0.097f, 0.191f, 0.166f, leather);
		part.box(0.097f, 0.078f, 0.004f, 0.133f, 0.191f, 0.166f, leather);
	}

	private static void boombox(ModelPart part, int accent, double time) {
		int body = 0x3A3D45;
		int panel = 0xA9ADB5;
		part.box(-0.330f, -0.330f, 0.000f, 0.330f, 0.030f, 0.130f, body);
		part.box(-0.318f, -0.318f, 0.128f, 0.318f, 0.018f, 0.138f, panel);

		// Die Membranen wippen im Takt, solange Spotify läuft.
		SpotifyWatcher.Track track = SpotifyWatcher.current();
		boolean playing = track != null && track.playing();
		float beat = playing ? (float) Math.pow(Math.max(0, Math.sin(time * Math.PI * 4)), 3) * 0.010f : 0;

		for (int side = -1; side <= 1; side += 2) {
			float x = side * 0.205f;
			disc(part, x, -0.175f, 0.105f, 0.138f, 0.146f, STEEL);
			disc(part, x, -0.175f, 0.090f, 0.146f, 0.149f, BLACK);
			disc(part, x, -0.175f, 0.062f, 0.149f, 0.153f + beat, 0x2F3238);
			disc(part, x, -0.175f, 0.026f, 0.153f, 0.162f + beat * 1.6f, accent);
		}

		// Kassettenfach.
		part.box(-0.082f, -0.250f, 0.138f, 0.082f, -0.120f, 0.146f, BLACK);
		part.box(-0.064f, -0.232f, 0.146f, 0.064f, -0.150f, 0.149f, 0xD8D2C2);
		part.box(-0.040f, -0.206f, 0.149f, -0.014f, -0.180f, 0.151f, BLACK);
		part.box(0.014f, -0.206f, 0.149f, 0.040f, -0.180f, 0.151f, BLACK);

		// Tasten, Senderskala und Griff.
		for (int i = 0; i < 6; i++) {
			part.box(-0.082f + i * 0.028f, -0.290f, 0.138f, -0.060f + i * 0.028f, -0.268f, 0.150f,
					i == 0 ? 0xB23A3A : BLACK);
		}

		part.box(-0.200f, -0.045f, 0.138f, 0.200f, -0.010f, 0.142f, BLACK);
		part.glow = playing;
		part.box(-0.190f, -0.031f, 0.142f, 0.190f, -0.024f, 0.143f, accent);
		part.glow = false;
		part.box(-0.260f, 0.030f, 0.050f, -0.232f, 0.110f, 0.080f, STEEL);
		part.box(0.232f, 0.030f, 0.050f, 0.260f, 0.110f, 0.080f, STEEL);
		part.box(-0.260f, 0.095f, 0.045f, 0.260f, 0.125f, 0.085f, BLACK);
	}

	/** Runde Scheibe aus drei Balken, passt zum Klötzchen-Look. */
	private static void disc(ModelPart part, float x, float y, float radius, float back, float front, int color) {
		float small = radius * 0.45f;
		float middle = radius * 0.80f;
		part.box(x - radius, y - small, back, x + radius, y + small, front, color);
		part.box(x - small, y - radius, back, x + small, y + radius, front, color);
		part.box(x - middle, y - middle, back, x + middle, y + middle, front, color);
	}
}
