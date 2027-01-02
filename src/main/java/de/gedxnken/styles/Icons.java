package de.gedxnken.styles;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * Strich-Icons auf einem Raster von 24 mal 24. Befehle: M, L, C, Z wie in SVG, O Kreis (x y r),
 * F gefüllte Fläche, E Ellipse (x y rx ry), R Rechteck (x y b h Rundung), D gefüllter Punkt (x y r).
 */
final class Icons {
	private static final Map<String, String> PATHS = new HashMap<>();

	static {
		add("grid", "R 4 4 6 6 1.5 R 14 4 6 6 1.5 R 4 14 6 6 1.5 R 14 14 6 6 1.5");
		add("pen", "M 4 20 L 5 15 L 16 4 L 20 8 L 9 19 Z M 13 7 L 17 11");
		add("eye", "M 2.5 12 C 6.5 5 17.5 5 21.5 12 C 17.5 19 6.5 19 2.5 12 Z O 12 12 3");
		add("scissors", "O 6.5 6.5 2.8 O 6.5 17.5 2.8 M 8.8 8.2 L 20 17.5 M 8.8 15.8 L 20 6.5");
		add("wand", "M 4 20 L 14.5 9.5 M 17 3 L 17 7 M 15 5 L 19 5 M 20 10 L 20 13 M 18.5 11.5 L 21.5 11.5 M 10 4 L 10 6.5 M 8.8 5.2 L 11.2 5.2");
		add("swap", "M 4 8.5 L 19 8.5 M 15.5 5 L 19 8.5 L 15.5 12 M 20 15.5 L 5 15.5 M 8.5 12 L 5 15.5 L 8.5 19");
		add("eraser", "M 3.5 14.5 L 13 5 L 20 12 L 12.5 19.5 L 8.5 19.5 Z M 8 10 L 15 17 M 12.5 19.5 L 20.5 19.5");
		add("bucket", "M 4 12 L 11 5 L 18 12 L 11 19 Z M 11 5 L 8.5 2.5 M 4.5 12.5 L 17.5 12.5 D 20 18 2");
		add("pipette", "M 4 20 L 5 16 L 13 8 L 16 11 L 8 19 Z M 11.5 6.5 L 17.5 12.5 M 14.5 9.5 L 19 5");
		add("mirror", "M 12 3 L 12 21 M 8.5 7 L 3.5 17 L 8.5 17 Z M 15.5 7 L 20.5 17 L 15.5 17 Z");
		add("mirror4", "M 12 3 L 12 21 M 3 12 L 21 12 D 7 7 2 D 17 7 2 D 7 17 2 D 17 17 2");
		add("undo", "M 9 4.5 L 4.5 9 L 9 13.5 M 4.5 9 L 14 9 C 21.5 9 21.5 19.5 14 19.5 L 9 19.5");
		add("redo", "M 15 4.5 L 19.5 9 L 15 13.5 M 19.5 9 L 10 9 C 2.5 9 2.5 19.5 10 19.5 L 15 19.5");
		add("trash", "M 4 6.5 L 20 6.5 M 9 6 L 9.5 3.5 L 14.5 3.5 L 15 6 M 6 7 L 7 20.5 L 17 20.5 L 18 7 M 10.2 11 L 10.5 16.5 M 13.8 11 L 13.5 16.5");
		add("heart", "M 12 20 C 5 15 3 11.5 3 8.5 C 3 4.5 9 3 12 7.5 C 15 3 21 4.5 21 8.5 C 21 11.5 19 15 12 20 Z");
		add("heartfull", "M 12 20 C 5 15 3 11.5 3 8.5 C 3 4.5 9 3 12 7.5 C 15 3 21 4.5 21 8.5 C 21 11.5 19 15 12 20 Z F");
		add("dice", "R 4 4 16 16 3 D 8.5 8.5 1.5 D 15.5 15.5 1.5 D 15.5 8.5 1.5 D 8.5 15.5 1.5 D 12 12 1.5");
		add("moon", "M 20 14.2 C 14 16.5 7.5 11 9.8 4 C 5.5 5.3 3.5 8.5 3.5 12 C 3.5 16.8 7.3 20.5 12 20.5 "
				+ "C 15.7 20.5 18.9 18 20 14.2 Z");
		add("cube", "M 12 3 L 20 7.5 L 20 16.5 L 12 21 L 4 16.5 L 4 7.5 Z M 4 7.5 L 12 12 L 20 7.5 M 12 12 L 12 21");
		add("user", "O 12 8 4 M 4.5 20.5 C 5 16 8 14.5 12 14.5 C 16 14.5 19 16 19.5 20.5");
		add("sword", "M 20 4 L 19.5 8.5 L 11 17 L 7 13 L 15.5 4.5 Z M 5 12 L 12 19 M 8 16 L 4 20");
		add("bag", "M 5 8 L 19 8 L 20 20.5 L 4 20.5 Z M 8.5 8 C 8.5 2.5 15.5 2.5 15.5 8");
		add("keyboard", "R 2.5 6 19 12 2 D 7 10 1.1 D 12 10 1.1 D 17 10 1.1 M 8 14.5 L 16 14.5");
		add("palette", "O 12 12 9 D 7.8 11 1.5 D 11 7.3 1.5 D 15.8 8.8 1.5 D 15 15.5 2.2");
		add("image", "R 3.5 4.5 17 15 2 D 8.5 9.5 1.6 M 4 17 L 9.5 12.5 L 13 15.5 L 16 13 L 20 16.5");
		add("folder", "M 3.5 5.5 L 9.5 5.5 L 11.5 8.5 L 20.5 8.5 L 20.5 19 L 3.5 19 Z");
		add("music", "O 7 17.5 2.5 O 17 15.5 2.5 M 9.5 17.5 L 9.5 6 L 19.5 4 L 19.5 15.5");
		add("next", "M 5 5 L 14 12 L 5 19 Z M 18.5 5 L 18.5 19");
		add("previous", "M 19 5 L 10 12 L 19 19 Z M 5.5 5 L 5.5 19");
		add("pause", "M 8.5 5 L 8.5 19 M 15.5 5 L 15.5 19");
		add("back", "M 14.5 5 L 7.5 12 L 14.5 19");
		add("globe", "O 12 12 9 M 3 12 L 21 12 E 12 12 4 9");
		add("play", "M 8 5 L 19 12 L 8 19 Z");
		add("gauge", "M 3.5 17.5 C 3.5 9.5 7.5 5.5 12 5.5 C 16.5 5.5 20.5 9.5 20.5 17.5 M 12 17 L 16 10.5");
		add("signal", "M 5 20 L 5 15.5 M 12 20 L 12 10.5 M 19 20 L 19 4.5");
		add("clock", "O 12 12 8.5 M 12 7 L 12 12 L 15.5 14");
		add("aurora", "M 4 18 C 7 14 9 21 12 17 C 15 13 17 19 20 15 M 6 13 L 6 6 M 10 14 L 10 3.5 M 14 11 L 14 5 "
				+ "M 18 12 L 18 7");
		add("sun", "O 12 12 4 M 12 2.5 L 12 5 M 12 19 L 12 21.5 M 2.5 12 L 5 12 M 19 12 L 21.5 12 M 5.3 5.3 L 7 7 "
				+ "M 17 17 L 18.7 18.7 M 18.7 5.3 L 17 7 M 7 17 L 5.3 18.7");
		add("star", "M 15 3.5 L 16.5 7.5 L 20.5 9 L 16.5 10.5 L 15 14.5 L 13.5 10.5 L 9.5 9 L 13.5 7.5 Z M 9 15 L 4 20 "
				+ "M 13 17.5 L 10.5 20 M 6.5 11 L 4 13.5");
		add("planet", "O 12 12 5 M 7.4 14.2 C 2 18 2 20 8 17.5 C 14 15 22 9 21 6.5 C 20.5 5 18 6 16.4 7");
		add("drop", "M 12 3.5 C 16 9 18 11.5 18 14.5 C 18 18 15.3 20.5 12 20.5 C 8.7 20.5 6 18 6 14.5 "
				+ "C 6 11.5 8 9 12 3.5 Z");
		add("sliders", "M 4 8 L 20 8 M 4 16 L 20 16 D 9 8 2.6 D 15 16 2.6");
		add("voxels", "R 3.5 12 8 8 1 R 13 4.5 7 7 1 R 15.5 15.5 4.5 4.5 0.8");
		add("hash", "M 4 9 L 20 9 M 4 15 L 20 15 M 9 4 L 9 20 M 15 4 L 15 20");
		add("rain", "M 7 4 L 5.5 9 M 13 3 L 11.5 8 M 19 5 L 17.5 10 M 9 13 L 7.5 18 M 16 14 L 14.5 19");
		add("frame", "M 4 9 L 4 4 L 9 4 M 15 4 L 20 4 L 20 9 M 20 15 L 20 20 L 15 20 M 9 20 L 4 20 L 4 15");
		add("layers", "M 12 3 L 21 8 L 12 13 L 3 8 Z M 3.5 12.5 L 12 17 L 20.5 12.5 M 3.5 16.8 L 12 21.3 L 20.5 16.8");
		add("monitor", "R 3 4 18 12.5 2 M 8.5 20.5 L 15.5 20.5 M 12 16.5 L 12 20.5");
		add("move", "M 12 3 L 12 21 M 3 12 L 21 12 M 9.5 5.5 L 12 3 L 14.5 5.5 M 9.5 18.5 L 12 21 L 14.5 18.5 "
				+ "M 5.5 9.5 L 3 12 L 5.5 14.5 M 18.5 9.5 L 21 12 L 18.5 14.5");
		add("armor", "M 8 4 L 3.5 6.5 L 5 11 L 7 10.5 L 7 20 L 17 20 L 17 10.5 L 19 11 L 20.5 6.5 L 16 4 C 15 7 9 7 8 4 Z");
		add("totem", "R 8 3 8 7 2 M 4 13 L 8 12.5 L 16 12.5 L 20 13 M 9 12.5 L 9.5 20.5 L 14.5 20.5 L 15 12.5 D 10.5 6.5 0.9 "
				+ "D 13.5 6.5 0.9");
		add("pin", "M 12 21 C 7.5 16 5.5 13 5.5 9.8 C 5.5 6 8.5 3.2 12 3.2 C 15.5 3.2 18.5 6 18.5 9.8 C 18.5 13 16.5 16 12 21 Z "
				+ "O 12 9.8 2.3");
		add("flame", "M 12 3 C 13 8 18.5 9.5 18.5 14.5 C 18.5 18.5 15.5 21 12 21 C 8.5 21 5.5 18.5 5.5 14.5 "
				+ "C 5.5 12 7 10.5 8 9 C 8.5 11 9.5 11.5 10.5 11.5 C 11.5 9 10.5 6 12 3 Z");
		add("warning", "M 12 3.5 L 21 19.5 L 3 19.5 Z M 12 9.5 L 12 14 D 12 16.8 1.1");
		add("arrow", "M 12 20 L 12 4.5 M 5.5 11 L 12 4.5 L 18.5 11");
		add("mask", "M 4 5 C 9 7 15 7 20 5 C 20.5 13 18 19 12 20.5 C 6 19 3.5 13 4 5 Z D 9 11 1.4 D 15 11 1.4 M 9 15.5 C 11 17 13 17 15 15.5");
		add("stretch", "R 7.5 6 9 12 1.5 M 4.5 9 L 1.8 12 L 4.5 15 M 19.5 9 L 22.2 12 L 19.5 15");
		add("letter", "M 5 19 L 11 5 L 17 19 M 7.3 14 L 14.7 14 M 17.5 19 L 21 19");
		add("hitbox", "M 4 8 L 12 4 L 20 8 L 20 17 L 12 21 L 4 17 Z M 4 8 L 12 12 L 20 8 M 12 12 L 12 21");
		add("close", "M 5 5 L 19 19 M 19 5 L 5 19");
		add("leave", "M 10 4 L 4.5 4 L 4.5 20 L 10 20 M 9.5 12 L 20 12 M 15.5 7.5 L 20 12 L 15.5 16.5");
		add("target", "O 12 12 7 M 12 2.5 L 12 7 M 12 17 L 12 21.5 M 2.5 12 L 7 12 M 17 12 L 21.5 12 D 12 12 1.6");
		add("tag", "M 3 7 L 21 7 L 21 17 L 3 17 Z M 7 13.8 L 7 10.2 M 10.5 13.8 L 10.5 10.2 M 14 12 L 17.5 12");
		add("camera", "M 3 7 L 15 7 L 15 17 L 3 17 Z M 15 11 L 21 8 L 21 16 L 15 13");
		add("crosshair", "M 12 3 L 12 8.5 M 12 15.5 L 12 21 M 3 12 L 8.5 12 M 15.5 12 L 21 12 O 12 12 1");
		add("chat", "M 4 5 L 20 5 L 20 16 L 11 16 L 7 20 L 7 16 L 4 16 Z M 8 9 L 16 9 M 8 12 L 13 12");
		add("totempose", "O 9 6 2.5 M 9 10 L 9 16 M 9 16 L 6 21 M 9 16 L 12 21 M 9 11.5 L 16 9 M 16 5.5 L 19.5 5.5 L 19.5 10 L 16 10 Z");
		add("boost", "M 13 2.5 L 5 13.5 L 11 13.5 L 10 21.5 L 19 9.5 L 12.5 9.5 Z");
		add("mute", "M 3.5 9.5 L 7 9.5 L 11.5 5.5 L 11.5 18.5 L 7 14.5 L 3.5 14.5 Z M 15.5 9.5 L 20.5 14.5 M 20.5 9.5 L 15.5 14.5");
		add("ghost", "M 5 20.5 L 5 11 C 5 2 19 2 19 11 L 19 20.5 L 16.6 18 L 14.3 20.5 L 12 18 L 9.7 20.5 L 7.4 18 Z D 9.3 10.5 1.4 D 14.7 10.5 1.4");
		add("burst", "M 12 2.5 L 12 7 M 12 17 L 12 21.5 M 2.5 12 L 7 12 M 17 12 L 21.5 12 D 5.5 5.5 1.5 D 18.5 5.5 1.5 D 5.5 18.5 1.5 D 18.5 18.5 1.5 O 12 12 2");
		add("wing", "M 4 20 C 3 12 7 5 20.5 4 C 20 7 18.5 8.5 16.5 9.3 C 16.5 11.5 15 13 12.8 13.4 C 12.5 15.5 11 16.8 8.8 17 C 7.5 17.2 5.5 18 4 20 Z "
				+ "M 7 14.5 C 9 11 12 8.5 15.5 7.5");
		add("wings", "M 12 8 C 9.5 4.5 6 3.8 2.5 4.5 C 2.8 11 5 16.5 9 19.5 C 10.5 16.5 11.5 12 12 8 C 12.5 12 13.5 16.5 15 19.5 "
				+ "C 19 16.5 21.2 11 21.5 4.5 C 18 3.8 14.5 4.5 12 8 Z");
		add("halo", "E 12 5.5 7 2.5 O 12 15.5 5");
		add("backpack", "M 6 9.5 C 6 4.5 18 4.5 18 9.5 L 18 20.5 L 6 20.5 Z M 9 5.5 C 9 2.3 15 2.3 15 5.5 "
				+ "M 9 20 L 9 14 L 15 14 L 15 20");
		add("swap", "M 5 8 L 19 8 L 15.5 4.5 M 19 16 L 5 16 L 8.5 19.5");
		add("trail", "M 3 9 C 7 5 9 13 13.5 9 M 3 15 C 7 11 9 19 13.5 15 O 18 12 2.8");
		add("orbs", "O 12 12 3.2 D 4.5 9 2 D 19 7.5 2 D 13.5 20 2");
		add("jump", "E 12 16 9 4.5 E 12 16 4 1.8 M 12 11 L 12 3 M 9 6 L 12 3 L 15 6");
		add("land", "E 12 16 9 4.5 E 12 16 4 1.8 M 12 3 L 12 11 M 9 8 L 12 11 L 15 8");
		add("outline", "M 8 3.5 L 4 3.5 L 4 7.5 M 16 3.5 L 20 3.5 L 20 7.5 M 4 16.5 L 4 20.5 L 8 20.5 "
				+ "M 20 16.5 L 20 20.5 L 16 20.5 O 12 9.5 2.5 M 7.5 17 C 8 13.5 16 13.5 16.5 17");
		add("spark", "M 12 3 L 12 8 M 12 16 L 12 21 M 3 12 L 8 12 M 16 12 L 21 12 M 5.8 5.8 L 8.8 8.8 "
				+ "M 15.2 15.2 L 18.2 18.2 M 18.2 5.8 L 15.2 8.8 M 8.8 15.2 L 5.8 18.2");
		add("knife", "M 12 12 L 19.5 3.5 L 19 9 L 14.5 14.5 Z M 12 12 L 4 17.5 M 14.5 14.5 L 9.5 21");
		add("lock", "R 5 10.5 14 10 2 M 8 10.5 L 8 8 C 8 2.8 16 2.8 16 8 L 16 10.5");
		add("search", "O 10.5 10.5 6 M 15 15 L 20 20");
		add("menu", "M 4 7 L 20 7 M 4 12 L 20 12 M 4 17 L 20 17");
		add("power", "M 12 3.5 L 12 11 M 7 6.5 C 2 10.5 4 20 12 20 C 20 20 22 10.5 17 6.5");
		add("chest", "R 3.5 6 17 13 2 M 3.5 11 L 20.5 11 M 12 9.5 L 12 13.5");
		add("chevron", "M 9 5 L 16 12 L 9 19");
	}

	private Icons() {
	}

	private static void add(String name, String path) {
		PATHS.put(name, path);
	}

	/** Weißes Icon auf durchsichtigem Grund, wird beim Zeichnen eingefärbt. */
	static BufferedImage render(String name, int size) {
		BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		g.scale(size / 24.0, size / 24.0);
		g.setColor(Color.WHITE);
		g.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

		String[] tokens = PATHS.get(name).split(" ");
		Path2D path = new Path2D.Double();

		for (int i = 0; i < tokens.length;) {
			String command = tokens[i++];
			double[] v = new double[6];
			int count = 0;

			while (i < tokens.length && !Character.isLetter(tokens[i].charAt(0))) {
				v[count++] = Double.parseDouble(tokens[i++]);
			}

			switch (command) {
				case "M" -> path.moveTo(v[0], v[1]);
				case "L" -> path.lineTo(v[0], v[1]);
				case "C" -> path.curveTo(v[0], v[1], v[2], v[3], v[4], v[5]);
				case "Z" -> path.closePath();
				case "F" -> g.fill(path);
				case "O" -> g.draw(new Ellipse2D.Double(v[0] - v[2], v[1] - v[2], 2 * v[2], 2 * v[2]));
				case "E" -> g.draw(new Ellipse2D.Double(v[0] - v[2], v[1] - v[3], 2 * v[2], 2 * v[3]));
				case "D" -> g.fill(new Ellipse2D.Double(v[0] - v[2], v[1] - v[2], 2 * v[2], 2 * v[2]));
				case "R" -> g.draw(new RoundRectangle2D.Double(v[0], v[1], v[2], v[3], 2 * v[4], 2 * v[4]));
				default -> throw new IllegalArgumentException(name + ": " + command);
			}
		}

		g.draw(path);
		g.dispose();
		return image;
	}
}
