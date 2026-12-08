package breezeclient.breezeclient.client.modules;

import breezeclient.breezeclient.client.world.BlockIds;
import breezeclient.breezeclient.client.world.ScanTarget;
import breezeclient.breezeclient.core.Category;
import breezeclient.breezeclient.core.settings.BlockEntriesSetting;
import breezeclient.breezeclient.core.settings.BlockEntriesSetting.Entry;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** ESP for a user-defined list of blocks, each with its own switch, color and opacity (edit in the settings or with .blockesp add/remove/list). */
public class CustomBlockEsp extends EspModule {
	public final BlockEntriesSetting blocks = add(new BlockEntriesSetting("Blocks", List.of(
		new Entry("minecraft:diamond_ore", true, 0xCC33DDFF), new Entry("minecraft:deepslate_diamond_ore", true, 0xCC33DDFF))));
	private String applied = "";
	private Map<Block, Entry> byBlock = Map.of();

	public CustomBlockEsp() { super("BlockESP", Category.RENDER); }

	/** Looks up the enabled blocks again; the scan target only needs to change when this list does. */
	private void rebuild() {
		applied = blocks.signature();
		Map<Block, Entry> m = new HashMap<>();
		for (Entry e : blocks.get()) {
			Block b = e.enabled ? BlockIds.parse(e.id) : null;
			if (b != null) m.put(b, e);
		}
		byBlock = m;
	}

	@Override
	protected ScanTarget createTarget() {
		rebuild();
		return ScanTarget.ofBlocks(byBlock.keySet());
	}

	@Override
	protected void onTick() {
		super.onTick();
		if (target != null && !applied.equals(blocks.signature())) {
			rebuild();
			Map<Block, Entry> now = byBlock;
			target.setPredicate(s -> now.containsKey(s.getBlock()));
		}
	}

	@Override
	protected int colorOf(BlockState s) {
		Entry e = byBlock.get(s.getBlock());
		return e == null ? 0xFFFFFF : e.color.get() & 0xFFFFFF;
	}

	@Override
	protected int alphaOf(BlockState s) {
		Entry e = byBlock.get(s.getBlock());
		return e == null ? 255 : (e.color.get() >>> 24) & 0xFF;
	}
}
