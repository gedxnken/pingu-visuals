package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.Vec3d;

/**
 * Hilft, die ausgewählten Items vom Boden zu bekommen, zuerst die Elytra. Was aufgehoben wird, entscheidet der Server;
 * hier gibt es die Markierung, den Hinweis auf ein volles Inventar und eine Taste, die einen Platz frei macht.
 */
public final class ElytraFirst {
	static final String MODULE = "hud/elytra";
	/** Davor hängt bei einzelnen Items deren Kennung. */
	static final String ITEM = "wanted/";
	static final String ELYTRA = "minecraft:elytra";
	static final int COLOR = 0xFFC23D;
	private static final double RANGE = 48;
	private static final int MOST = 24;
	private static final int SLOTS = 36;
	private static final int HOTBAR = 9;

	/** Schalter im Menü für Items, die man oft sucht. */
	record Kind(String name, String description, List<String> ids) {
		boolean on() {
			return StyleConfig.get().wantedItems.containsAll(ids);
		}

		void set(boolean on) {
			if (on) {
				StyleConfig.get().wantedItems.addAll(ids);
			} else {
				ids.forEach(StyleConfig.get().wantedItems::remove);
			}
		}
	}

	static final List<Kind> KINDS = List.of(
			new Kind("Elytra", "Hat immer Vorrang vor allem anderen", List.of(ELYTRA)),
			new Kind("End-Crystals", "Crystals am Boden markieren", List.of("minecraft:end_crystal")),
			new Kind("Totems", "Totems am Boden markieren", List.of("minecraft:totem_of_undying")),
			new Kind("Goldäpfel", "Normale und verzauberte", ids("golden_apple enchanted_golden_apple")),
			new Kind("Netherite", "Rüstung, Werkzeug, Barren und Schrott", ids("netherite_helmet netherite_chestplate netherite_leggings netherite_boots netherite_sword "
					+ "netherite_axe netherite_pickaxe netherite_shovel netherite_hoe netherite_ingot netherite_scrap netherite_block ancient_debris")),
			new Kind("Shulker", "Shulker-Kisten in allen Farben", shulkers()));

	/** Abweichungen eines einzelnen Items; null heißt wie alle anderen. */
	static final class Look {
		Integer height;
		Integer width;
		Boolean beam;

		boolean empty() {
			return height == null && width == null && beam == null;
		}
	}

	private static List<ItemEntity> marked = List.of();
	private static ItemEntity target;
	private static double distance;

	private ElytraFirst() {
	}

	private static List<String> ids(String names) {
		return Arrays.stream(names.split(" ")).map(name -> "minecraft:" + name).toList();
	}

	private static List<String> shulkers() {
		List<String> all = new ArrayList<>(List.of("minecraft:shulker_box"));

		for (String color : "white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black".split(" ")) {
			all.add("minecraft:" + color + "_shulker_box");
		}

		return all;
	}

	static void clear() {
		marked = List.of();
		target = null;
	}

	/** Farbe des Items, auf das der Pfeil zeigt. */
	static int color() {
		return target == null ? StyleConfig.get().rgb(MODULE, 0) : color(id(target));
	}

	static int color(String id) {
		return StyleConfig.get().rgb(ITEM + id, 0);
	}

	private static String id(ItemEntity item) {
		return DropLock.id(item.getStack());
	}

	private static Look look(String id) {
		return StyleConfig.get().wantedLooks.get(id);
	}

	static boolean hasOwnLook(String id) {
		return look(id) != null || StyleConfig.get().hasOwn(ITEM + id);
	}

	static boolean beam(String id) {
		return look(id) == null || look(id).beam == null ? StyleConfig.get().wantedBeam : look(id).beam;
	}

	static int height(String id) {
		return look(id) == null || look(id).height == null ? StyleConfig.get().wantedHeight : look(id).height;
	}

	static int width(String id) {
		return look(id) == null || look(id).width == null ? StyleConfig.get().wantedWidth : look(id).width;
	}

	/** Was wieder dem allgemeinen Wert entspricht, verschwindet aus der Datei. */
	static void change(String id, Consumer<Look> change) {
		StyleConfig config = StyleConfig.get();
		Look look = config.wantedLooks.computeIfAbsent(id, key -> new Look());
		change.accept(look);
		look.height = look.height != null && look.height == config.wantedHeight ? null : look.height;
		look.width = look.width != null && look.width == config.wantedWidth ? null : look.width;
		look.beam = look.beam != null && look.beam == config.wantedBeam ? null : look.beam;

		if (look.empty()) {
			config.wantedLooks.remove(id);
		}
	}

	static void tick(MinecraftClient client) {
		clear();
		StyleConfig config = StyleConfig.get();

		if (!config.enabled || !config.elytraFirst || config.wantedItems.isEmpty()) {
			return;
		}

		Vec3d here = client.player.getLerpedPos(1);
		List<ItemEntity> found = new ArrayList<>();

		for (Entity entity : client.world.getEntities()) {
			if (entity instanceof ItemEntity item && !item.getStack().isEmpty() && config.wantedItems.contains(DropLock.id(item.getStack()))
					&& item.getLerpedPos(1).distanceTo(here) < RANGE) {
				found.add(item);
			}
		}

		// Elytras zuerst, danach das nächste.
		found.sort(Comparator.comparing((ItemEntity item) -> !DropLock.id(item.getStack()).equals(ELYTRA)).thenComparing(item -> item.getLerpedPos(1).distanceTo(here)));
		marked = found.size() > MOST ? List.copyOf(found.subList(0, MOST)) : found;

		if (!marked.isEmpty()) {
			target = marked.get(0);
			distance = target.getLerpedPos(1).distanceTo(here);
		}
	}

	/** Ob das Item den farbigen Rand bekommt. */
	public static boolean marks(Entity entity) {
		return entity instanceof ItemEntity && StyleConfig.get().wantedOutline && marked.contains(entity);
	}

	public static int outlineColor(Entity entity) {
		return entity instanceof ItemEntity item ? color(id(item)) : color();
	}

	static boolean found() {
		return target != null;
	}

	static String name() {
		return target == null ? "" : target.getStack().getName().getString();
	}

	static double distance() {
		return distance;
	}

	/** Ein freier Platz oder ein angefangener Stapel, auf den das Item noch passt. */
	static boolean fits(PlayerInventory inventory) {
		if (hasSpace(inventory)) {
			return true;
		} else if (target == null) {
			return false;
		}

		String id = DropLock.id(target.getStack());

		for (int i = 0; i < SLOTS; i++) {
			ItemStack stack = inventory.getStack(i);

			if (DropLock.id(stack).equals(id) && stack.getCount() < stack.getMaxCount()) {
				return true;
			}
		}

		return false;
	}

	/** Richtung zum Item, 0 ist geradeaus, positiv rechts. */
	static double angle(PlayerEntity player) {
		if (target == null) {
			return 0;
		}

		Vec3d to = target.getLerpedPos(1);
		Vec3d from = player.getLerpedPos(1);
		Vec3d look = player.getRotationVec(1);
		double angle = Math.atan2(to.z - from.z, to.x - from.x) - Math.atan2(look.z, look.x);
		return Math.atan2(Math.sin(angle), Math.cos(angle));
	}

	static boolean hasSpace(PlayerInventory inventory) {
		for (int i = 0; i < SLOTS; i++) {
			if (inventory.getStack(i).isEmpty()) {
				return true;
			}
		}

		return false;
	}

	/**
	 * Der Platz, auf den man am ehesten verzichten kann: vom häufigsten Item im Inventar, nie aus der Hotbar, nichts mit
	 * Haltbarkeit, nichts Gesperrtes und nichts, was man gerade sucht. -1, wenn es so etwas nicht gibt.
	 */
	static int spare(PlayerInventory inventory) {
		Map<String, Integer> counts = new HashMap<>();

		for (int i = 0; i < SLOTS; i++) {
			if (!inventory.getStack(i).isEmpty()) {
				counts.merge(DropLock.id(inventory.getStack(i)), 1, Integer::sum);
			}
		}

		int best = -1;
		int most = 1;

		for (int i = HOTBAR; i < SLOTS; i++) {
			ItemStack stack = inventory.getStack(i);

			if (stack.isEmpty() || stack.isDamageable() || DropLock.isLocked(stack) || holdsItems(DropLock.id(stack))
					|| StyleConfig.get().wantedItems.contains(DropLock.id(stack))) {
				continue;
			}

			// Von einer Sorte, die es nur einmal gibt, bleibt das letzte Stück da.
			int count = counts.get(DropLock.id(stack));

			if (count > most) {
				most = count;
				best = i;
			}
		}

		return best;
	}

	/** Wirft auf Tastendruck genau einen Stapel weg, damit die Elytra Platz hat. */
	/** Shulker und Bündel nie: Da kann etwas drin sein. */
	private static boolean holdsItems(String id) {
		return id.endsWith("shulker_box") || id.endsWith("bundle");
	}

	static void makeSpace(MinecraftClient client) {
		PlayerInventory inventory = client.player.getInventory();

		if (client.currentScreen != null) {
			return;
		} else if (hasSpace(inventory)) {
			GedxnkenStyles.message("Du hast schon einen Platz frei.");
			return;
		}

		int slot = spare(inventory);

		if (slot < 0) {
			GedxnkenStyles.message("Nichts doppelt, was weg kann.");
			return;
		}

		String name = inventory.getStack(slot).getName().getString();
		client.interactionManager.clickSlot(client.player.currentScreenHandler.syncId, slot, 1, Enum.valueOf(SlotActionType.class, "THROW"), client.player);
		GedxnkenStyles.message(Lang.t("Platz gemacht:") + " " + name);
	}

	static void render(Vec3d camera) {
		StyleConfig config = StyleConfig.get();

		if (marked.isEmpty() || !config.elytraFirst) {
			return;
		}

		float tick = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);
		double pulse = 0.8 + 0.2 * Math.sin(System.currentTimeMillis() % 100_000 / 260.0);

		if (marked.stream().anyMatch(item -> beam(id(item)))) {
			// Schwächer auch durch Blöcke zu sehen.
			Draw.paint(Draw.SKY_GLOW, mesh -> beams(mesh, camera, tick, 0.35 * pulse));
			Draw.paint(Draw.GLOW, mesh -> beams(mesh, camera, tick, 0.65 * pulse));
		}

		if (config.wantedRing) {
			Draw.paint(Draw.GLOW, mesh -> {
				for (ItemEntity item : marked) {
					Vec3d at = item.getLerpedPos(tick);
					StyleConfig.with(ITEM + id(item), () -> StyleEffects.flatRing(mesh, at.x - camera.x, at.y - camera.y + 0.05, at.z - camera.z, 0.45 + 0.06 * pulse, 0.02, 0.18, pulse));
				}
			});
		}
	}

	private static void beams(Mesh mesh, Vec3d camera, float tick, double alpha) {
		for (ItemEntity item : marked) {
			String id = id(item);

			if (beam(id)) {
				Vec3d at = item.getLerpedPos(tick);
				beam(mesh, at.x - camera.x, at.y - camera.y + 0.1, at.z - camera.z, height(id), width(id) / 100.0, alpha, color(id));
			}
		}
	}

	/** Schmale Säule mit hellem Kern und weichem Rand, die nach oben ausläuft. */
	static void beam(Mesh mesh, double x, double y, double z, double height, double width, double alpha, int rgb) {
		double length = Math.max(0.01, Math.hypot(x, z));
		double sideX = -z / length * width;
		double sideZ = x / length * width;
		double[][] bands = {{-0.13, -0.025, 0, 0.55}, {-0.025, 0.025, 1, 1}, {0.025, 0.13, 0.55, 0}};

		for (double[] band : bands) {
			int color = band[2] == 1 ? StyleEffects.white(rgb) : rgb;
			StyleEffects.vertex(mesh, x + sideX * band[0], y, z + sideZ * band[0], alpha * band[2], color);
			StyleEffects.vertex(mesh, x + sideX * band[1], y, z + sideZ * band[1], alpha * band[3], color);
			StyleEffects.vertex(mesh, x + sideX * band[1], y + height, z + sideZ * band[1], 0, color);
			StyleEffects.vertex(mesh, x + sideX * band[0], y + height, z + sideZ * band[0], 0, color);
		}
	}
}
