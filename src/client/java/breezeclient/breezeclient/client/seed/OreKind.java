package breezeclient.breezeclient.client.seed;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public enum OreKind {
	DIAMOND("Diamond", 0xFF33EEFF, true),
	ANCIENT_DEBRIS("Ancient debris", 0xFFB5651D, true),
	EMERALD("Emerald", 0xFF22DD55, false),
	GOLD("Gold", 0xFFFFD700, false),
	IRON("Iron", 0xFFD8AF93, false),
	REDSTONE("Redstone", 0xFFFF2222, false),
	LAPIS("Lapis", 0xFF2244FF, false),
	COAL("Coal", 0xFF444444, false),
	COPPER("Copper", 0xFFE07B53, false),
	QUARTZ("Quartz", 0xFFEEEEEE, false);

	public final String label;
	public final int color;
	public final boolean defaultOn;

	OreKind(String label, int color, boolean defaultOn) {
		this.label = label;
		this.color = color;
		this.defaultOn = defaultOn;
	}

	public static OreKind of(BlockState s) {
		if (s.is(Blocks.ANCIENT_DEBRIS)) return ANCIENT_DEBRIS;
		if (s.is(net.minecraft.tags.BlockItemTags.DIAMOND_ORES.block())) return DIAMOND;
		if (s.is(net.minecraft.tags.BlockItemTags.EMERALD_ORES.block())) return EMERALD;
		if (s.is(BlockTags.GOLD_ORES) || s.is(Blocks.NETHER_GOLD_ORE)) return GOLD;
		if (s.is(BlockTags.IRON_ORES)) return IRON;
		if (s.is(net.minecraft.tags.BlockItemTags.REDSTONE_ORES.block())) return REDSTONE;
		if (s.is(net.minecraft.tags.BlockItemTags.LAPIS_ORES.block())) return LAPIS;
		if (s.is(net.minecraft.tags.BlockItemTags.COAL_ORES.block())) return COAL;
		if (s.is(BlockTags.COPPER_ORES)) return COPPER;
		if (s.is(Blocks.NETHER_QUARTZ_ORE)) return QUARTZ;
		return null;
	}
}
