package breezeclient.breezeclient.client.render;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

/** Custom through-walls pipelines and render types. */
public final class BreezRender {
	private BreezRender() {}

	/** Always drawn, never writes depth: visible through walls. */
	private static final DepthStencilState THROUGH_WALLS = new DepthStencilState(CompareOp.ALWAYS_PASS, false);

	public static final RenderPipeline LINES_PIPELINE = RenderPipelines.register(
		RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
			.withLocation("pipeline/breez_lines_no_depth")
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withDepthStencilState(THROUGH_WALLS)
			.build()
	);

	public static final RenderPipeline QUADS_PIPELINE = RenderPipelines.register(
		RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
			.withLocation("pipeline/breez_quads_no_depth")
			.withDepthStencilState(THROUGH_WALLS)
			.build()
	);

	public static final RenderType LINES = RenderType.create("breez_lines", RenderSetup.builder(LINES_PIPELINE).createRenderSetup());

	public static final RenderType QUADS = RenderType.create("breez_quads", RenderSetup.builder(QUADS_PIPELINE).sortOnUpload().createRenderSetup());
}
