package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Versteckt die echten Koordinaten in HUD und F3, zum Beispiel für Streams und Screenshots. */
public final class CoordShuffler {
	static final String[] NAMES = {"Verschoben", "Shuffle"};
	private static final Pattern EXACT = Pattern.compile("(XYZ: )(-?[\\d.]+)( / -?[\\d.]+ / )(-?[\\d.]+)(.*)");
	private static final Pattern BLOCK = Pattern.compile("((?:§.)*(?:Targeted )?(?:Block|Fluid): )(-?\\d+)(,? -?\\d+,? )(-?\\d+)(.*)");
	private static final Pattern OTHER = Pattern.compile("(?:§.)*(?:XYZ|Chunk|Section-relative|Chunk-relative|(?:Targeted )?(?:Block|Fluid)): .*");
	/** Bei jedem Spielstart andere. Vielfache von 16, damit die Lage im Chunk stimmt. */
	private static final int SHIFT_X = shift();
	private static final int SHIFT_Z = shift();
	private static final long CHANGE_MS = 90;

	private CoordShuffler() {
	}

	private static int shift() {
		Random random = new Random();
		return (random.nextBoolean() ? 1 : -1) * (1500 + random.nextInt(10_000)) * 16;
	}

	private static boolean active() {
		return StyleConfig.get().enabled && StyleConfig.get().shuffleCoords;
	}

	static String hud(int x, int y, int z) {
		if (!active()) {
			return x + "  " + y + "  " + z;
		}

		return StyleConfig.get().shuffleMode == 1 ? scramble(x + "  " + y + "  " + z)
				: x + SHIFT_X + "  " + y + "  " + (z + SHIFT_Z);
	}

	/** Zeilen des F3-Bildschirms; ohne Shuffler kommen sie unverändert zurück. */
	public static List<String> debug(List<String> lines) {
		if (!active()) {
			return lines;
		}

		List<String> result = new ArrayList<>();

		for (String line : lines) {
			result.add(line == null ? null : line(line));
		}

		return result;
	}

	static String line(String line) {
		if (!OTHER.matcher(line).matches()) {
			return line;
		} else if (StyleConfig.get().shuffleMode == 1) {
			int colon = line.indexOf(':');
			return line.substring(0, colon) + scramble(line.substring(colon));
		}

		Matcher exact = EXACT.matcher(line);
		Matcher block = BLOCK.matcher(line);

		if (exact.matches()) {
			return exact.group(1) + moved(exact.group(2), SHIFT_X) + exact.group(3) + moved(exact.group(4), SHIFT_Z) + exact.group(5);
		} else if (block.matches()) {
			return block.group(1) + (Integer.parseInt(block.group(2)) + SHIFT_X) + block.group(3)
					+ (Integer.parseInt(block.group(4)) + SHIFT_Z) + block.group(5);
		}

		// Aus Chunk- und Regionsnummern ließe sich die Stelle zurückrechnen.
		return line.contains("relative") ? line : line.replaceAll("\\d", "?");
	}

	private static String moved(String number, int shift) {
		return String.format(java.util.Locale.ROOT, "%.3f", Double.parseDouble(number) + shift);
	}

	private static String scramble(String text) {
		Random random = new Random(System.currentTimeMillis() / CHANGE_MS * 31 + text.length());
		StringBuilder result = new StringBuilder();

		for (char c : text.toCharArray()) {
			result.append(Character.isDigit(c) ? (char) ('0' + random.nextInt(10)) : c);
		}

		return result.toString();
	}
}
