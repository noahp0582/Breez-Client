package breezeclient.breezeclient.client.gui;

/** Base of every GUI element. Parents call {@link #layout} each frame, then render / forward input. */
public abstract class Widget {
	public int x, y, w, h;

	/** Currently focused text-like widget (receives key presses and typed characters). */
	private static Widget focus;
	/** Tooltip requested during this frame, drawn last by the screen. */
	public static String pendingTooltip;

	/** A widget that just grew (an opened picker) asks its window to scroll it into view; the window clears this once done. */
	public static Widget reveal;

	/**
	 * The button of a click as widgets count them: 0 left, 1 right, 2 middle, 3+ side buttons. The game now numbers them
	 * the SDL way (1 left, 2 middle, 3 right).
	 */
	public static int button(net.minecraft.client.input.MouseButtonEvent e) {
		int b = e.button();
		return switch (b) {
			case 1 -> 0;
			case 2 -> 2;
			case 3 -> 1;
			default -> b - 1;
		};
	}

	public static Widget focused() { return focus; }

	public static void setFocus(Widget wd) { focus = wd; }

	public static void clearFocus() { focus = null; }

	/** Positions the widget and returns the height it needs. */
	public int layout(Gfx g, int x, int y, int w) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = height(g, w);
		return h;
	}

	protected int height(Gfx g, int w) { return 13; }

	public abstract void render(Gfx g, int mx, int my);

	public boolean click(int mx, int my, int button) { return false; }

	public void drag(int mx, int my) {}

	public void release(int mx, int my) {}

	public boolean scroll(int mx, int my, double amount) { return false; }

	public boolean key(int key, int mods) { return false; }

	public boolean typed(int codepoint) { return false; }

	public boolean hit(int mx, int my) { return mx >= x && mx < x + w && my >= y && my < y + h; }

	/** Called when the screen closes. */
	public void closed() {}
}
