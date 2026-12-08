package breezeclient.breezeclient.client.mixin;

import breezeclient.breezeclient.client.modules.Animations;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItems.class)
public abstract class FirstPersonHandsMixin {
	@Shadow private ItemStack mainHandItem;
	@Shadow private ItemStack offHandItem;
	@Shadow private float mainHandHeight;
	@Shadow private float oMainHandHeight;
	@Shadow private float offHandHeight;
	@Shadow private float oOffHandHeight;

	/** Animations: keep the hands raised and swap items instantly. */
	@Inject(method = "tick", at = @At("RETURN"))
	private void breez$tick(LocalPlayer p, CallbackInfo ci) {
		if (p == null) return;
		if (Animations.noEquip()) {
			mainHandItem = p.getMainHandItem();
			offHandItem = p.getOffhandItem();
			mainHandHeight = oMainHandHeight = 1f;
			offHandHeight = oOffHandHeight = 1f;
		} else if (Animations.noCooldownDip()) {
			if (ItemStack.matches(mainHandItem, p.getMainHandItem())) mainHandHeight = oMainHandHeight = 1f;
			if (ItemStack.matches(offHandItem, p.getOffhandItem())) offHandHeight = oOffHandHeight = 1f;
		}
	}
}
