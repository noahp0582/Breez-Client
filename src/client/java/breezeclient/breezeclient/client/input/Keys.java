package breezeclient.breezeclient.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Pressing and releasing game key bindings on behalf of a module. {@link KeyMapping#setAll()} only re-syncs keyboard
 * bindings, so it leaves attack and use (mouse buttons by default) stuck down; this helper handles both kinds and the
 * "toggle attack / use" options, where every {@code setDown(true)} flips the state instead of setting it.
 */
public final class Keys {
	private Keys() {}

	/** Holds the binding down. Does nothing when it is already down, so toggle-style bindings are not flipped back off. */
	public static void press(KeyMapping k) {
		if (!k.isDown()) k.setDown(true);
	}

	/** Puts the binding back to what the hardware says: still down if you are physically holding that key or button. */
	public static void release(KeyMapping k) {
		Minecraft mc = Minecraft.getInstance();
		boolean physical = physicallyDown(mc, k);
		if (k.isDown() == physical) return;
		k.setDown(physical);
		if (k.isDown() != physical) k.setDown(true); // a toggle-style binding ignores setDown(false) and flips on a "press"
	}

	private static boolean physicallyDown(Minecraft mc, KeyMapping k) {
		if (mc.getWindow() == null) return false;
		InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(k);
		if (key == null || key.getValue() == InputConstants.UNKNOWN.getValue()) return false;
		if (key.getType() == InputConstants.Type.MOUSE) return mouseDown(mc, key.getValue());
		if (key.getType() == InputConstants.Type.KEYBOARD) return InputConstants.isKeyDown(key.getValue());
		return false;
	}

	// shortcut: only the three main buttons are tracked by the game; side buttons read as up, which only means a toggle may not restore them.
	private static boolean mouseDown(Minecraft mc, int button) {
		return switch (button) {
			case InputConstants.MOUSE_BUTTON_LEFT -> mc.mouseHandler.isLeftPressed();
			case InputConstants.MOUSE_BUTTON_RIGHT -> mc.mouseHandler.isRightPressed();
			case InputConstants.MOUSE_BUTTON_MIDDLE -> mc.mouseHandler.isMiddlePressed();
			default -> false;
		};
	}
}
