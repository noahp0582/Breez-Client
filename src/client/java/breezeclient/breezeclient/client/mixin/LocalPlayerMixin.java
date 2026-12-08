package breezeclient.breezeclient.client.mixin;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
	/** AutoLog counts your own totem pops (the game shows the totem animation only for you). */
	@Inject(method = "displayItemActivation", at = @At("HEAD"))
	private void breez$totem(ItemStack stack, CallbackInfo ci) {
		if (stack.is(Items.TOTEM_OF_UNDYING)) breezeclient.breezeclient.client.modules.AutoLog.onTotemPop();
	}
}
