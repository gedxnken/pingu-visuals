package de.gedxnken.styles;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import java.util.function.Consumer;

import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Kleiner Software-Renderer für die Vorschau: dieselben Netze wie im Spiel, nur in ein Bild gezeichnet. */
final class Raster {
	private static final float NEAR = 0.05f;

	final int width;
	final int height;
	/** Drei Werte (0..1) pro Pixel. */
	final float[] color;
	private final float[] depth;
	private Matrix4f view = new Matrix4f();
	/** Bild für Netze mit Bildstellen oder null. */
	private BufferedImage texture;
	private int[] pixels;

	Raster(int width, int height) {
		this.width = width;
		this.height = height;
		color = new float[width * height * 3];
		depth = new float[width * height];
	}

	/** Farbverlauf von oben nach unten, Tiefe geleert. */
	void clear(int top, int bottom) {
		Arrays.fill(depth, Float.MAX_VALUE);

		for (int y = 0; y < height; y++) {
			float part = (float) y / height;

			for (int channel = 0; channel < 3; channel++) {
				int shift = 16 - channel * 8;
				float value = ((top >> shift & 255) * (1 - part) + (bottom >> shift & 255) * part) / 255;

				for (int x = 0; x < width; x++) {
					color[(y * width + x) * 3 + channel] = value;
				}
			}
		}
	}

	/** Kamera im Ursprung; Winkel in Grad, positive Neigung schaut nach unten. */
	void camera(double fov, double pitch, double yaw) {
		view = new Matrix4f().perspective((float) Math.toRadians(fov), (float) width / height, NEAR, 500)
				.rotateX((float) Math.toRadians(pitch)).rotateY((float) Math.toRadians(yaw));
	}

	/** Alles danach Gezeichnete nimmt dieses Bild, null schaltet es ab. */
	void texture(BufferedImage image) {
		texture = image;
		pixels = image == null ? null : ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
	}

	/** Harte Pixel statt weicher Übergänge. */
	boolean pixelated;

	/** Farbe im Bild, weich zwischen den vier nächsten Pixeln. */
	private void sample(float u, float v, float[] result) {
		int w = texture.getWidth();
		int h = texture.getHeight();
		float x = Math.max(0, Math.min(w - 1.001f, u * w - 0.5f));
		float y = Math.max(0, Math.min(h - 1.001f, v * h - 0.5f));

		if (pixelated) {
			x = Math.min(w - 1.001f, (int) (u * w));
			y = Math.min(h - 1.001f, (int) (v * h));
			x = (int) x;
			y = (int) y;
		}

		int left = (int) x;
		int top = (int) y;
		int a = pixels[top * w + left];
		int b = pixels[top * w + left + 1];
		int c = pixels[(top + 1) * w + left];
		int d = pixels[(top + 1) * w + left + 1];

		for (int k = 0; k < 4; k++) {
			int shift = 24 - k * 8;
			float upper = (a >>> shift & 255) + ((b >>> shift & 255) - (a >>> shift & 255)) * (x - left);
			float lower = (c >>> shift & 255) + ((d >>> shift & 255) - (c >>> shift & 255)) * (x - left);
			result[k] = (upper + (lower - upper) * (y - top)) / 255;
		}
	}

	void solid(Consumer<Mesh> mesh) {
		mesh.accept(new Quads(false, true));
	}

	/** Durchscheinend: verdeckt nichts, was danach kommt. */
	void flat(Consumer<Mesh> mesh) {
		Quads quads = new Quads(false, true);
		quads.writes = false;
		mesh.accept(quads);
	}

	void glow(Consumer<Mesh> mesh) {
		mesh.accept(new Quads(true, true));
	}

	/** Für den Himmel: ohne Tiefentest. */
	void sky(boolean additive, Consumer<Mesh> mesh) {
		mesh.accept(new Quads(additive, false));
	}

	int argb(int x, int y) {
		int i = (y * width + x) * 3;
		return 0xFF000000 | channel(color[i]) << 16 | channel(color[i + 1]) << 8 | channel(color[i + 2]);
	}

	private static int channel(float value) {
		return Math.max(0, Math.min(255, (int) (value * 255)));
	}

	void set(int x, int y, double red, double green, double blue) {
		int i = (y * width + x) * 3;
		color[i] = (float) red;
		color[i + 1] = (float) green;
		color[i + 2] = (float) blue;
	}

	/** Umrandet alles, was näher als limit ist, mit demselben Verfahren wie die Shader im Spiel. */
	void outline(PostEffects.Edge edge, float limit, int rgb) {
		int reach = edge.reach();
		int[] across = new int[width * height];

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int distance = 0;

				while (distance <= reach && !(x >= distance && depth[y * width + x - distance] < limit
						|| x + distance < width && depth[y * width + x + distance] < limit)) {
					distance++;
				}

				across[y * width + x] = distance;
			}
		}

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				double nearest = 1000;

				for (int row = Math.max(0, y - reach); row <= Math.min(height - 1, y + reach); row++) {
					int distance = across[row * width + x];

					if (distance <= reach) {
						nearest = Math.min(nearest, Math.sqrt(distance * distance + (row - y) * (row - y)));
					}
				}

				double alpha = edge.alpha(nearest);

				for (int channel = 0; channel < 3 && alpha > 0; channel++) {
					int i = (y * width + x) * 3 + channel;
					color[i] += (float) (((rgb >> 16 - channel * 8 & 255) / 255.0 - color[i]) * alpha);
				}
			}
		}
	}

	/** Schickt das fertige Bild durch einen Farbfilter. */
	void grade(PostEffects.Grade grade) {
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int rgb = grade.apply(argb(x, y));
				set(x, y, (rgb >> 16 & 255) / 255.0, (rgb >> 8 & 255) / 255.0, (rgb & 255) / 255.0);
			}
		}
	}

	/** Sammelt vier Eckpunkte und zeichnet sie als zwei Dreiecke. */
	private final class Quads implements Mesh {
		private final boolean additive;
		private final boolean tested;
		boolean writes = true;
		/** Je Ecke x, y, w und Farbe als a, r, g, b. */
		private final float[][] corners = new float[4][];
		private final float[] texel = new float[4];
		private int count;

		Quads(boolean additive, boolean tested) {
			this.additive = additive;
			this.tested = tested;
		}

		@Override
		public void add(float x, float y, float z, int argb) {
			add(x, y, z, argb, 0, 0);
		}

		@Override
		public void add(float x, float y, float z, int argb, float u, float v) {
			Vector4f point = view.transform(new Vector4f(x, y, z, 1));
			corners[count++] = new float[] {point.x, point.y, point.w, (argb >>> 24) / 255f, (argb >> 16 & 255) / 255f,
					(argb >> 8 & 255) / 255f, (argb & 255) / 255f, u, v};

			if (count == 4) {
				count = 0;

				if (corners[0][3] + corners[1][3] + corners[2][3] + corners[3][3] > 0) {
					clip(corners[0], corners[1], corners[2]);
					clip(corners[0], corners[2], corners[3]);
				}
			}
		}

		/** Schneidet ab, was hinter der Kamera liegt. */
		private void clip(float[]... triangle) {
			float[][] kept = new float[4][];
			int size = 0;

			for (int i = 0; i < 3; i++) {
				float[] a = triangle[i];
				float[] b = triangle[(i + 1) % 3];

				if (a[2] > NEAR) {
					kept[size++] = a;
				}

				if (a[2] > NEAR != b[2] > NEAR) {
					float part = (NEAR - a[2]) / (b[2] - a[2]);
					float[] cut = new float[a.length];

					for (int k = 0; k < cut.length; k++) {
						cut[k] = a[k] + (b[k] - a[k]) * part;
					}

					kept[size++] = cut;
				}
			}

			for (int i = 2; i < size; i++) {
				fill(kept[0], kept[i - 1], kept[i]);
			}
		}

		private float screenX(float[] point) {
			return (point[0] / point[2] * 0.5f + 0.5f) * width;
		}

		private float screenY(float[] point) {
			return (0.5f - point[1] / point[2] * 0.5f) * height;
		}

		private void fill(float[] a, float[] b, float[] c) {
			float ax = screenX(a);
			float ay = screenY(a);
			float bx = screenX(b) - ax;
			float by = screenY(b) - ay;
			float cx = screenX(c) - ax;
			float cy = screenY(c) - ay;
			float area = bx * cy - cx * by;

			if (Math.abs(area) < 1e-6f) {
				return;
			}

			int left = (int) Math.max(0, Math.floor(ax + Math.min(0, Math.min(bx, cx))));
			int right = (int) Math.min(width - 1, Math.ceil(ax + Math.max(0, Math.max(bx, cx))));
			int top = (int) Math.max(0, Math.floor(ay + Math.min(0, Math.min(by, cy))));
			int bottom = (int) Math.min(height - 1, Math.ceil(ay + Math.max(0, Math.max(by, cy))));

			for (int y = top; y <= bottom; y++) {
				for (int x = left; x <= right; x++) {
					float px = x + 0.5f - ax;
					float py = y + 0.5f - ay;
					float wb = (px * cy - cx * py) / area;
					float wc = (bx * py - px * by) / area;
					float wa = 1 - wb - wc;

					// Auf der gemeinsamen Kante zweier Dreiecke nur einmal malen.
					if (wa < 0 || wb < 0 || wc < 0 || wa == 0 && area > 0) {
						continue;
					}

					wa /= a[2];
					wb /= b[2];
					wc /= c[2];
					float distance = 1 / (wa + wb + wc);
					int pixel = y * width + x;

					if (tested && distance > depth[pixel] * 1.0005f) {
						continue;
					}

					float alpha = (wa * a[3] + wb * b[3] + wc * c[3]) * distance;

					if (texture != null) {
						sample((wa * a[7] + wb * b[7] + wc * c[7]) * distance, (wa * a[8] + wb * b[8] + wc * c[8]) * distance, texel);
						alpha *= texel[0];

						if (alpha <= 0) {
							continue;
						}
					}

					float keep = additive ? 1 : 1 - alpha;

					for (int k = 0; k < 3; k++) {
						float value = (wa * a[4 + k] + wb * b[4 + k] + wc * c[4 + k]) * distance * (texture == null ? 1 : texel[1 + k]);
						color[pixel * 3 + k] = Math.min(1, color[pixel * 3 + k] * keep + value * alpha);
					}

					if (tested && !additive && writes) {
						depth[pixel] = distance;
					}
				}
			}
		}
	}
}
