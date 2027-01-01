package de.gedxnken.styles;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.gedxnken.styles.mixin.TextDisplayAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.scoreboard.number.StyledNumberFormat;
import net.minecraft.util.math.Vec3d;

/** Liest den eigenen Kontostand dort ab, wo der Server ihn ohnehin anzeigt: am Namensschild oder an der Tafel rechts. */
final class Purse {
	private static final long REFRESH_MS = 1000;
	private static final String AMOUNT = "([0-9][0-9.,' ]*[0-9]|[0-9])\\s?(k|m|b|t|mio|mrd|tsd)?(?![a-z0-9])";
	private static final Pattern SIGNED = Pattern.compile("([$€])\\s*" + AMOUNT);
	private static final Pattern TRAILED = Pattern.compile(AMOUNT + "\\s*([$€])");
	private static final Pattern NAMED = Pattern.compile("(?:kontostand|guthaben|geld|money|balance|coins?)[^0-9$€]{0,6}" + AMOUNT);

	private static String last = "";
	private static long read;

	private Purse() {
	}

	/** Nach einem Serverwechsel gilt der alte Stand nicht mehr. */
	static void clear() {
		last = "";
		read = 0;
	}

	/** Zum Beispiel "$ 275.12M", oder leer, wenn der Server nichts anzeigt. */
	static String money() {
		long now = System.currentTimeMillis();

		if (now - read > REFRESH_MS) {
			read = now;
			MinecraftClient client = MinecraftClient.getInstance();
			String found = client.player == null || client.world == null ? "" : find(client, client.player);
			last = found.isEmpty() ? last : found;
		}

		return last;
	}

	private static String find(MinecraftClient client, PlayerEntity player) {
		Vec3d feet = player.getLerpedPos(1);

		for (Entity entity : client.world.getEntities()) {
			if (entity instanceof DisplayEntity.TextDisplayEntity display) {
				Vec3d pos = entity.getLerpedPos(1);

				// Nur Schilder, die genau auf uns sitzen, nicht die von Läden oder anderen Spielern daneben.
				if (entity.getVehicle() == player || Math.hypot(pos.x - feet.x, pos.z - feet.z) < 0.2 && pos.y > feet.y && pos.y < feet.y + 4) {
					String money = parse(((TextDisplayAccessor) display).gedxnken$text().getString());

					if (!money.isEmpty()) {
						return money;
					}
				}
			}
		}

		Scoreboard board = client.world.getScoreboard();
		String below = scan(board, "BELOW_NAME", player.getNameForScoreboard());
		return below.isEmpty() ? scan(board, "SIDEBAR", null) : below;
	}

	/** owner null heißt: alle Zeilen. */
	private static String scan(Scoreboard board, String slot, String owner) {
		ScoreboardObjective objective = board.getObjectiveForSlot(Enum.valueOf(ScoreboardDisplaySlot.class, slot));

		if (objective == null) {
			return "";
		}

		for (ScoreboardEntry entry : board.getScoreboardEntries(objective)) {
			if (owner != null && !owner.equals(entry.comp_2127())) {
				continue;
			}

			String score = entry.formatted(objective.getNumberFormatOr(StyledNumberFormat.EMPTY)).getString();
			// Viele Server schreiben die Zeile in das Team und den Betrag an die Stelle der Zahl.
			String line = Team.decorateName(board.getScoreHolderTeam(entry.comp_2127()), entry.name()).getString();
			String money = owner != null ? parse(score + " " + objective.getDisplayName().getString()) : parse(line);
			money = money.isEmpty() && owner == null && entry.comp_2130() != null ? parse(line + " " + score) : money;

			if (!money.isEmpty()) {
				return money;
			}
		}

		return "";
	}

	/** Sucht einen Geldbetrag im Text, auch in Zierschrift. */
	static String parse(String text) {
		StringBuilder plain = new StringBuilder();
		text.replaceAll("§.", "").codePoints().forEach(code -> plain.append(code < 0xFFFF ? (char) Names.plain(code) : ' '));

		for (String line : plain.toString().split("\n")) {
			Matcher signed = SIGNED.matcher(line);
			Matcher trailed = TRAILED.matcher(line);
			Matcher named = NAMED.matcher(line);

			if (signed.find()) {
				return show(signed.group(1), signed.group(2), signed.group(3));
			} else if (trailed.find()) {
				return show(trailed.group(3), trailed.group(1), trailed.group(2));
			} else if (named.find()) {
				return show("$", named.group(1), named.group(2));
			}
		}

		return "";
	}

	private static String show(String sign, String number, String unit) {
		String end = unit == null ? "" : unit.length() == 1 ? unit.toUpperCase(Locale.ROOT) : " " + unit.substring(0, 1).toUpperCase(Locale.ROOT) + unit.substring(1);
		return sign + " " + number.trim() + end;
	}
}
