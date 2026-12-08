package breezeclient.breezeclient.client.render;

import breezeclient.breezeclient.core.RenderFrame;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;

/**
 * Draws through-walls boxes, lines and text in world coordinates. One instance per frame: lines and quads are collected,
 * then {@link #flush()} hands each kind to the renderer as one piece of geometry (one submit per box would be thousands).
 */
public final class RenderUtil implements RenderFrame {
	private final SubmitNodeCollector out;
	private final PoseStack stack;
	private final Vec3 cam;
	private final org.joml.Quaternionf camRotation;
	private final float lineWidth;
	/** x1 y1 z1 x2 y2 z2 per line, camera relative. */
	private final FloatArrayList lines = new FloatArrayList();
	private final IntArrayList lineColors = new IntArrayList();
	/** four corners (12 floats) per quad, camera relative. */
	private final FloatArrayList quads = new FloatArrayList();
	private final IntArrayList quadColors = new IntArrayList();

	public RenderUtil(SubmitNodeCollector out, PoseStack stack, Vec3 cam, org.joml.Quaternionf camRotation, float lineWidth) {
		this.out = out;
		this.stack = stack;
		this.cam = cam;
		this.camRotation = camRotation;
		this.lineWidth = lineWidth;
	}

	@Override
	public void drawBox(double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
		float ax = (float) (Math.min(x1, x2) - cam.x), bx = (float) (Math.max(x1, x2) - cam.x);
		float ay = (float) (Math.min(y1, y2) - cam.y), by = (float) (Math.max(y1, y2) - cam.y);
		float az = (float) (Math.min(z1, z2) - cam.z), bz = (float) (Math.max(z1, z2) - cam.z);
		edge(ax, ay, az, bx, ay, az, argb);
		edge(ax, by, az, bx, by, az, argb);
		edge(ax, ay, bz, bx, ay, bz, argb);
		edge(ax, by, bz, bx, by, bz, argb);
		edge(ax, ay, az, ax, by, az, argb);
		edge(bx, ay, az, bx, by, az, argb);
		edge(ax, ay, bz, ax, by, bz, argb);
		edge(bx, ay, bz, bx, by, bz, argb);
		edge(ax, ay, az, ax, ay, bz, argb);
		edge(bx, ay, az, bx, ay, bz, argb);
		edge(ax, by, az, ax, by, bz, argb);
		edge(bx, by, az, bx, by, bz, argb);
	}

	/** Translucent filled box; alpha comes from the argb value. */
	public void drawFilledBox(double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
		float ax = (float) (Math.min(x1, x2) - cam.x), bx = (float) (Math.max(x1, x2) - cam.x);
		float ay = (float) (Math.min(y1, y2) - cam.y), by = (float) (Math.max(y1, y2) - cam.y);
		float az = (float) (Math.min(z1, z2) - cam.z), bz = (float) (Math.max(z1, z2) - cam.z);
		quad(ax, ay, az, bx, ay, az, bx, ay, bz, ax, ay, bz, argb);
		quad(ax, by, az, ax, by, bz, bx, by, bz, bx, by, az, argb);
		quad(ax, ay, az, ax, by, az, bx, by, az, bx, ay, az, argb);
		quad(ax, ay, bz, bx, ay, bz, bx, by, bz, ax, by, bz, argb);
		quad(ax, ay, az, ax, ay, bz, ax, by, bz, ax, by, az, argb);
		quad(bx, ay, az, bx, by, az, bx, by, bz, bx, ay, bz, argb);
	}

	@Override
	public void drawLine(double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
		edge((float) (x1 - cam.x), (float) (y1 - cam.y), (float) (z1 - cam.z),
			(float) (x2 - cam.x), (float) (y2 - cam.y), (float) (z2 - cam.z), argb);
	}

	@Override
	public void drawText(double x, double y, double z, String text, int argb) {
		Font font = Minecraft.getInstance().font;
		PoseStack ps = new PoseStack();
		ps.last().pose().set(stack.last().pose());
		ps.translate((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z));
		ps.rotate(camRotation);
		ps.scale(0.025f, -0.025f, 0.025f);
		float w = -font.width(text) / 2f;
		out.submitText(ps, w, 0f, FormattedCharSequence.forward(text, Style.EMPTY), false, Font.DisplayMode.SEE_THROUGH, 0xF000F0,
			argb | 0xFF000000, 0x66000000, 0);
	}

	/** Hands everything drawn this frame to the renderer. */
	public void flush() {
		if (!lines.isEmpty()) {
			float[] l = lines.toFloatArray();
			int[] c = lineColors.toIntArray();
			out.submitCustomGeometry(stack, BreezRender.LINES, (pose, vc) -> {
				for (int i = 0, n = c.length; i < n; i++) {
					int o = i * 6;
					float dx = l[o + 3] - l[o], dy = l[o + 4] - l[o + 1], dz = l[o + 5] - l[o + 2];
					float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
					dx /= len;
					dy /= len;
					dz /= len;
					vc.addVertex(pose, l[o], l[o + 1], l[o + 2]).setColor(c[i]).setNormal(pose, dx, dy, dz).setLineWidth(lineWidth);
					vc.addVertex(pose, l[o + 3], l[o + 4], l[o + 5]).setColor(c[i]).setNormal(pose, dx, dy, dz).setLineWidth(lineWidth);
				}
			});
		}
		if (!quads.isEmpty()) {
			float[] q = quads.toFloatArray();
			int[] c = quadColors.toIntArray();
			out.submitCustomGeometry(stack, BreezRender.QUADS, (pose, vc) -> {
				for (int i = 0, n = c.length; i < n; i++) {
					int o = i * 12;
					for (int k = 0; k < 4; k++) vc.addVertex(pose, q[o + k * 3], q[o + k * 3 + 1], q[o + k * 3 + 2]).setColor(c[i]);
				}
			});
		}
	}

	private void edge(float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
		if (x1 == x2 && y1 == y2 && z1 == z2) return;
		lines.add(x1);
		lines.add(y1);
		lines.add(z1);
		lines.add(x2);
		lines.add(y2);
		lines.add(z2);
		lineColors.add(argb);
	}

	private void quad(float x1, float y1, float z1, float x2, float y2, float z2,
					  float x3, float y3, float z3, float x4, float y4, float z4, int argb) {
		quads.addElements(quads.size(), new float[] {x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4});
		quadColors.add(argb);
	}
}
