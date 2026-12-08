package breezeclient.breezeclient.client.gui;

import breezeclient.breezeclient.client.world.BlockIds;
import breezeclient.breezeclient.core.gui.ColorMath;
import breezeclient.breezeclient.core.settings.BlockEntriesSetting;
import breezeclient.breezeclient.core.settings.BlockEntriesSetting.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One row per block (switch, name, color, opacity, remove), buttons to add the held or looked-at block, and a box to type an id. */
public class BlockEntryEditor extends Widget {
	private static final int ROW = 15, SW_W = 22, SLIDER_W = 80, SWATCH_W = 16, X_W = 12, GAP = 6;

	private final BlockEntriesSetting s;
	private final Set<Entry> open = new HashSet<>();
	private final Map<Entry, Controls.ColorPicker> pickers = new HashMap<>();
	private Entry dragging;
	private int dragX, dragW;
	private final Controls.Button held = new Controls.Button("Add held block", this::addHeld);
	private final Controls.Button looked = new Controls.Button("Add looked-at block", this::addLooked);
	private final Controls.TextBox box = new Controls.TextBox();
	private final Controls.Button addBtn = new Controls.Button("Add", this::addTyped);

	public BlockEntryEditor(BlockEntriesSetting s) {
		this.s = s;
		box.placeholder = "Type a block id...";
		box.onCommit = t -> addTyped();
	}

	private void add(Block b) {
		if (b == null || b == Blocks.AIR) {
			Toasts.show("BlockESP", "No block there");
			return;
		}
		String id = BlockIds.idOf(b);
		Toasts.show("BlockESP", s.add(id) ? "Added " + id : id + " is already in the list");
	}

	private void addHeld() {
		var p = Minecraft.getInstance().player;
		if (p != null && p.getMainHandItem().getItem() instanceof BlockItem bi) add(bi.getBlock());
		else Toasts.show("BlockESP", "Hold a block first");
	}

	private void addLooked() {
		var mc = Minecraft.getInstance();
		if (mc.level != null && mc.hitResult instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) add(mc.level.getBlockState(bh.getBlockPos()).getBlock());
		else Toasts.show("BlockESP", "Look at a block first");
	}

	private void addTyped() {
		String t = box.text.trim();
		if (t.isEmpty()) return;
		Block b = BlockIds.parse(t);
		if (b == null) {
			Toasts.show("BlockESP", "Unknown block: " + t);
			return;
		}
		add(b);
		box.setText("");
	}

	private Controls.ColorPicker picker(Entry e) { return pickers.computeIfAbsent(e, k -> new Controls.ColorPicker(k.color)); }

	// geometry of one row, for rendering and clicks
	private int sliderX() { return x + w - X_W - GAP - SLIDER_W; }

	private int swatchX() { return sliderX() - GAP - SWATCH_W; }

	@Override
	public int layout(Gfx g, int x, int y, int w) {
		this.x = x;
		this.y = y;
		this.w = w;
		int yy = y;
		pickers.keySet().removeIf(e -> !s.get().contains(e));
		open.removeIf(e -> !s.get().contains(e));
		for (Entry e : s.get()) {
			yy += ROW;
			if (open.contains(e)) yy += picker(e).layout(g, x + 2, yy, w - 4) + 2;
		}
		yy += 3;
		int half = (w - GAP) / 2;
		held.layout(g, x, yy, half);
		looked.layout(g, x + half + GAP, yy, w - half - GAP);
		held.h = looked.h = Controls.ROW_H;
		yy += Controls.ROW_H + 3;
		int addW = 60;
		box.layout(g, x, yy, w - addW - GAP);
		box.h = Controls.ROW_H;
		addBtn.layout(g, x + w - addW, yy, addW);
		addBtn.h = Controls.ROW_H;
		yy += Controls.ROW_H + 2;
		this.h = yy - y;
		return h;
	}

	@Override
	public void render(Gfx g, int mx, int my) {
		int yy = y;
		for (Entry e : List.copyOf(s.get())) {
			double on = Anim.to(e, e.enabled);
			int sy = yy + 2;
			int track = ColorMath.mix(g.widgetBg(), g.accent() | 0xFF000000, on);
			g.pill(x + 1, sy, SW_W, 11, track);
			g.knob(x + 3 + (int) Math.round(on * 11), sy + 2, ColorMath.mix(0xFF9A9AA2, 0xFF000000 | g.text(), on));
			String name = e.id.startsWith("minecraft:") ? e.id.substring(10) : e.id;
			int nameX = x + 1 + SW_W + GAP + 2, nameW = swatchX() - GAP - nameX;
			g.text(g.fit(name, nameW), nameX, yy + 3, e.enabled ? g.text() : g.dim());
			int sx = swatchX();
			g.rect(sx, yy + 2, SWATCH_W, 11, 0xFF000000 | e.color.get());
			g.outline(sx - 1, yy + 1, SWATCH_W + 2, 13, open.contains(e) ? g.accent() : 0x40FFFFFF);
			int slx = sliderX();
			g.rect(slx, yy + 6, SLIDER_W, 4, 0x30FFFFFF);
			g.rect(slx, yy + 6, (int) Math.round(SLIDER_W * e.opacity()), 4, e.enabled ? g.accent() : g.dim());
			boolean xh = g.in(mx, my, x + w - X_W, yy, X_W, ROW);
			g.text("x", x + w - X_W + 2, yy + 3, xh ? g.accent() : g.dim());
			if (g.in(mx, my, x, yy, SW_W + 2, ROW)) Widget.pendingTooltip = "Show or hide this block";
			else if (g.in(mx, my, sx, yy, SWATCH_W, ROW)) Widget.pendingTooltip = "Color and opacity";
			else if (g.in(mx, my, slx, yy, SLIDER_W, ROW)) Widget.pendingTooltip = "Opacity " + Math.round(e.opacity() * 100) + "%";
			else if (xh) Widget.pendingTooltip = "Remove " + e.id;
			yy += ROW;
			if (open.contains(e)) {
				Controls.ColorPicker p = picker(e);
				p.render(g, mx, my);
				yy += p.h + 2;
			}
		}
		held.render(g, mx, my);
		looked.render(g, mx, my);
		box.render(g, mx, my);
		addBtn.render(g, mx, my);
	}

	@Override
	public boolean click(int mx, int my, int button) {
		if (!hit(mx, my)) return false;
		int yy = y;
		for (Entry e : List.copyOf(s.get())) {
			if (my >= yy && my < yy + ROW) {
				if (button != 0) return true;
				if (mx < x + SW_W + 2) e.enabled = !e.enabled;
				else if (mx >= x + w - X_W) s.remove(e.id);
				else if (mx >= swatchX() && mx < swatchX() + SWATCH_W) {
					if (!open.remove(e)) open.add(e);
				} else if (mx >= sliderX() && mx < sliderX() + SLIDER_W + 2) {
					dragging = e;
					dragX = sliderX();
					dragW = SLIDER_W;
					e.setOpacity((mx - dragX) / (double) dragW);
				}
				return true;
			}
			yy += ROW;
			if (open.contains(e)) {
				Controls.ColorPicker p = picker(e);
				if (p.click(mx, my, button)) return true;
				yy += p.h + 2;
			}
		}
		return held.click(mx, my, button) || looked.click(mx, my, button) || addBtn.click(mx, my, button) || box.click(mx, my, button);
	}

	@Override
	public void drag(int mx, int my) {
		if (dragging != null) dragging.setOpacity((mx - dragX) / (double) dragW);
		else for (Controls.ColorPicker p : pickers.values()) p.drag(mx, my);
	}

	@Override
	public void release(int mx, int my) {
		dragging = null;
		for (Controls.ColorPicker p : pickers.values()) p.release(mx, my);
	}
}
