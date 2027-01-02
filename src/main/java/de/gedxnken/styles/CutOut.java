package de.gedxnken.styles;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Trennt ein Motiv von seinem Hintergrund. Eine Maske hat je Pixel einen Wert von 0 (Hintergrund) bis 255 (Motiv).
 * Ohne Minecraft-Klassen.
 */
final class CutOut {
	/** Von Hand gemalte Stellen, an die sich die Automatik halten muss. */
	static final byte FREE = 0;
	static final byte AWAY = 1;
	static final byte KEEP = 2;

	private static final int SMALL = 150;
	private static final int CLUSTERS = 5;
	private static final int ROUNDS = 5;
	private static final int[] DX = {1, 0, 1, -1};
	private static final int[] DY = {0, 1, 1, 1};

	private CutOut() {
	}

	// ---- Automatik ----

	/** Sucht das Motiv: Farben am Rand gegen Farben in der Mitte, getrennt dort, wo im Bild eine Kante ist. */
	static byte[] auto(int[] pixels, int width, int height, byte[] marks) {
		byte[] given = transparent(pixels);

		if (given != null) {
			return stamp(given, marks);
		}

		double scale = Math.min(1, (double) SMALL / Math.max(width, height));
		int w = Math.max(8, (int) Math.round(width * scale));
		int h = Math.max(8, (int) Math.round(height * scale));
		float[][] colors = shrink(pixels, width, height, w, h);
		byte[] fixed = new byte[w * h];
		boolean[] motif = new boolean[w * h];
		boolean painted = false;

		for (int i = 0; i < marks.length; i++) {
			if (marks[i] != FREE) {
				int at = Math.min(h - 1, i / width * h / height) * w + Math.min(w - 1, i % width * w / width);
				fixed[at] = marks[i];
				painted |= marks[i] == KEEP;
			}
		}

		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				double px = (x + 0.5) / w;
				double py = (y + 0.5) / h;
				double side = Math.min(px, 1 - px);
				int i = y * w + x;
				// Motive stehen meist in der Mitte und ragen oft unten oder oben aus dem Bild, in den oberen Ecken fast nie.
				double wide = (px - 0.5) / 0.36;
				double tall = (py - 0.56) / 0.47;
				motif[i] = wide * wide + tall * tall < 1;

				if (fixed[i] == FREE && (side < 0.045 && py < 0.5 || side < 0.16 && py < 0.045)) {
					fixed[i] = AWAY;
				}

				motif[i] = fixed[i] == KEEP || fixed[i] != AWAY && motif[i];
			}
		}

		double[][] edges = edges(colors, w, h);

		for (int round = 0; round < ROUNDS; round++) {
			Model inside = Model.of(colors, motif, true);
			Model outside = Model.of(colors, motif, false);

			if (inside == null || outside == null) {
				break;
			}

			motif = cut(colors, fixed, edges, inside, outside, w, h);
		}

		tidy(motif, fixed, w, h, painted);
		return stamp(refine(motif, pixels, width, height, w, h), marks);
	}

	/** Bilder ohne Hintergrund bringen ihre Maske schon mit. */
	private static byte[] transparent(int[] pixels) {
		byte[] mask = new byte[pixels.length];
		int clear = 0;

		for (int i = 0; i < pixels.length; i++) {
			mask[i] = (byte) (pixels[i] >>> 24);
			clear += pixels[i] >>> 24 < 128 ? 1 : 0;
		}

		return clear > pixels.length / 50 ? mask : null;
	}

	private static byte[] stamp(byte[] mask, byte[] marks) {
		for (int i = 0; i < mask.length; i++) {
			mask[i] = marks[i] == AWAY ? 0 : marks[i] == KEEP ? (byte) 255 : mask[i];
		}

		return mask;
	}

	private static float[][] shrink(int[] pixels, int width, int height, int w, int h) {
		float[][] colors = new float[w * h][3];
		int[] count = new int[w * h];

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int at = Math.min(h - 1, y * h / height) * w + Math.min(w - 1, x * w / width);
				int pixel = pixels[y * width + x];
				colors[at][0] += pixel >> 16 & 255;
				colors[at][1] += pixel >> 8 & 255;
				colors[at][2] += pixel & 255;
				count[at]++;
			}
		}

		for (int i = 0; i < count.length; i++) {
			for (int k = 0; k < 3; k++) {
				colors[i][k] /= Math.max(1, count[i]);
			}
		}

		return colors;
	}

	private static double distance(float[] a, float[] b) {
		double sum = 0;

		for (int k = 0; k < 3; k++) {
			sum += (a[k] - b[k]) * (a[k] - b[k]);
		}

		return sum;
	}

	/** Wie fest Nachbarn zusammenhalten: gleiche Farbe stark, über eine Kante schwach. */
	private static double[][] edges(float[][] colors, int w, int h) {
		double sum = 0;
		int count = 0;

		for (int pass = 0; pass < 1; pass++) {
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					for (int d = 0; d < 4; d++) {
						if (inside(x + DX[d], y + DY[d], w, h)) {
							sum += distance(colors[y * w + x], colors[(y + DY[d]) * w + x + DX[d]]);
							count++;
						}
					}
				}
			}
		}

		double beta = 1 / Math.max(1e-6, 2 * sum / count);
		double[][] edges = new double[4][w * h];

		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				for (int d = 0; d < 4; d++) {
					if (inside(x + DX[d], y + DY[d], w, h)) {
						double near = distance(colors[y * w + x], colors[(y + DY[d]) * w + x + DX[d]]);
						edges[d][y * w + x] = 45 * Math.exp(-beta * near) / (d < 2 ? 1 : Math.sqrt(2)) + 1.5;
					}
				}
			}
		}

		return edges;
	}

	private static boolean inside(int x, int y, int w, int h) {
		return x >= 0 && y >= 0 && x < w && y < h;
	}

	/** Farbgruppen einer Seite mit ihrer Streuung. */
	private record Model(double[][] mean, double[][] spread, double[] weight) {
		static Model of(float[][] colors, boolean[] motif, boolean side) {
			int[] members = new int[colors.length];
			int count = 0;

			for (int i = 0; i < colors.length; i++) {
				if (motif[i] == side) {
					members[count++] = i;
				}
			}

			if (count < CLUSTERS * 4) {
				return null;
			}

			double[][] mean = new double[CLUSTERS][3];
			java.util.Random random = new java.util.Random(3);
			float[] first = colors[members[count / 2]];
			double[] near = new double[count];
			Arrays.fill(near, Double.MAX_VALUE);

			// Die Startfarben liegen möglichst weit auseinander.
			for (int c = 0; c < CLUSTERS; c++) {
				double total = 0;

				for (int k = 0; k < 3; k++) {
					mean[c][k] = first[k];
				}

				for (int i = 0; i < count; i++) {
					near[i] = Math.min(near[i], distance(colors[members[i]], first));
					total += near[i];
				}

				double pick = random.nextDouble() * total;

				for (int i = 0; i < count; i++) {
					pick -= near[i];

					if (pick <= 0) {
						first = colors[members[i]];
						break;
					}
				}
			}

			int[] group = new int[count];

			for (int round = 0; round < 8; round++) {
				double[][] sum = new double[CLUSTERS][4];

				for (int i = 0; i < count; i++) {
					float[] color = colors[members[i]];
					double best = Double.MAX_VALUE;

					for (int c = 0; c < CLUSTERS; c++) {
						double r = color[0] - mean[c][0];
						double g = color[1] - mean[c][1];
						double b = color[2] - mean[c][2];
						double far = r * r + g * g + b * b;

						if (far < best) {
							best = far;
							group[i] = c;
						}
					}

					for (int k = 0; k < 3; k++) {
						sum[group[i]][k] += color[k];
					}

					sum[group[i]][3]++;
				}

				for (int c = 0; c < CLUSTERS; c++) {
					for (int k = 0; k < 3 && sum[c][3] > 0; k++) {
						mean[c][k] = sum[c][k] / sum[c][3];
					}
				}
			}

			double[][] spread = new double[CLUSTERS][3];
			double[] weight = new double[CLUSTERS];

			for (int i = 0; i < count; i++) {
				int c = group[i];
				weight[c]++;

				for (int k = 0; k < 3; k++) {
					double off = colors[members[i]][k] - mean[c][k];
					spread[c][k] += off * off;
				}
			}

			for (int c = 0; c < CLUSTERS; c++) {
				for (int k = 0; k < 3; k++) {
					spread[c][k] = spread[c][k] / Math.max(1, weight[c]) + 30;
				}

				weight[c] /= count;
			}

			return new Model(mean, spread, weight);
		}

		/** Je kleiner, desto besser passt die Farbe. */
		double cost(float[] color) {
			double sum = 1e-12;

			for (int c = 0; c < CLUSTERS; c++) {
				double far = 0;
				double size = 1;

				for (int k = 0; k < 3; k++) {
					double off = color[k] - mean[c][k];
					far += off * off / spread[c][k];
					size *= spread[c][k];
				}

				sum += weight[c] * Math.exp(-far / 2) / Math.sqrt(size);
			}

			return -Math.log(sum);
		}
	}

	/** Günstigster Schnitt durch das Bild (größter Fluss von innen nach außen). */
	private static boolean[] cut(float[][] colors, byte[] fixed, double[][] edges, Model inside, Model outside, int w, int h) {
		int nodes = w * h;
		float[][] open = new float[8][nodes];
		float[] source = new float[nodes];
		float[] sink = new float[nodes];

		for (int i = 0; i < nodes; i++) {
			double in = inside.cost(colors[i]);
			double out = outside.cost(colors[i]);
			double least = Math.min(in, out);
			source[i] = (float) (fixed[i] == KEEP ? 1e6 : fixed[i] == AWAY ? 0 : out - least);
			sink[i] = (float) (fixed[i] == AWAY ? 1e6 : fixed[i] == KEEP ? 0 : in - least);
			float both = Math.min(source[i], sink[i]);
			source[i] -= both;
			sink[i] -= both;

			for (int d = 0; d < 4; d++) {
				int x = i % w + DX[d];
				int y = i / w + DY[d];

				if (inside(x, y, w, h)) {
					open[d][i] = (float) edges[d][i];
					open[d + 4][y * w + x] = (float) edges[d][i];
				}
			}
		}

		int[] step = new int[8];

		for (int d = 0; d < 4; d++) {
			step[d] = DY[d] * w + DX[d];
			step[d + 4] = -step[d];
		}

		int[] level = new int[nodes];
		int[] queue = new int[nodes];
		byte[] next = new byte[nodes];
		int[] path = new int[nodes + 1];

		while (true) {
			Arrays.fill(level, -1);
			int head = 0;
			int tail = 0;
			boolean reached = false;

			for (int i = 0; i < nodes; i++) {
				if (source[i] > 1e-4f) {
					level[i] = 0;
					queue[tail++] = i;
				}
			}

			while (head < tail) {
				int at = queue[head++];
				reached |= sink[at] > 1e-4f;

				for (int d = 0; d < 8; d++) {
					if (open[d][at] > 1e-4f && level[at + step[d]] < 0) {
						level[at + step[d]] = level[at] + 1;
						queue[tail++] = at + step[d];
					}
				}
			}

			if (!reached) {
				break;
			}

			Arrays.fill(next, (byte) 0);

			for (int start = 0; start < nodes; start++) {
				while (source[start] > 1e-4f) {
					int length = 0;
					path[0] = start;
					boolean found = false;

					while (length >= 0) {
						int at = path[length];

						if (sink[at] > 1e-4f) {
							found = true;
							break;
						}

						while (next[at] < 8 && !(open[next[at]][at] > 1e-4f && level[at + step[next[at]]] == level[at] + 1)) {
							next[at]++;
						}

						if (next[at] < 8) {
							path[++length] = at + step[next[at]];
						} else {
							level[at] = -2;
							length--;

							if (length >= 0) {
								next[path[length]]++;
							}
						}
					}

					if (!found) {
						break;
					}

					float flow = Math.min(source[start], sink[path[length]]);

					for (int i = 0; i < length; i++) {
						flow = Math.min(flow, open[next[path[i]]][path[i]]);
					}

					source[start] -= flow;
					sink[path[length]] -= flow;

					for (int i = 0; i < length; i++) {
						int d = next[path[i]];
						open[d][path[i]] -= flow;
						open[d ^ 4][path[i + 1]] += flow;
					}
				}
			}
		}

		boolean[] result = new boolean[nodes];

		for (int i = 0; i < nodes; i++) {
			result[i] = level[i] >= 0;
		}

		return result;
	}

	/** Entfernt lose Krümel und schließt kleine Löcher. */
	private static void tidy(boolean[] motif, byte[] fixed, int w, int h, boolean painted) {
		for (boolean side : new boolean[] {true, false}) {
			int[] part = new int[motif.length];
			int[] sizes = new int[motif.length + 1];
			boolean[] kept = new boolean[motif.length + 1];
			int parts = 0;
			int largest = 0;

			for (int i = 0; i < motif.length; i++) {
				if (motif[i] != side || part[i] != 0) {
					continue;
				}

				ArrayDeque<Integer> open = new ArrayDeque<>();
				open.push(i);
				part[i] = ++parts;

				while (!open.isEmpty()) {
					int at = open.pop();
					sizes[parts]++;
					kept[parts] |= fixed[at] == (side ? KEEP : AWAY);

					for (int d = 0; d < 4; d++) {
						int x = at % w + (d == 0 ? 1 : d == 1 ? -1 : 0);
						int y = at / w + (d == 2 ? 1 : d == 3 ? -1 : 0);

						if (inside(x, y, w, h) && motif[y * w + x] == side && part[y * w + x] == 0) {
							part[y * w + x] = parts;
							open.push(y * w + x);
						}
					}
				}

				largest = Math.max(largest, sizes[parts]);
			}

			double least = side ? largest * 0.12 : motif.length * 0.004;

			for (int i = 0; i < motif.length; i++) {
				if (motif[i] == side && !kept[part[i]] && sizes[part[i]] < least) {
					motif[i] = !side;
				}
			}
		}
	}

	/** Bringt die kleine Maske auf volle Größe; der Rand folgt dabei den Kanten im großen Bild. */
	private static byte[] refine(boolean[] motif, int[] pixels, int width, int height, int w, int h) {
		int total = width * height;
		float[] mask = new float[total];
		float[] gray = new float[total];

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				double sx = Math.max(0, Math.min(w - 1, (x + 0.5) * w / width - 0.5));
				double sy = Math.max(0, Math.min(h - 1, (y + 0.5) * h / height - 0.5));
				int ix = (int) Math.min(w - 2, sx);
				int iy = (int) Math.min(h - 2, sy);
				double upper = (motif[iy * w + ix] ? 1 - (sx - ix) : 0) + (motif[iy * w + ix + 1] ? sx - ix : 0);
				double lower = (motif[(iy + 1) * w + ix] ? 1 - (sx - ix) : 0) + (motif[(iy + 1) * w + ix + 1] ? sx - ix : 0);
				int pixel = pixels[y * width + x];
				mask[y * width + x] = (float) (upper + (lower - upper) * (sy - iy));
				gray[y * width + x] = ((pixel >> 16 & 255) * 0.3f + (pixel >> 8 & 255) * 0.59f + (pixel & 255) * 0.11f) / 255;
			}
		}

		int radius = Math.max(2, Math.round(1.6f * Math.max(width, height) / Math.max(w, h)));
		float[] meanGray = blur(gray, width, height, radius);
		float[] meanMask = blur(mask, width, height, radius);
		float[] both = new float[total];
		float[] square = new float[total];

		for (int i = 0; i < total; i++) {
			both[i] = gray[i] * mask[i];
			square[i] = gray[i] * gray[i];
		}

		both = blur(both, width, height, radius);
		square = blur(square, width, height, radius);

		for (int i = 0; i < total; i++) {
			float slope = (both[i] - meanGray[i] * meanMask[i]) / (square[i] - meanGray[i] * meanGray[i] + 0.0015f);
			both[i] = slope;
			square[i] = meanMask[i] - slope * meanGray[i];
		}

		both = blur(both, width, height, radius);
		square = blur(square, width, height, radius);
		byte[] result = new byte[total];

		for (int i = 0; i < total; i++) {
			double value = smooth(0.25, 0.75, both[i] * gray[i] + square[i]);
			result[i] = (byte) Math.round(value * 255);
		}

		return result;
	}

	/** Mittelwert im Quadrat um jeden Pixel. */
	private static float[] blur(float[] values, int width, int height, int radius) {
		double[] sums = new double[(width + 1) * (height + 1)];
		float[] result = new float[values.length];

		for (int y = 0; y < height; y++) {
			double row = 0;

			for (int x = 0; x < width; x++) {
				row += values[y * width + x];
				sums[(y + 1) * (width + 1) + x + 1] = sums[y * (width + 1) + x + 1] + row;
			}
		}

		for (int y = 0; y < height; y++) {
			int y1 = Math.max(0, y - radius);
			int y2 = Math.min(height, y + radius + 1);

			for (int x = 0; x < width; x++) {
				int x1 = Math.max(0, x - radius);
				int x2 = Math.min(width, x + radius + 1);
				result[y * width + x] = (float) ((sums[y2 * (width + 1) + x2] - sums[y1 * (width + 1) + x2] - sums[y2 * (width + 1) + x1]
						+ sums[y1 * (width + 1) + x1]) / ((x2 - x1) * (y2 - y1)));
			}
		}

		return result;
	}

	private static double smooth(double low, double high, double value) {
		double t = Math.max(0, Math.min(1, (value - low) / (high - low)));
		return t * t * (3 - 2 * t);
	}

	// ---- Werkzeuge ----

	/** Malt einen runden Fleck. Mit tolerance ab 0 nur so weit, wie die Farbe der in der Mitte ähnelt. */
	static void brush(int[] pixels, int width, int height, byte[] mask, byte[] marks, int cx, int cy, double radius, boolean keep, double tolerance) {
		if (tolerance >= 0 && inside(cx, cy, width, height)) {
			spread(pixels, width, height, mask, marks, cx, cy, radius, keep, tolerance);
			return;
		}

		int reach = (int) Math.ceil(radius);

		for (int y = Math.max(0, cy - reach); y <= Math.min(height - 1, cy + reach); y++) {
			for (int x = Math.max(0, cx - reach); x <= Math.min(width - 1, cx + reach); x++) {
				if (Math.hypot(x - cx, y - cy) <= radius) {
					set(mask, marks, y * width + x, keep);
				}
			}
		}
	}

	private static void set(byte[] mask, byte[] marks, int at, boolean keep) {
		mask[at] = (byte) (keep ? 255 : 0);
		marks[at] = keep ? KEEP : AWAY;
	}

	/** Zusammenhängende Fläche ähnlicher Farbe ab der Stelle; radius begrenzt sie. */
	static void spread(int[] pixels, int width, int height, byte[] mask, byte[] marks, int cx, int cy, double radius, boolean keep, double tolerance) {
		double[] middle = new double[3];
		int count = 0;

		for (int y = Math.max(0, cy - 1); y <= Math.min(height - 1, cy + 1); y++) {
			for (int x = Math.max(0, cx - 1); x <= Math.min(width - 1, cx + 1); x++) {
				int pixel = pixels[y * width + x];
				middle[0] += pixel >> 16 & 255;
				middle[1] += pixel >> 8 & 255;
				middle[2] += pixel & 255;
				count++;
			}
		}

		boolean[] seen = new boolean[pixels.length];
		int[] open = new int[pixels.length];
		int size = 0;
		open[size++] = cy * width + cx;
		seen[cy * width + cx] = true;
		double most = tolerance * tolerance * 3;

		while (size > 0) {
			int at = open[--size];
			set(mask, marks, at, keep);

			for (int d = 0; d < 4; d++) {
				int x = at % width + (d == 0 ? 1 : d == 1 ? -1 : 0);
				int y = at / width + (d == 2 ? 1 : d == 3 ? -1 : 0);

				if (!inside(x, y, width, height) || seen[y * width + x] || Math.hypot(x - cx, y - cy) > radius) {
					continue;
				}

				int pixel = pixels[y * width + x];
				double r = (pixel >> 16 & 255) - middle[0] / count;
				double g = (pixel >> 8 & 255) - middle[1] / count;
				double b = (pixel & 255) - middle[2] / count;

				if (r * r + g * g + b * b <= most) {
					seen[y * width + x] = true;
					open[size++] = y * width + x;
				}
			}
		}
	}

	// ---- Ergebnis ----

	/** Das freigestellte Motiv, eng zugeschnitten; grounded heißt, es ragt unten aus dem Bild. */
	record Motif(BufferedImage image, boolean grounded) {
		double aspect() {
			return (double) image.getWidth() / image.getHeight();
		}
	}

	static BufferedImage argb(BufferedImage source, int width, int height) {
		BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = result.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(source, 0, 0, width, height, null);
		g.dispose();
		return result;
	}

	/** Höchstens so groß, dass die lange Seite most Pixel hat. */
	static BufferedImage limited(BufferedImage source, int most) {
		double scale = Math.min(1, (double) most / Math.max(source.getWidth(), source.getHeight()));
		return argb(source, Math.max(1, (int) Math.round(source.getWidth() * scale)), Math.max(1, (int) Math.round(source.getHeight() * scale)));
	}

	/** Schneidet aus; null, wenn nichts übrig bleibt. */
	static Motif motif(BufferedImage source, BufferedImage mask) {
		BufferedImage image = limited(source, 2048);
		int width = image.getWidth();
		int height = image.getHeight();
		int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
		float[] cover = cover(mask, width, height);
		int left = width;
		int top = height;
		int right = -1;
		int bottom = -1;

		for (int i = 0; i < cover.length; i++) {
			if (cover[i] > 0.1) {
				left = Math.min(left, i % width);
				right = Math.max(right, i % width);
				top = Math.min(top, i / width);
				bottom = Math.max(bottom, i / width);
			}
		}

		if (right - left < 2 || bottom - top < 2) {
			return null;
		}

		boolean grounded = bottom >= height - 1 - height / 50;
		bleed(pixels, cover, width, height);
		// Ein Pixel Luft rundherum, damit der Rand weich ausläuft.
		int w = right - left + 3;
		int h = bottom - top + 3;
		BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		double soft = Math.max(3, Math.min(w, h) * 0.05);

		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int px = Math.max(0, Math.min(width - 1, left + x - 1));
				int py = Math.max(0, Math.min(height - 1, top + y - 1));
				double alpha = x == 0 || y == 0 || x == w - 1 || y == h - 1 ? 0 : cover[py * width + px];
				// Wo das Foto das Motiv abschneidet, blendet es aus statt hart zu enden.
				alpha *= smooth(0, 1, (Math.min(Math.min(px, width - 1 - px), Math.min(py * 4, height - 1 - py)) + 0.5) / soft);
				result.setRGB(x, y, (int) Math.round(alpha * 255) << 24 | pixels[py * width + px] & 0xFFFFFF);
			}
		}

		return new Motif(result, grounded);
	}

	private static float[] cover(BufferedImage mask, int width, int height) {
		BufferedImage large = argb(mask, width, height);
		int[] pixels = large.getRGB(0, 0, width, height, null, 0, width);
		float[] cover = new float[pixels.length];

		for (int i = 0; i < pixels.length; i++) {
			cover[i] = (pixels[i] & 255) / 255f;
		}

		int radius = Math.max(1, Math.round((float) width / mask.getWidth() / 2));
		cover = blur(cover, width, height, radius);

		for (int i = 0; i < cover.length; i++) {
			// Leicht nach innen versetzt, sonst bleibt ein Saum vom Hintergrund stehen.
			cover[i] = (float) smooth(0.35, 0.95, cover[i]);
		}

		return cover;
	}

	/** Zieht die Farben des Motivs über den Rand hinaus, damit kein heller oder dunkler Saum bleibt. */
	private static void bleed(int[] pixels, float[] cover, int width, int height) {
		boolean[] known = new boolean[pixels.length];

		for (int i = 0; i < known.length; i++) {
			known[i] = cover[i] > 0.97;
		}

		int reach = Math.max(8, Math.max(width, height) / 90);

		for (int round = 0; round < reach; round++) {
			boolean[] before = known.clone();
			int[] old = pixels.clone();

			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) {
					if (before[y * width + x]) {
						continue;
					}

					int r = 0;
					int g = 0;
					int b = 0;
					int count = 0;

					for (int dy = -1; dy <= 1; dy++) {
						for (int dx = -1; dx <= 1; dx++) {
							if (inside(x + dx, y + dy, width, height) && before[(y + dy) * width + x + dx]) {
								int pixel = old[(y + dy) * width + x + dx];
								r += pixel >> 16 & 255;
								g += pixel >> 8 & 255;
								b += pixel & 255;
								count++;
							}
						}
					}

					if (count > 0) {
						pixels[y * width + x] = pixels[y * width + x] & 0xFF000000 | r / count << 16 | g / count << 8 | b / count;
						known[y * width + x] = true;
					}
				}
			}
		}
	}

	/** Weicher Himmel nur aus den Farben hinter dem Motiv, rundum ohne Naht. */
	static BufferedImage rest(BufferedImage source, BufferedImage mask, int width) {
		int w = 48;
		int h = 32;
		float[][] colors = shrink(limited(source, 384));
		int cw = (int) colors[0][0];
		int ch = (int) colors[0][1];
		float[] cover = mask == null ? new float[cw * ch] : cover(mask, cw, ch);
		double[][] grid = new double[w * h][3];

		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				double total = 0;
				double[] color = grid[y * w + x];

				for (int i = 0; i < cw * ch; i += 3) {
					double dx = ((i % cw + 0.5) / cw - (x + 0.5) / w) * 12;
					double dy = ((i / cw + 0.5) / ch - (y + 0.5) / h) * 12;
					double near = dx * dx + dy * dy + 0.6;
					double weight = Math.max(0, 1 - 1.4 * cover[i]) / (near * near * near) + 1e-12;
					total += weight;

					for (int k = 0; k < 3; k++) {
						color[k] += colors[i + 1][k] * weight;
					}
				}

				for (int k = 0; k < 3; k++) {
					color[k] /= total;
				}
			}
		}

		double[] middle = new double[3];

		for (int x = 0; x < w; x++) {
			for (int k = 0; k < 3; k++) {
				middle[k] += grid[x][k] / w;
			}
		}

		int height = width / 2;
		BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		java.util.Random random = new java.util.Random(5);

		for (int y = 0; y < height; y++) {
			double up = (y + 0.5) / height * 2;
			double v = up < 1 ? up : 2 - up;
			double pole = 1 - smooth(0, 0.45, v);

			for (int x = 0; x < width; x++) {
				double around = (x + 0.5) / width * 2;
				double u = around < 1 ? around : 2 - around;
				double gx = Math.max(0, Math.min(w - 1.001, u * w - 0.5));
				double gy = Math.max(0, Math.min(h - 1.001, v * h - 0.5));
				int ix = (int) gx;
				int iy = (int) gy;
				double fx = smooth(0, 1, gx - ix);
				double fy = smooth(0, 1, gy - iy);
				double grain = random.nextDouble() - 0.5;
				int rgb = 0xFF;

				for (int k = 0; k < 3; k++) {
					double upper = grid[iy * w + ix][k] * (1 - fx) + grid[iy * w + ix + 1][k] * fx;
					double lower = grid[(iy + 1) * w + ix][k] * (1 - fx) + grid[(iy + 1) * w + ix + 1][k] * fx;
					double value = (upper * (1 - fy) + lower * fy) * (1 - pole) + middle[k] * pole + grain;
					rgb = rgb << 8 | (int) Math.max(0, Math.min(255, Math.round(value)));
				}

				result.setRGB(x, y, rgb);
			}
		}

		return result;
	}

	/** Erste Zeile ist die Größe, danach die Farben. */
	private static float[][] shrink(BufferedImage image) {
		int width = image.getWidth();
		int height = image.getHeight();
		float[][] result = new float[width * height + 1][3];
		result[0][0] = width;
		result[0][1] = height;

		for (int i = 0; i < width * height; i++) {
			int pixel = image.getRGB(i % width, i / width);
			result[i + 1][0] = pixel >> 16 & 255;
			result[i + 1][1] = pixel >> 8 & 255;
			result[i + 1][2] = pixel & 255;
		}

		return result;
	}

	/** Unten das eine Panorama, zum Zenit hin immer mehr das andere. */
	static BufferedImage topped(BufferedImage below, BufferedImage above, int width) {
		int height = width / 2;
		BufferedImage low = argb(below, width, height);
		BufferedImage high = argb(above, width, height);

		for (int y = 0; y < height; y++) {
			double up = 90 - (y + 0.5) / height * 180;
			double part = smooth(12, 52, up);

			for (int x = 0; x < width && part > 0; x++) {
				low.setRGB(x, y, Controls.mix(low.getRGB(x, y), high.getRGB(x, y), part));
			}
		}

		return low;
	}
}
