package breezeclient.breezeclient.client.mixin;

import breezeclient.breezeclient.client.modules.CustomFov;
import breezeclient.breezeclient.client.modules.FreeLook;
import breezeclient.breezeclient.client.modules.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	/** FreeLook: look around in third person without turning the player. */
	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void breez$freeLook(float partialTicks, CallbackInfo ci) {
		if (FreeLook.active()) setRotation(FreeLook.yaw(), FreeLook.pitch());
	}

	/** CustomFOV replaces the field of view, Zoom divides it. */
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void breez$fov(float partialTicks, CallbackInfoReturnable<Float> cir) {
		float fov = cir.getReturnValue();
		float out = Zoom.apply(CustomFov.apply(fov));
		breezeclient.breezeclient.client.modules.NameTags.noteFov(out);
		if (out != fov) cir.setReturnValue(out);
	}
}
