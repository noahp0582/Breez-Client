package breezeclient.breezeclient.client.mixin;

import breezeclient.breezeclient.client.modules.Animations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsRendererMixin {
	/** Animations: hand offset and size. */
	@Inject(method = "submitHandsWithItems", at = @At("HEAD"))
	private void breez$begin(float partialTicks, PoseStack pose, SubmitNodeCollector collector, PlayerRenderState playerState,
		FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
		pose.pushPose();
		float[] t = Animations.handTransform();
		if (t != null) {
			pose.translate(t[0], t[1], t[2]);
			pose.scale(t[3], t[3], t[3]);
		}
	}

	@Inject(method = "submitHandsWithItems", at = @At("RETURN"))
	private void breez$end(float partialTicks, PoseStack pose, SubmitNodeCollector collector, PlayerRenderState playerState,
		FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
		pose.popPose();
	}
}
