package breezeclient.breezeclient.client.modules;

import breezeclient.breezeclient.client.gui.Toasts;
import breezeclient.breezeclient.client.mixin.GameRendererAccessor;
import breezeclient.breezeclient.core.Category;
import breezeclient.breezeclient.core.Module;
import breezeclient.breezeclient.core.settings.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Motion blur by blending each frame with the previous one, as a post-processing effect (shader and chain files live in
 * this mod's assets). The strength is a preset 1-5 because the blend factor is baked into one chain per preset.
 * The game rebuilds its list of post effects every frame; {@link #request} adds ours to it.
 */
public class MotionBlur extends Module {
	private static final String NAMESPACE = "breez-client";
	private static MotionBlur instance;

	private final NumberSetting strength = add(new NumberSetting("Strength", 3, 1, 5), "General", "1 = light trails, 5 = heavy smear. Higher frame rates need a higher setting to look the same.");

	public MotionBlur() {
		super("MotionBlur", Category.RENDER);
		instance = this;
	}

	private Identifier wanted() {
		return Identifier.fromNamespaceAndPath(NAMESPACE, "motion_blur_" + Math.max(1, Math.min(5, strength.asInt())));
	}

	/** Called after the game has built this frame's list of post effects. */
	public static void request(List<Identifier> effects) {
		MotionBlur m = instance;
		Minecraft mc = Minecraft.getInstance();
		if (m != null && m.enabled() && mc.level != null) effects.add(m.wanted());
	}

	@Override
	protected void onTick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gameRenderer == null) return;
		if (((GameRendererAccessor) mc.gameRenderer).breez$failedPostEffects().contains(wanted())) {
			Toasts.show("MotionBlur", "The blur effect could not load; see the log");
			setEnabled(false);
		}
	}
}
