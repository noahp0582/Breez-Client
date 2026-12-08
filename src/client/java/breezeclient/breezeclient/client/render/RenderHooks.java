package breezeclient.breezeclient.client.render;

import breezeclient.breezeclient.core.ModuleManager;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;

public final class RenderHooks {
	private RenderHooks() {}

	/** Latest frame helper, for modules that want filled boxes (cast RenderFrame to RenderUtil). */
	public static void register(ModuleManager modules) {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || mc.player == null) return;
			Camera camera = mc.gameRenderer.mainCamera();
			RenderUtil util = new RenderUtil(context.submitNodeCollector(), context.poseStack(), camera.position(), camera.rotation(), 2.0f);
			modules.render(util);
			util.flush();
		});
	}
}
