package de.gedxnken.styles;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Songtext im LRC-Format: "[mm:ss.xx] Zeile", auch mit mehreren Zeitmarken pro Zeile. */
record Lrc(List<Line> lines) {
	private static final Pattern TAG = Pattern.compile("\\G\\s*\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");

	record Line(long timeMs, String text) {
	}

	static Lrc parse(String source) {
		List<Line> lines = new ArrayList<>();

		for (String row : source.split("\\R")) {
			Matcher matcher = TAG.matcher(row);
			List<Long> times = new ArrayList<>();
			int end = 0;

			while (matcher.find()) {
				String fraction = matcher.group(3) == null ? "0" : matcher.group(3);
				times.add(Long.parseLong(matcher.group(1)) * 60_000 + Long.parseLong(matcher.group(2)) * 1000
						+ Long.parseLong((fraction + "00").substring(0, 3)));
				end = matcher.end();
			}

			for (long time : times) {
				lines.add(new Line(time, row.substring(end).trim()));
			}
		}

		lines.sort(Comparator.comparingLong(Line::timeMs));
		return new Lrc(lines);
	}

	/** Index der Zeile, die gerade läuft, oder -1 vor der ersten. */
	int indexAt(long timeMs) {
		int index = -1;

		while (index + 1 < lines.size() && lines.get(index + 1).timeMs <= timeMs) {
			index++;
		}

		return index;
	}
}
