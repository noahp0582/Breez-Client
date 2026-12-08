package breezeclient.breezeclient.client.input;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.world.InteractionHand;

/** Hand swings and digging the way the vanilla client does them. */
public final class Swing {
	private static long digTick = -1000;

	private Swing() {}

	/** An attack or dig swing. Servers only see it through the punch packet, so a hit without one looks like a hacked client. */
	public static void punch(LocalPlayer p) {
		p.swing(InteractionHand.MAIN_HAND, p.getMainHandItem().getAttackAnimation(), false);
		p.connection.send(ServerboundPunchPacket.INSTANCE);
	}

	/** The hand animation after using an item or a block; the server swings from the use packet itself. */
	public static void use(LocalPlayer p, InteractionHand hand) {
		p.swing(hand, p.getItemInHand(hand).getInteractAnimation(), false);
	}

	/**
	 * One tick of mining a block for a module, without holding the attack key (which the game only honours while its
	 * window has the mouse, so mining stopped whenever you tabbed out).
	 */
	public static void dig(Minecraft mc, LocalPlayer p, BlockPos pos, Direction face) {
		digTick = mc.level.getGameTime();
		if (mc.gameMode.continueDestroyBlock(pos, face)) punch(p);
	}

	/** True right after a module dug: vanilla's own attack handling must not cancel that dig this tick or the next. */
	public static boolean moduleDigging(Minecraft mc) {
		if (mc.level == null) return false;
		long since = mc.level.getGameTime() - digTick; // negative after joining a world whose clock is behind the last one
		return since >= 0 && since <= 1;
	}
}
