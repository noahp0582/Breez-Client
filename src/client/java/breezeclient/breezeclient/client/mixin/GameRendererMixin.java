package breezeclient.breezeclient.client.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	/** MotionBlur adds its effect after the game rebuilds the list of post effects for this frame. */
	@Inject(method = "update", at = @At("TAIL"))
	private void breez$postEffects(DeltaTracker deltaTracker, CallbackInfo ci) {
		breezeclient.breezeclient.client.modules.MotionBlur.request(((GameRenderer) (Object) this).getRequestedPostEffects());
	}
}
