package de.gedxnken.styles;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.Window;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Fenster in feinerer Auflösung als der Rest des Spiels: Auf großen Bildschirmen passt mehr hinein, und die Schrift
 * bleibt trotzdem scharf, weil ein Punkt immer aus ganzen Bildpunkten besteht.
 */
abstract class Fine extends Screen {
	/** So viele Punkte sollen in der Höhe mindestens Platz haben. */
	private static final int WANTED = 500;

	/** Bildpunkte je Punkt, solange ein feines Fenster gezeichnet wird, sonst 0. */
	private static int drawing;

	/** Höhe des Streifens oben am Fenster, an dem man es ziehen kann. */
	private static final int GRIP = 36;
	/** Erst ab diesem Weg ist es ein Ziehen und kein Klick. */
	private static final int START = 4;
	/** So nah an der Mitte rastet das Fenster wieder ein. */
	private static final int SNAP = 7;
	/** So viel vom Fenster bleibt immer auf dem Bildschirm. */
	private static final int KEEP = 80;

	/** Fenster, das gerade gezeichnet wird und seinen Rahmen noch nicht gemeldet hat. */
	private static Fine open;

	private int[] frame;
	/** Beim Öffnen ist die Maustaste oft noch vom Klick davor gedrückt. */
	private boolean held = true;
	private boolean gripped;
	private boolean moving;
	private int gripX;
	private int gripY;
	private int startX;
	private int startY;

	private int fineWidth = -1;
	private int fineHeight = -1;

	Fine(Text title) {
		super(title);
	}

	/** Bildpunkte je Punkt. Unter 2 wird die Schrift zu klein zum Lesen. */
	static int unit(int guiScale, int screenHeight) {
		int unit = guiScale;

		while (unit > 2 && screenHeight / unit < WANTED) {
			unit--;
		}

		return Math.max(1, unit);
	}

	static int unit() {
		Window window = MinecraftClient.getInstance().getWindow();
		return drawing > 0 ? drawing : Math.max(1, window.getScaleFactor());
	}

	private static int own() {
		Window window = MinecraftClient.getInstance().getWindow();
		return unit(Math.max(1, window.getScaleFactor()), window.getFramebufferHeight());
	}

	private static float factor() {
		return own() / (float) Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());
	}

	@Override
	protected final void init() {
		// Das Spiel ruft init auch ohne neue Größe auf, dann ist schon umgerechnet.
		if (width != fineWidth || height != fineHeight) {
			fineWidth = width = Math.round(width / factor());
			fineHeight = height = Math.round(height / factor());
		}

		build();
	}

	/** Wie init, aber width und height zählen in feinen Punkten. */
	protected abstract void build();

	@Override
	public final void render(DrawContext context, int mouseX, int mouseY, float delta) {
		float factor = factor();
		int x = (int) (mouseX / factor);
		int y = (int) (mouseY / factor);
		drag(x, y);
		context.getMatrices().pushMatrix();
		context.getMatrices().scale(factor);
		context.getMatrices().translate(shiftX(), shiftY());
		drawing = own();
		open = this;

		try {
			draw(context, x - shiftX(), y - shiftY(), delta);
		} finally {
			drawing = 0;
			open = null;
			context.getMatrices().popMatrix();
		}
	}

	/** Meldet den Rahmen des Fensters; nur der erste zählt, kleinere liegen darin. */
	static void window(int left, int top, int right, int bottom) {
		if (open != null) {
			open.frame = new int[] {left, top, right, bottom};
			open = null;
		}
	}

	private int shiftX() {
		return frame == null ? 0 : Math.max(KEEP - frame[2], Math.min(width - KEEP - frame[0], StyleConfig.get().menuX));
	}

	/** Der Streifen zum Anfassen darf oben und unten nicht verschwinden. */
	private int shiftY() {
		return frame == null ? 0 : Math.max(-frame[1], Math.min(height - GRIP - frame[1], StyleConfig.get().menuY));
	}

	private static boolean pressed() {
		return GLFW.glfwGetMouseButton(MinecraftClient.getInstance().getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
	}

	private void drag(int x, int y) {
		boolean down = pressed();
		StyleConfig config = StyleConfig.get();

		if (down && !held && frame != null) {
			int insideX = x - shiftX();
			int insideY = y - shiftY();
			gripped = insideX >= frame[0] && insideX < frame[2] && insideY >= frame[1] && insideY < frame[1] + GRIP
					&& children().stream().noneMatch(child -> child.isMouseOver(insideX, insideY));
			gripX = x;
			gripY = y;
			startX = shiftX();
			startY = shiftY();
		} else if (!down) {
			if (moving) {
				config.save();
			}

			gripped = false;
			moving = false;
		}

		held = down;

		if (gripped && (moving || Math.hypot(x - gripX, y - gripY) >= START)) {
			moving = true;
			config.menuX = snap(startX + x - gripX);
			config.menuY = snap(startY + y - gripY);
		}
	}

	private static int snap(int shift) {
		return Math.abs(shift) < SNAP ? 0 : shift;
	}

	/** Muss am Ende super.draw aufrufen, das zeichnet die Eingabefelder. */
	protected void draw(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
	}

	private Click fine(Click click) {
		float factor = factor();
		return new Click(click.comp_4798() / factor - shiftX(), click.comp_4799() / factor - shiftY(), click.comp_4800());
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		return super.mouseClicked(fine(click), doubled);
	}

	@Override
	public boolean mouseReleased(Click click) {
		return super.mouseReleased(fine(click));
	}

	@Override
	public boolean mouseDragged(Click click, double x, double y) {
		return super.mouseDragged(fine(click), x / factor(), y / factor());
	}
}
