package de.gedxnken.styles;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Flügel auf dem eigenen Rücken und besondere anstelle der Elytra, zu sehen mit F5. */
public final class Wings {
	static final String PLAIN = "wings";
	static final String SPECIAL = "elytraWings";
	/** Farbe der Spitzen; die erste lässt sie passend zum Flügel. */
	static final String[] TIPS = {"Passend", "Cyan", "Pink", "Violett", "Grün", "Rot", "Gold", "Weiß", "Schwarz", "Regenbogen"};
	private static final EquipmentSlot CHEST = Enum.valueOf(EquipmentSlot.class, "CHEST");

	private static final long BUILD_MS = 16;

	private static WingBuilder built;
	private static WingModels.Model builtModel;
	private static long lastFrame;
	private static double open = 0.8;
	private static double power;
	private static double phase;

	private Wings() {
	}

	/** Flügel haben ihre eigenen Originalfarben statt der Menüfarbe. */
	static boolean owns(String module) {
		return PLAIN.equals(module) || SPECIAL.equals(module) || Morphs.MODULE.equals(module) || Hitboxes.group(module) != null || ElytraFirst.MODULE.equals(module);
	}

	/** Originalfarbe des gewählten Flügels oder der gewählten Figur. */
	static int natural(String module) {
		if (ElytraFirst.MODULE.equals(module)) {
			return ElytraFirst.COLOR;
		}

		if (Hitboxes.group(module) != null) {
			return Hitboxes.group(module).color();
		}

		return Morphs.MODULE.equals(module) ? Morphs.FIGURES.get(StyleConfig.get().morphModel).color() : selected(module).color();
	}

	static WingModels.Model selected(String module) {
		StyleConfig config = StyleConfig.get();
		return PLAIN.equals(module) ? WingModels.WINGS.get(config.wingModel) : WingModels.ELYTRA.get(config.elytraModel);
	}

	private static boolean wearsElytra(PlayerEntity player) {
		return Registries.ITEM.getId(player.getEquippedStack(CHEST).getItem()).toString().equals("minecraft:elytra");
	}

	/** Ob die normale Elytra an diesem Wesen wegbleibt. */
	public static boolean replacesElytra(int entityId) {
		StyleConfig config = StyleConfig.get();
		PlayerEntity player = MinecraftClient.getInstance().player;
		return config.enabled && config.elytraWings && player != null && player.getId() == entityId;
	}

	static void render(Vec3d camera) {
		MinecraftClient client = MinecraftClient.getInstance();
		PlayerEntity player = client.player;
		StyleConfig config = StyleConfig.get();

		if (player == null || !config.wings && !config.elytraWings || client.options.getPerspective().isFirstPerson()
				|| player.isInvisible() || player.isSleeping() || player.isSpectator()) {
			return;
		}

		boolean elytra = wearsElytra(player);

		// Zur normalen Elytra passen keine zweiten Flügel.
		if (elytra ? !config.elytraWings : !config.wings) {
			return;
		}

		float tick = client.getRenderTickCounter().getTickProgress(false);
		String module = elytra ? SPECIAL : PLAIN;
		WingModels.Model model = selected(module);
		boolean gliding = player.isGliding();
		BlockPos block = client.gameRenderer.getCamera().getBlockPos();
		double brightness = 0.40 + 0.60 * Math.min(15, client.world.getLightLevel(block)) / 15;
		Matrix4f back = back(player, camera, tick, gliding);
		long now = System.currentTimeMillis();

		// Die Form entsteht höchstens 60-mal pro Sekunde neu, dazwischen folgt sie nur dem Körper. Das schont die FPS.
		if (built == null || builtModel != model || now - lastFrame >= BUILD_MS) {
			built = build(new Matrix4f(), brightness, pose(player, model, module, gliding, now), model, module);
			builtModel = model;
		}

		WingBuilder wings = built;
		// Alles ist relativ zur Kamera, sie steht also im Ursprung.
		Vector3f eye = new Matrix4f(back).invert().transformPosition(new Vector3f());
		Draw.paintTextured(Draw.WING, mesh -> wings.playSolid(placed(mesh, back), eye));
		Draw.paintTextured(Draw.WING_GLOW, mesh -> wings.playGlow(placed(mesh, back), eye));
	}

	private static Mesh placed(Mesh out, Matrix4f matrix) {
		Vector3f point = new Vector3f();
		return new Mesh() {
			@Override
			public void add(float x, float y, float z, int argb) {
				add(x, y, z, argb, 0, 0);
			}

			@Override
			public void add(float x, float y, float z, int argb, float u, float v) {
				matrix.transformPosition(point.set(x, y, z));
				out.add(point.x, point.y, point.z, argb, u, v);
			}
		};
	}

	/** Haltung nach dem, was der Spieler gerade macht, mit weichen Übergängen. */
	private static WingBuilder.Pose pose(PlayerEntity player, WingModels.Model model, String module, boolean gliding,
			long now) {
		double seconds = Math.max(0, Math.min(0.1, (now - lastFrame) / 1000.0));
		lastFrame = now;
		Vec3d velocity = player.getVelocity();
		double goal = 0.72;
		double effort = 0.34;
		double rate = 1.7;

		if (gliding) {
			// Bei hohem Tempo nach hinten gelegt wie ein Falke, beim Steigen wird geschlagen.
			goal = 1.12 - Math.min(0.42, Math.max(0, Math.sqrt(velocity.x * velocity.x + velocity.y * velocity.y + velocity.z * velocity.z) - 1) * 0.28);
			effort = velocity.y > 0.1 ? 0.75 : 0.10;
			rate = velocity.y > 0.1 ? 6 : 1.5;
		} else if (!player.isOnGround() && !player.isTouchingWater()) {
			goal = 1;
			effort = 0.9;
			rate = 9;
		} else if (player.isInSneakingPose() || player.isInSwimmingPose()) {
			goal = 0.18;
			effort = 0.12;
		} else if (Math.hypot(velocity.x, velocity.z) > 0.12) {
			goal = 0.50;
			effort = 0.30;
			rate = 3;
		}

		double soft = 1 - Math.exp(-seconds * 7);
		open += (goal - open) * soft;
		power += (effort - power) * soft;
		phase += seconds * rate * model.beat() * StyleConfig.get().tune(module + ".speed");
		double swing = power * model.swing() * StyleConfig.get().tune(module + ".flap");
		return new WingBuilder.Pose(open * StyleConfig.get().tune(module + ".spread"), Math.sin(phase) * swing,
				Math.sin(phase - 1.1) * swing, gliding, now % 1_000_000 / 1000.0);
	}

	/** Mitte zwischen den Schulterblättern, dreht sich mit dem Körper wie das Spielermodell. */
	private static Matrix4f back(PlayerEntity player, Vec3d camera, float tick, boolean gliding) {
		Vec3d pos = player.getLerpedPos(tick);
		Matrix4f matrix = new Matrix4f().translate((float) (pos.x - camera.x), (float) (pos.y - camera.y), (float) (pos.z - camera.z))
				.mul(body(player, tick));

		if (!gliding && player.getLeaningPitch(tick) <= 0 && player.isInSneakingPose()) {
			return matrix.translate(0, 0.98f, 0.18f).rotateX(-0.5f).translate(0, 0.16f, 0.135f);
		}

		return matrix.translate(0, 1.18f, 0.135f);
	}

	/** Drehung des ganzen Körpers beim Stehen, Schwimmen und Gleiten, Ursprung an den Füßen. */
	static Matrix4f body(PlayerEntity player, float tick) {
		float turn = player.bodyYaw - player.lastBodyYaw;
		turn -= 360 * Math.round(turn / 360);
		Matrix4f matrix = new Matrix4f();
		matrix.rotateY((float) Math.toRadians(180 - player.lastBodyYaw - turn * tick));

		if (player.isGliding()) {
			float ticks = player.getGlidingTicks() + tick;
			float progress = Math.min(1, ticks * ticks / 100);
			matrix.rotateX((float) Math.toRadians(progress * (-90 - player.getPitch(tick))));
			Vec3d look = player.getRotationVec(tick);
			Vec3d velocity = player.getVelocity();
			double flat = Math.hypot(velocity.x, velocity.z) * Math.hypot(look.x, look.z);

			if (flat > 1e-5) {
				// In Kurven legt sich der Körper auf die Seite.
				double cos = (velocity.x * look.x + velocity.z * look.z) / flat;
				double side = velocity.x * look.z - velocity.z * look.x;
				matrix.rotateY((float) (Math.signum(side) * Math.acos(Math.min(1, Math.abs(cos)))));
			}

			return matrix;
		}

		float leaning = player.getLeaningPitch(tick);

		if (leaning > 0) {
			float down = player.isTouchingWater() ? -90 - player.getPitch(tick) : -90;
			matrix.rotateX((float) Math.toRadians(leaning * down));

			if (player.isInSwimmingPose()) {
				matrix.translate(0, -1, 0.3f);
			}
		}

		return matrix;
	}

	static WingBuilder build(Matrix4f back, double brightness, WingBuilder.Pose pose, WingModels.Model model, String module) {
		StyleConfig config = StyleConfig.get();
		int tips = module.equals(PLAIN) ? config.wingTips : config.elytraTips;
		WingBuilder wings = new WingBuilder(new Matrix4f(back).scale((float) config.tune(module + ".size")), brightness, pose);
		wings.aura = config.tune(module + ".aura");
		wings.dust = config.tune(module + ".dust");
		// Wird pro Ecke gefragt, darum nur beim Regenbogen jedes Mal neu gerechnet.
		boolean rainbow = config.rainbow(module);
		int color = 0xFF000000 | (config.hasOwn(module) ? config.rgb(module, 0) : model.color());
		model.build().run(wings, new WingModels.Ink() {
			@Override
			public int main(double phase) {
				return rainbow ? 0xFF000000 | config.rgb(module, phase) : color;
			}

			@Override
			public int tip(double phase, int fallback) {
				return switch (tips) {
					case 0 -> fallback;
					case 8 -> 0xFF17181E;
					case 9 -> 0xFF000000 | StyleConfig.hsv((phase + pose.time() / 6) % 1);
					default -> 0xFF000000 | StyleConfig.COLORS[tips - 1];
				};
			}
		});
		int glow = color;
		wings.halo(0.50, 0.22, 1.25, glow, 0.17);
		return wings;
	}
}
