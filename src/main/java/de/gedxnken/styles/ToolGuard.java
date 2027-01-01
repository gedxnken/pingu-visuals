package de.gedxnken.styles;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;

/** Fast kaputtes Werkzeug schlägt und baut nicht mehr, damit es nicht zerbricht. */
public final class ToolGuard {
	private static final long WARN_MS = 1500;

	private static long warned;

	private ToolGuard() {
	}

	/** Ob das Item in der Hand geschont werden muss. */
	public static boolean blocks() {
		StyleConfig config = StyleConfig.get();
		ClientPlayerEntity player = MinecraftClient.getInstance().player;

		if (!config.enabled || !config.toolGuard || player == null) {
			return false;
		}

		ItemStack stack = player.getMainHandStack();

		if (stack.isEmpty() || !stack.isDamageable() || !protects(DropLock.id(stack), config.toolGuardWeapons)
				|| !low(stack.getDamage(), stack.getMaxDamage(), config.toolGuardLimit)) {
			return false;
		}

		long now = System.currentTimeMillis();

		if (now - warned > WARN_MS) {
			warned = now;
			int left = stack.getMaxDamage() - stack.getDamage();
			GedxnkenStyles.message(Lang.t("Toolguard: nur noch") + " " + left + " " + Lang.t("Haltbarkeit, Schlagen gesperrt"));
		}

		return true;
	}

	static boolean low(int damage, int max, int percent) {
		return max > 0 && (max - damage) * 100L <= (long) max * percent;
	}

	static boolean protects(String id, boolean weapons) {
		boolean weapon = id.endsWith("_sword") || id.endsWith("_spear") || id.endsWith(":mace") || id.endsWith(":trident");
		return weapons || !weapon;
	}
}
