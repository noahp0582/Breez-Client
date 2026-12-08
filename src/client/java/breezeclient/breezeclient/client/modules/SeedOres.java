package breezeclient.breezeclient.client.modules;

import breezeclient.breezeclient.client.safety.StaffTracker;
import breezeclient.breezeclient.client.seed.OreKind;
import breezeclient.breezeclient.client.seed.SeedOreSim;
import breezeclient.breezeclient.client.world.ChunkScanner;
import breezeclient.breezeclient.core.Category;
import breezeclient.breezeclient.core.Module;
import breezeclient.breezeclient.core.RenderFrame;
import breezeclient.breezeclient.core.settings.BoolSetting;
import breezeclient.breezeclient.core.settings.NumberSetting;
import breezeclient.breezeclient.core.settings.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Seed-based ore finder: shows where world generation put ores in chunks the server has sent, even when anti-xray
 * hides them. Needs the real world seed (.seed &lt;value&gt;).
 */
public class SeedOres extends Module {
	private final StringSetting seedOverride = add(new StringSetting("Seed (blank = per-server .seed)", ""));
	private final NumberSetting range = add(new NumberSetting("Range", 96, 16, 256));
	private final NumberSetting simRadius = add(new NumberSetting("Simulate radius (chunks)", 8, 2, 16));
	private final BoolSetting onlyHidden = add(new BoolSetting("Only hidden ores", true));
	private final BoolSetting tracers = add(new BoolSetting("Tracers", false));
	private final BoolSetting hideOthers = add(new BoolSetting("Hide other ores", true));
	private final EnumMap<OreKind, BoolSetting> kinds = new EnumMap<>(OreKind.class);

	private final Map<Long, Map<BlockPos, BlockState>> sims = new HashMap<>();
	private Long activeSeed;
	private ResourceKey<Level> activeDim;
	private int ticks;
	private String warned = "";
	/** Ore blocks this module turned into stone on the client, with what they were, so they can be put back. */
	private final Map<BlockPos, BlockState> hidden = new HashMap<>();

	public SeedOres() {
		super("SeedOres", Category.WORLD);
		for (OreKind k : OreKind.values()) kinds.put(k, add(new BoolSetting(k.label, k.defaultOn)));
	}

	/** The seed in effect, or null when none is set. */
	public Long seed() {
		String s = seedOverride.get().isBlank() ? StaffTracker.profile().seed() : seedOverride.get();
		if (s == null || s.isBlank()) return null;
		return SeedOreSim.parseSeed(s);
	}

	public Map<Long, Map<BlockPos, BlockState>> simulated() { return sims; }

	@Override
	public String info() {
		int n = 0;
		for (var m : sims.values()) n += m.size();
		return String.valueOf(n);
	}

	@Override
	protected void onEnable() {
		sims.clear();
		activeSeed = null;
	}

	@Override
	protected void onDisable() {
		ClientLevel level = Minecraft.getInstance().level;
		if (level != null) restoreHidden(level);
		hidden.clear();
	}

	private static BlockState hostOf(BlockState ore) {
		String path = BuiltInRegistries.BLOCK.getKey(ore.getBlock()).getPath();
		if (path.startsWith("deepslate_")) return Blocks.DEEPSLATE.defaultBlockState();
		if (path.startsWith("nether_") || path.equals("ancient_debris")) return Blocks.NETHERRACK.defaultBlockState();
		return Blocks.STONE.defaultBlockState();
	}

	private void restoreHidden(ClientLevel level) {
		for (var en : hidden.entrySet()) {
			if (level.getChunkSource().getChunk(en.getKey().getX() >> 4, en.getKey().getZ() >> 4, false) != null) level.setBlock(en.getKey(), en.getValue(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
		hidden.clear();
	}

	/**
	 * Client-side xray filter: in every simulated chunk, an ore block that the seed does not predict (or whose kind is switched
	 * off) is drawn as its stone. Anti-xray servers fill the world with decoy ores; this leaves only the real ones visible.
	 */
	private void hideUnpredicted(ClientLevel level) {
		int budget = 400;
		for (var en : sims.entrySet()) {
			long key = en.getKey();
			LevelChunk c = level.getChunkSource().getChunk(ChunkPos.getX(key), ChunkPos.getZ(key), false);
			if (c == null) continue;
			Map<BlockPos, BlockState> predicted = en.getValue();
			int minSection = c.getMinY() >> 4;
			LevelChunkSection[] sections = c.getSections();
			for (int i = 0; i < sections.length; i++) {
				if (sections[i].hasOnlyAir() || !sections[i].maybeHas(st -> OreKind.of(st) != null)) continue;
				for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
					BlockState st = sections[i].getBlockState(x, y, z);
					if (OreKind.of(st) == null) continue;
					BlockPos p = new BlockPos(c.getPos().getMinBlockX() + x, ((minSection + i) << 4) + y, c.getPos().getMinBlockZ() + z);
					BlockState pr = predicted.get(p);
					OreKind pk = pr == null ? null : OreKind.of(pr);
					if (pk != null && kinds.get(pk).get() && pr.getBlock() == st.getBlock()) continue; // a real ore of a kind you want
					hidden.put(p, st);
					level.setBlock(p, hostOf(st), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
					if (--budget <= 0) return;
				}
			}
		}
	}

	@Override
	protected void onTick() {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;
		Long seed = seed();
		if (seed == null) {
			if (!"seed".equals(warned)) {
				EspModule.say("SeedOres needs the world seed: .seed <number or text>");
				warned = "seed";
			}
			return;
		}
		if (!SeedOreSim.supports(level.dimension())) return;
		if (!seed.equals(activeSeed) || level.dimension() != activeDim) {
			sims.clear();
			activeSeed = seed;
			activeDim = level.dimension();
		}
		if (++ticks % 100 == 0) {
			sims.keySet().removeIf(k -> !ChunkScanner.loadedChunks().contains(k));
			hidden.keySet().removeIf(p -> !ChunkScanner.loadedChunks().contains(ChunkPos.pack(p.getX() >> 4, p.getZ() >> 4)));
		}

		ChunkPos mine = mc.player.chunkPosition();
		int r = simRadius.asInt();
		long deadline = System.nanoTime() + 6_000_000L;
		List<Long> todo = new ArrayList<>();
		for (long key : ChunkScanner.loadedChunks()) {
			if (sims.containsKey(key)) continue;
			int cx = ChunkPos.getX(key), cz = ChunkPos.getZ(key);
			if (Math.max(Math.abs(cx - mine.x()), Math.abs(cz - mine.z())) > r) continue;
			todo.add(key);
		}
		todo.sort((a, b) -> Long.compare(dist(a, mine), dist(b, mine)));
		for (long key : todo) {
			if (System.nanoTime() > deadline) break;
			ChunkPos cp = ChunkPos.unpack(key);
			if (!SeedOreSim.ready(level, cp)) continue;
			sims.put(key, SeedOreSim.simulate(level, cp, seed));
		}
		if (ticks % 4 == 0) {
			if (hideOthers.get()) hideUnpredicted(level);
			else if (!hidden.isEmpty()) restoreHidden(level);
		}
	}

	private static long dist(long key, ChunkPos mine) {
		long dx = ChunkPos.getX(key) - mine.x(), dz = ChunkPos.getZ(key) - mine.z();
		return dx * dx + dz * dz;
	}

	@Override
	protected void onRender(RenderFrame f) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		var cam = mc.gameRenderer.mainCamera();
		var pos = cam.position();
		var fwd = cam.forwardVector();
		double r2 = range.get() * range.get();
		for (var chunk : sims.values()) {
			for (var en : chunk.entrySet()) {
				BlockPos p = en.getKey();
				OreKind kind = OreKind.of(en.getValue());
				if (kind == null || !kinds.get(kind).get()) continue;
				double dx = p.getX() + 0.5 - pos.x, dy = p.getY() + 0.5 - pos.y, dz = p.getZ() + 0.5 - pos.z;
				if (dx * dx + dy * dy + dz * dz > r2) continue;
				BlockState actual = mc.level.getBlockState(p);
				if (actual.isAir() || !actual.getFluidState().isEmpty()) continue; // carved away or flooded after generation
				if (onlyHidden.get() && OreKind.of(actual) != null) continue; // server already shows it
				f.drawBox(p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 1, p.getZ() + 1, kind.color);
				if (tracers.get()) f.drawLine(pos.x + fwd.x() * 0.3, pos.y + fwd.y() * 0.3, pos.z + fwd.z() * 0.3, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, kind.color);
			}
		}
	}

	/** Why nothing is drawn, step by step; shown by ".seed status". */
	public String status() {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return "not in a world";
		StringBuilder sb = new StringBuilder();
		Long seed = seed();
		sb.append("module ").append(enabled() ? "ON" : "OFF (enable SeedOres first)").append('\n');
		sb.append("seed ").append(seed == null ? "NOT SET (.seed <value> or the Seed setting)" : seed + (seedOverride.get().isBlank() ? " (from .seed for this server)" : " (from the Seed setting)")).append('\n');
		sb.append("dimension ").append(level.dimension().identifier()).append(SeedOreSim.supports(level.dimension()) ? " (supported)" : " (NOT supported: only overworld and nether)").append('\n');
		ChunkPos mine = mc.player.chunkPosition();
		int r = simRadius.asInt(), loaded = 0, inRadius = 0, ready = 0;
		for (long key : ChunkScanner.loadedChunks()) {
			loaded++;
			if (Math.max(Math.abs(ChunkPos.getX(key) - mine.x()), Math.abs(ChunkPos.getZ(key) - mine.z())) > r) continue;
			inRadius++;
			if (SeedOreSim.ready(level, ChunkPos.unpack(key))) ready++;
		}
		sb.append("chunks loaded ").append(loaded).append(", within simulate radius ").append(inRadius).append(", with all 8 neighbours loaded ").append(ready).append(", simulated ").append(sims.size()).append('\n');
		int predicted = 0, inRange = 0, carved = 0, alreadyShown = 0, drawn = 0;
		var pos = mc.gameRenderer.mainCamera().position();
		double r2 = range.get() * range.get();
		for (var chunk : sims.values()) {
			for (var en : chunk.entrySet()) {
				BlockPos p = en.getKey();
				OreKind kind = OreKind.of(en.getValue());
				if (kind == null || !kinds.get(kind).get()) continue;
				predicted++;
				double dx = p.getX() + 0.5 - pos.x, dy = p.getY() + 0.5 - pos.y, dz = p.getZ() + 0.5 - pos.z;
				if (dx * dx + dy * dy + dz * dz > r2) continue;
				inRange++;
				BlockState actual = mc.level.getBlockState(p);
				if (actual.isAir() || !actual.getFluidState().isEmpty()) carved++;
				else if (onlyHidden.get() && OreKind.of(actual) != null) alreadyShown++;
				else drawn++;
			}
		}
		sb.append("predicted ores ").append(predicted).append(", in range ").append(inRange).append(": drawn ").append(drawn).append(", carved/flooded ").append(carved)
			.append(", already visible (Only hidden ores is ").append(onlyHidden.get() ? "ON" : "off").append(") ").append(alreadyShown);
		return sb.toString();
	}

	/** Compares predictions with the ore blocks actually present in the simulated chunks. Only meaningful without anti-xray. */
	public String verify() {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null) return "not in a world";
		restoreHidden(level); // compare against what the server really sent; the next tick hides the decoys again
		Map<OreKind, int[]> stats = new EnumMap<>(OreKind.class); // {predicted, predictedAndActual, actual, actualAndPredicted}
		for (OreKind k : OreKind.values()) stats.put(k, new int[4]);
		Map<BlockPos, BlockState> predicted = new HashMap<>();
		int[][] missByY = new int[OreKind.values().length][14];
		int[][] hitByY = new int[OreKind.values().length][14];
		for (var m : sims.values()) predicted.putAll(m);
		int chunks = 0;
		for (long key : sims.keySet()) {
			LevelChunk c = level.getChunkSource().getChunk(ChunkPos.getX(key), ChunkPos.getZ(key), false);
			if (c == null) continue;
			chunks++;
			int minSection = c.getMinY() >> 4;
			LevelChunkSection[] sections = c.getSections();
			for (int i = 0; i < sections.length; i++) {
				if (sections[i].hasOnlyAir()) continue;
				for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
					BlockState s = sections[i].getBlockState(x, y, z);
					OreKind k = OreKind.of(s);
					if (k == null) continue;
					BlockPos p = new BlockPos(c.getPos().getMinBlockX() + x, ((minSection + i) << 4) + y, c.getPos().getMinBlockZ() + z);
					stats.get(k)[2]++;
					BlockState pr = predicted.get(p);
					int bucket = Math.max(0, Math.min(13, (p.getY() + 64) / 32));
					if (pr != null && pr.getBlock() == s.getBlock()) { stats.get(k)[3]++; hitByY[k.ordinal()][bucket]++; }
					else missByY[k.ordinal()][bucket]++;
				}
			}
		}
		for (var en : predicted.entrySet()) {
			OreKind k = OreKind.of(en.getValue());
			if (k == null) continue;
			ChunkPos cp = ChunkPos.containing(en.getKey());
			if (!sims.containsKey(cp.pack())) continue; // only judge inside simulated chunks
			stats.get(k)[0]++;
			BlockState actual = level.getBlockState(en.getKey());
			if (actual.getBlock() == en.getValue().getBlock()) stats.get(k)[1]++;
		}
		var st = SeedOreSim.STATS;
		StringBuilder sb = new StringBuilder("SIM positions=" + st[0] + " heightFail=" + st[1] + " veins=" + st[2] + " biomeNull=" + st[4] + " chunks=" + st[5] + " featuresRun=" + st[6] + " noBiomes=" + st[7] + "\n" + "SeedOres check over " + chunks + " chunks (predicted: matched/total, actual: found/total):\n");
		for (OreKind k : OreKind.values()) {
			int[] s = stats.get(k);
			if (s[0] == 0 && s[2] == 0) continue;
			sb.append(String.format("  %-15s predicted %d/%d (%.0f%%)  actual %d/%d (%.0f%%)%n", k.label, s[1], s[0], s[0] == 0 ? 0.0 : 100.0 * s[1] / s[0],
				s[3], s[2], s[2] == 0 ? 0.0 : 100.0 * s[3] / s[2]));
		}
		for (OreKind k : new OreKind[] {OreKind.DIAMOND, OreKind.IRON, OreKind.COAL}) {
			sb.append("  " + k.label + " by Y (bucket = 32 blocks from -64): hit/miss\n   ");
			for (int b = 0; b < 14; b++) sb.append(String.format(" %d:%d/%d", b, hitByY[k.ordinal()][b], missByY[k.ordinal()][b]));
			sb.append('\n');
		}
		return sb.toString();
	}
}
