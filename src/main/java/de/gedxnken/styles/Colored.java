package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Ein Text, bei dem jeder Buchstabe seine eigene Farbe und Formatierung hat, und wie man ihn als Code schreibt. */
final class Colored {
	static final String FORMATS = "lonmk";
	/** Wie Farben geschrieben werden, die es nicht als Code gibt. */
	static final String[] STYLES = {"&#RRGGBB", "<#RRGGBB>", "&x&R&R&G&G&B&B", "nur &0 bis &f", "§ statt &"};
	static final int HASH = 0;
	static final int TAG = 1;
	static final int LONG = 2;
	static final int LEGACY = 3;
	static final int SECTION = 4;
	/** So lang darf ein Befehl im Chat sein, mit dem Schrägstrich am Anfang. */
	static final int COMMAND = 256;
	static final int NONE = -1;
	/** Durchgestrichen und unterstrichen, die sieht man auch auf Leerzeichen. */
	private static final int LINES = 0b01100;

	/** rgb ist NONE, solange keine Farbe gewählt ist. formats: je Bit ein Zeichen aus FORMATS. */
	record Cell(char letter, int rgb, int formats) {
	}

	final List<Cell> cells = new ArrayList<>();

	/** Liest Text mit Codes. */
	static Colored read(String code) {
		Colored result = new Colored();

		for (ColorCodes.Run run : ColorCodes.runs(code)) {
			int formats = 0;

			for (int i = 0; i < FORMATS.length(); i++) {
				formats |= run.formats().indexOf(FORMATS.charAt(i)) >= 0 ? 1 << i : 0;
			}

			for (char letter : run.text().toCharArray()) {
				result.cells.add(new Cell(letter, run.rgb(), formats));
			}
		}

		return result;
	}

	String text() {
		StringBuilder text = new StringBuilder();
		cells.forEach(cell -> text.append(cell.letter));
		return text.toString();
	}

	/** Übernimmt getippten Text. Was stehen bleibt, behält sein Aussehen; Neues sieht aus wie der Buchstabe davor. */
	void type(String text) {
		String old = text();
		int start = 0;

		while (start < old.length() && start < text.length() && old.charAt(start) == text.charAt(start)) {
			start++;
		}

		int end = 0;

		while (end < old.length() - start && end < text.length() - start && old.charAt(old.length() - 1 - end) == text.charAt(text.length() - 1 - end)) {
			end++;
		}

		Cell model = start > 0 ? cells.get(start - 1) : cells.isEmpty() ? new Cell(' ', NONE, 0) : cells.get(0);
		cells.subList(start, old.length() - end).clear();

		for (int i = start; i < text.length() - end; i++) {
			cells.add(i, new Cell(text.charAt(i), model.rgb, model.formats));
		}
	}

	void color(int from, int to, int rgb) {
		for (int i = from; i < to; i++) {
			cells.set(i, new Cell(cells.get(i).letter, rgb, cells.get(i).formats));
		}
	}

	/** Schaltet um: Haben schon alle dieses Format, geht es wieder weg. */
	void format(int from, int to, int bit) {
		boolean all = true;

		for (int i = from; i < to; i++) {
			all &= (cells.get(i).formats & bit) != 0;
		}

		for (int i = from; i < to; i++) {
			Cell cell = cells.get(i);
			cells.set(i, new Cell(cell.letter, cell.rgb, all ? cell.formats & ~bit : cell.formats | bit));
		}
	}

	void clear(int from, int to) {
		for (int i = from; i < to; i++) {
			cells.set(i, new Cell(cells.get(i).letter, NONE, 0));
		}
	}

	/** Verlauf durch alle Farben. Leerzeichen zählen mit, damit Lücken im Verlauf nicht springen. */
	void gradient(int from, int to, int[] colors) {
		for (int i = from; i < to; i++) {
			color(i, i + 1, blend(colors, to - from < 2 ? 0 : (i - from) / (double) (to - from - 1)));
		}
	}

	/** Feste Farben ohne Zwischentöne. repeat wechselt bei jedem Buchstaben, sonst bekommt jede Farbe ein gleich langes Stück. */
	void spread(int from, int to, int[] colors, boolean repeat) {
		int letter = 0;

		for (int i = from; i < to; i++) {
			if (repeat && cells.get(i).letter == ' ') {
				continue;
			}

			int count = to - from;
			// Ist der Text kürzer als die Liste, bleiben wenigstens Anfang und Ende erhalten.
			int at = repeat ? letter++ % colors.length : count >= colors.length ? (i - from) * colors.length / count : count < 2 ? 0 : (i - from) * (colors.length - 1) / (count - 1);
			color(i, i + 1, colors[at]);
		}
	}

	static int blend(int[] colors, double at) {
		double spot = Math.max(0, Math.min(1, at)) * (colors.length - 1);
		int index = Math.min(colors.length - 2, (int) spot);
		return colors.length == 1 ? colors[0] : Names.mix(colors[index], colors[index + 1], spot - index);
	}

	/** Der Text mit Codes; step fasst so viele Buchstaben eines Verlaufs zu einer Farbe zusammen. */
	String code(int style, int step) {
		StringBuilder code = new StringBuilder();
		String sign = style == SECTION ? "§" : "&";
		int rgb = NONE;
		int formats = 0;
		int held = 0;

		for (int i = 0; i < cells.size(); i++) {
			Cell cell = cells.get(i);

			// Leerzeichen sieht man nicht, da lohnt sich keine neue Farbe. Nur Linien ziehen sich durch.
			if (cell.letter == ' ' && (cell.formats & 0b01100) == (formats & 0b01100)) {
				code.append(' ');
				held++;
				continue;
			}

			int wanted = style == LEGACY ? nearest(cell.rgb) : cell.rgb;
			boolean skip = wanted != rgb && rgb != NONE && wanted != NONE && held < step && legacy(wanted) < 0 && formats == cell.formats;
			boolean lost = (formats & ~cell.formats) != 0;

			if (!skip && (wanted != rgb || lost)) {
				code.append(wanted == NONE ? sign + "r" : color(wanted, style, sign));
				rgb = wanted;
				formats = 0;
				held = 0;
			}

			for (int k = 0; k < FORMATS.length(); k++) {
				if ((cell.formats & ~formats & 1 << k) != 0) {
					code.append(sign).append(FORMATS.charAt(k));
				}
			}

			formats = cell.formats;
			code.append(cell.letter);
			held++;
		}

		return code.toString();
	}

	/** Ein Stück des fertigen Codes: ab from gilt die Farbe rgb, davor steht das Stück before. */
	private record Part(int from, int rgb, double error, Part before) {
	}

	/**
	 * Schreibt den Text mit höchstens space Zeichen und trifft die Farben dabei so genau wie möglich.
	 * Genaue Farben kosten 14 Zeichen, einfache 2; welche Mischung am besten aussieht, wird durchgerechnet.
	 * Formatierungen bleiben immer erhalten. Passt es gar nicht, kommt null zurück.
	 */
	String fit(boolean exact, int space) {
		int count = cells.size();
		Part[][] best = new Part[count + 1][space + 1];
		best[0][0] = new Part(0, NONE, 0, null);

		for (int from = 0; from < count; from++) {
			double[] misses = new double[ColorCodes.COLORS.length];
			double red = 0;
			double green = 0;
			double blue = 0;
			double squares = 0;
			int colored = 0;
			int plain = 0;
			int formats = 0;

			for (int to = from + 1; to <= count; to++) {
				Cell cell = cells.get(to - 1);
				boolean gap = cell.letter == ' ' && (cell.formats & LINES) == (formats & LINES);

				if (!gap) {
					if ((formats & ~cell.formats) != 0) {
						// Eine Formatierung geht nur mit einer neuen Farbe wieder aus.
						break;
					}

					formats = cell.formats;

					if (cell.rgb == NONE) {
						plain++;
					} else {
						int r = cell.rgb >> 16 & 255;
						int g = cell.rgb >> 8 & 255;
						int b = cell.rgb & 255;
						colored++;
						red += r;
						green += g;
						blue += b;
						squares += r * r * 0.3 + g * g * 0.59 + b * b * 0.11;

						for (int i = 0; i < misses.length; i++) {
							misses[i] += distance(cell.rgb, ColorCodes.COLORS[i]);
						}
					}

					if (colored > 0 && plain > 0) {
						break;
					}
				}

				int marks = 2 * Integer.bitCount(formats);

				if (colored == 0) {
					put(best, from, to, NONE, 0, (from == 0 ? 0 : 2) + marks, space);
					continue;
				}

				int simple = 0;

				for (int i = 1; i < misses.length; i++) {
					simple = misses[i] < misses[simple] ? i : simple;
				}

				put(best, from, to, ColorCodes.COLORS[simple], misses[simple], 2 + marks, space);

				if (exact) {
					int rgb = (int) Math.round(red / colored) << 16 | (int) Math.round(green / colored) << 8 | (int) Math.round(blue / colored);
					double error = squares - (red * red * 0.3 + green * green * 0.59 + blue * blue * 0.11) / colored;
					put(best, from, to, rgb, Math.max(0, error), 14 + marks, space);
				}
			}
		}

		Part end = null;

		for (Part one : best[count]) {
			end = one != null && (end == null || one.error < end.error - 0.5) ? one : end;
		}

		if (end == null) {
			return null;
		}

		Colored result = new Colored();
		result.cells.addAll(cells);
		int stop = count;

		for (Part one = end; one.before != null; one = one.before) {
			result.color(one.from, stop, one.rgb);
			stop = one.from;
		}

		return result.code(LONG, 1);
	}

	/** Buchstaben zählen selbst auch zum Platz. Bei gleichem Ergebnis bleibt das Leerzeichen beim Wort davor. */
	private static void put(Part[][] best, int from, int to, int rgb, double error, int codes, int space) {
		int cost = codes + to - from;

		for (int used = 0; used + cost <= space; used++) {
			Part before = best[from][used];

			if (before != null) {
				Part old = best[to][used + cost];
				double sum = before.error + error;

				if (old == null || sum <= old.error) {
					best[to][used + cost] = new Part(from, rgb, sum, before);
				}
			}
		}
	}

	/** Sieht der andere Text gleich aus? Ohne genaue Farben zählt die nächste einfache. */
	boolean same(Colored other, boolean exact) {
		for (int i = 0; i < cells.size(); i++) {
			int mine = cells.get(i).rgb == NONE ? 0xFFFFFF : cells.get(i).rgb;

			if (cells.get(i).letter != ' ' && distance(exact ? mine : nearest(mine), other.cells.get(i).rgb) > 40) {
				return false;
			}
		}

		return true;
	}

	private static String color(int rgb, int style, String sign) {
		int code = legacy(rgb);

		if (code >= 0) {
			return sign + ColorCodes.CODES.charAt(code);
		}

		String hex = String.format(Locale.ROOT, "%06X", rgb);

		if (style == TAG) {
			return "<#" + hex + ">";
		} else if (style == LONG || style == SECTION) {
			// So schreibt es auch das Spiel selbst.
			return sign + "x" + hex.toLowerCase(Locale.ROOT).replaceAll("(.)", sign + "$1");
		}

		return "&#" + hex;
	}

	/** Nummer des Farbcodes oder -1, wenn es diese Farbe nicht als Code gibt. */
	static int legacy(int rgb) {
		for (int i = 0; i < ColorCodes.COLORS.length; i++) {
			if (ColorCodes.COLORS[i] == rgb) {
				return i;
			}
		}

		return -1;
	}

	private static double distance(int one, int other) {
		double red = (other >> 16 & 255) - (one >> 16 & 255);
		double green = (other >> 8 & 255) - (one >> 8 & 255);
		double blue = (other & 255) - (one & 255);
		return red * red * 0.3 + green * green * 0.59 + blue * blue * 0.11;
	}

	static int nearest(int rgb) {
		if (rgb == NONE) {
			return NONE;
		}

		int best = 0;
		double least = Double.MAX_VALUE;

		for (int color : ColorCodes.COLORS) {
			double distance = distance(rgb, color);

			if (distance < least) {
				least = distance;
				best = color;
			}
		}

		return best;
	}
}
