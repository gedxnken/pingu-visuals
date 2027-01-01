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

	/** Kleinste Schrittweite, mit der der Befehl kurz genug wird, oder 0, wenn es gar nicht passt. */
	int step(int style, int space) {
		for (int step = 1; step <= Math.max(1, cells.size()); step++) {
			if (code(style, step).length() <= space) {
				return step;
			}
		}

		return 0;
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

	static int nearest(int rgb) {
		if (rgb == NONE) {
			return NONE;
		}

		int best = 0;
		double least = Double.MAX_VALUE;

		for (int color : ColorCodes.COLORS) {
			double red = (color >> 16 & 255) - (rgb >> 16 & 255);
			double green = (color >> 8 & 255) - (rgb >> 8 & 255);
			double blue = (color & 255) - (rgb & 255);
			double distance = red * red * 0.3 + green * green * 0.59 + blue * blue * 0.11;

			if (distance < least) {
				least = distance;
				best = color;
			}
		}

		return best;
	}
}
