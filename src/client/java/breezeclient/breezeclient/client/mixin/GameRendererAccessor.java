package breezeclient.breezeclient.client.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
	/** Post effects that failed to load (cleared on a resource reload). */
	@Accessor("failedPostEffects")
	List<Identifier> breez$failedPostEffects();
}
